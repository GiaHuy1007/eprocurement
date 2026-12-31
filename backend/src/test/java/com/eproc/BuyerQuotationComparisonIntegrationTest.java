package com.eproc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BuyerQuotationComparisonIntegrationTest {

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void overrideProps(DynamicPropertyRegistry registry) {
        registry.add("app.storage.upload-dir", () -> tempUploadDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private final List<Long> createdOrgIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdRfqIds = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (Long rfqId : createdRfqIds) {
            jdbcTemplate.update(
                    "DELETE FROM audit_logs WHERE target_type = 'QUOTATION' AND target_id IN (SELECT id FROM quotations WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update("DELETE FROM quotations WHERE rfq_id = ?", rfqId);
            jdbcTemplate.update("DELETE FROM rfq_invitations WHERE rfq_id = ?", rfqId);
            jdbcTemplate.update("DELETE FROM audit_logs WHERE target_type = 'RFQ' AND target_id = ?", rfqId);
            jdbcTemplate.update("DELETE FROM rfqs WHERE id = ?", rfqId);
        }
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE target_type = 'ORGANIZATION' AND target_id = ?", orgId);
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_org_id = ?", orgId);
            jdbcTemplate.update("DELETE FROM attachments WHERE owner_org_id = ?", orgId);
        }
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE target_type = 'USER' AND target_id = ?", userId);
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM organizations WHERE id = ?", orgId);
        }
        createdRfqIds.clear();
        createdUserIds.clear();
        createdOrgIds.clear();
    }

    @Test
    void buyerComparesThreeQuotationsAndRunsSimulatedAiEvaluation() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "ba" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Bao Bì Minh Phát");
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Carton Đại Nam");
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        JsonNode sup3 = registerAndApproveSupplier(adminToken, "s3" + tag, "Bao Bì Tân Tiến");
        long sup3Id = sup3.at("/user/orgId").asLong();
        String sup3Token = sup3.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerToken, "Mua 500 thùng carton 5 lớp", 10000000);
        publishRfq(buyerToken, rfqId, List.of(sup1Id, sup2Id, sup3Id));

        long q1Id = submitQuotation(sup1Token, rfqId, 18500, 500, 5, "Công nợ 30 ngày");
        uploadFile(sup1Token, "QUOTATION_DOC", q1Id, "minhphat.pdf");

        long q2Id = submitQuotation(sup2Token, rfqId, 17900, 500, 9, "Tạm ứng 50%");
        uploadFile(sup2Token, "QUOTATION_DOC", q2Id, "dainam.pdf");

        long q3Id = submitQuotation(sup3Token, rfqId, 21000, 500, 6, "Công nợ 15 ngày");
        uploadFile(sup3Token, "QUOTATION_DOC", q3Id, "tantien.pdf");

        // Side-by-side comparison ordered by totalPrice ASC, with budget flags & attachments
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId + "/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rfqId").value(rfqId))
                .andExpect(jsonPath("$.targetBudget").value(10000000.0))
                .andExpect(jsonPath("$.rfqStatus").value("OPEN"))
                .andExpect(jsonPath("$.quotations.length()").value(3))
                .andExpect(jsonPath("$.quotations[0].id").value(q2Id))
                .andExpect(jsonPath("$.quotations[0].withinBudget").value(true))
                .andExpect(jsonPath("$.quotations[0].attachments.length()").value(1))
                .andExpect(jsonPath("$.quotations[1].id").value(q1Id))
                .andExpect(jsonPath("$.quotations[1].withinBudget").value(true))
                .andExpect(jsonPath("$.quotations[2].id").value(q3Id))
                .andExpect(jsonPath("$.quotations[2].withinBudget").value(false));

        // Simulated AI evaluation returns ranked scores, disclaimer, and pros/cons
        MvcResult aiRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rfqId").value(rfqId))
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.disclaimer").value("AI Mô phỏng — Quyết định cuối do người có thẩm quyền"))
                .andExpect(jsonPath("$.weights.price").value(40))
                .andExpect(jsonPath("$.weights.delivery").value(25))
                .andExpect(jsonPath("$.weights.payment").value(15))
                .andExpect(jsonPath("$.weights.reputation").value(20))
                .andExpect(jsonPath("$.scores.length()").value(3))
                .andExpect(jsonPath("$.scores[0].rank").value(1))
                .andExpect(jsonPath("$.scores[0].recommended").value(true))
                .andExpect(jsonPath("$.recommendedQuotationId").value(q1Id))
                .andReturn();
        JsonNode aiJson = objectMapper.readTree(aiRes.getResponse().getContentAsString());
        assertThat(aiJson.at("/scores/0/pros").isArray()).isTrue();
        assertThat(aiJson.at("/scores/0/pros").size()).isGreaterThan(0);

        // Read-only evaluation must not lock RFQ status away from OPEN
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void crossBuyerAndSupplierCannotAccessComparisonOrAiEvaluate() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerAndApproveBuyer(adminToken, "ba" + tag);
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerAndApproveBuyer(adminToken, "bb" + tag);
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode sup = registerAndApproveSupplier(adminToken, "s" + tag, "Isolated Sup");
        long supId = sup.at("/user/orgId").asLong();
        String supToken = sup.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAToken, "Private compare RFQ", 10000000);
        publishRfq(buyerAToken, rfqId, List.of(supId));
        submitQuotation(supToken, rfqId, 18500, 500, 5, "Công nợ 30 ngày");

        // Buyer B gets 403 ACCESS_DENIED
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId + "/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Supplier gets 403 on Buyer comparison & AI endpoints
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId + "/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());

        // Non-existent RFQ returns 404 RFQ_NOT_FOUND
        mockMvc.perform(get("/api/buyer/rfqs/999999999/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_FOUND"));
        mockMvc.perform(post("/api/buyer/rfqs/999999999/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_FOUND"));
    }

    private long createDraftRfq(String buyerToken, String title, int budget) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("itemName", "Thùng carton 5 lớp sóng BC");
        body.put("specifications", "60 x 40 x 40 cm");
        body.put("quantity", 500);
        body.put("unit", "thùng");
        body.put("deliveryLocation", "KCN Tân Bình, TP.HCM");
        body.put("deliveryDeadline", LocalDate.now().plusDays(15).toString());
        body.put("quotationDeadline", Instant.now().plus(4, ChronoUnit.DAYS).toString());
        body.put("terms", "Công nợ 30 ngày");
        body.put("targetBudget", budget);
        body.put("showBudgetToSupplier", false);

        MvcResult res = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        long rfqId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);
        return rfqId;
    }

    private void publishRfq(String buyerToken, long rfqId, List<Long> supplierOrgIds) throws Exception {
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", supplierOrgIds))))
                .andExpect(status().isOk());
    }

    private long submitQuotation(String supToken, long rfqId, int unitPrice, int quantity,
                                 int deliveryDays, String paymentTerms) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", quantity);
        body.put("deliveryDays", deliveryDays);
        body.put("paymentTerms", paymentTerms);
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", "Báo giá so sánh");

        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private void uploadFile(String token, String entityType, long entityId, String filename) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", filename, "application/pdf", ("%PDF-1.4 " + filename).getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(file)
                        .param("entityType", entityType)
                        .param("entityId", String.valueOf(entityId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private JsonNode registerAndApproveBuyer(String adminToken, String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T31 " + key,
                                "taxCode", "061" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t31-buyer-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = track(res);
        approveOrg(adminToken, json.at("/user/orgId").asLong());
        return json;
    }

    private JsonNode registerAndApproveSupplier(String adminToken, String key, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", name + " " + key,
                                "taxCode", "069" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t31-sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", "SecurePass123!",
                                "categories", "Bao bì carton"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = track(res);
        approveOrg(adminToken, json.at("/user/orgId").asLong());
        return json;
    }

    private void approveOrg(String adminToken, long orgId) throws Exception {
        mockMvc.perform(patch("/api/admin/organizations/" + orgId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private JsonNode login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode track(MvcResult res) throws Exception {
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        createdOrgIds.add(json.at("/user/orgId").asLong());
        createdUserIds.add(json.at("/user/userId").asLong());
        return json;
    }

    private String uniqueKey() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}
