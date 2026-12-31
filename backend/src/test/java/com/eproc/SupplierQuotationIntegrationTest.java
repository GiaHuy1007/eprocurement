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
class SupplierQuotationIntegrationTest {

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
    void invitedSupplierViewsSubmitsUpdatesQuotationAndAttachments() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerBuyer("b" + tag);
        approveOrg(adminToken, buyer.at("/user/orgId").asLong());
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode sup = registerSupplier("s" + tag, "Bao Bì Minh Phát");
        long supOrgId = sup.at("/user/orgId").asLong();
        approveOrg(adminToken, supOrgId);
        String supToken = sup.at("/accessToken").asText();

        // Buyer creates hidden-budget RFQ, uploads RFQ_DOC, publishes to sup
        long rfqId = createDraftRfq(buyerToken, "500 thùng carton", false, 10000000);
        MockMultipartFile rfqDoc = new MockMultipartFile(
                "file", "rfq-spec.pdf", "application/pdf", "%PDF-1.4 spec".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(rfqDoc)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", String.valueOf(rfqId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isCreated());
        publishRfq(buyerToken, rfqId, List.of(supOrgId));

        // Supplier list shows INVITED with no quote yet
        mockMvc.perform(get("/api/supplier/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rfqId").value(rfqId))
                .andExpect(jsonPath("$[0].invitationStatus").value("INVITED"))
                .andExpect(jsonPath("$[0].quotationStatus").doesNotExist());

        // Supplier detail transitions INVITED -> VIEWED and completely omits targetBudget key
        MvcResult detailRes = mockMvc.perform(get("/api/supplier/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitationStatus").value("VIEWED"))
                .andExpect(jsonPath("$.viewedAt").isNotEmpty())
                .andExpect(jsonPath("$.canSubmitQuotation").value(true))
                .andExpect(jsonPath("$.rfqAttachments.length()").value(1))
                .andReturn();
        JsonNode detailJson = objectMapper.readTree(detailRes.getResponse().getContentAsString());
        assertThat(detailJson.has("targetBudget")).isFalse();

        // Submit quotation with spoofed totalPrice=1 -> server must compute 19000 * 500 = 9500000
        Map<String, Object> quotePayload = new LinkedHashMap<>();
        quotePayload.put("unitPrice", 19000);
        quotePayload.put("quantity", 500);
        quotePayload.put("totalPrice", 1);
        quotePayload.put("deliveryDays", 5);
        quotePayload.put("paymentTerms", "Công nợ 30 ngày");
        quotePayload.put("validUntil", LocalDate.now().plusDays(15).toString());
        quotePayload.put("notes", "Giao tận kho Tân Bình");

        MvcResult quoteRes = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value(9500000.0))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn();
        long quotationId = objectMapper.readTree(quoteRes.getResponse().getContentAsString()).get("id").asLong();

        // Invitation transitioned to QUOTED
        mockMvc.perform(get("/api/supplier/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invitationStatus").value("QUOTED"))
                .andExpect(jsonPath("$[0].quotationStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$[0].myTotalPrice").value(9500000.0));

        // Upload QUOTATION_DOC
        MockMultipartFile quotePdf = new MockMultipartFile(
                "file", "baogia.pdf", "application/pdf", "%PDF-1.4 quote".getBytes(StandardCharsets.UTF_8));
        MvcResult uploadRes = mockMvc.perform(multipart("/api/files/upload")
                        .file(quotePdf)
                        .param("entityType", "QUOTATION_DOC")
                        .param("entityId", String.valueOf(quotationId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isCreated())
                .andReturn();
        long quoteDocId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        // Owning supplier & owning buyer can download QUOTATION_DOC
        mockMvc.perform(get("/api/files/" + quoteDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + quoteDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk());

        // Update quotation before deadline
        quotePayload.put("unitPrice", 18500);
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(quotationId))
                .andExpect(jsonPath("$.totalPrice").value(9250000.0));

        // Quotation history includes updated total and attachment
        mockMvc.perform(get("/api/supplier/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].totalPrice").value(9250000.0))
                .andExpect(jsonPath("$[0].attachments.length()").value(1));

        // Verify QUOTATION_SUBMITTED + QUOTATION_UPDATED audit records
        Integer submitLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'QUOTATION' AND target_id = ? AND action = 'QUOTATION_SUBMITTED'",
                Integer.class, quotationId);
        Integer updateLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'QUOTATION' AND target_id = ? AND action = 'QUOTATION_UPDATED'",
                Integer.class, quotationId);
        assertThat(submitLogs).isEqualTo(1);
        assertThat(updateLogs).isEqualTo(1);
    }

    @Test
    void sealedBidIsolationBudgetFlagAndDeadlineEnforcement() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerBuyer("ba" + tag);
        approveOrg(adminToken, buyerA.at("/user/orgId").asLong());
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerBuyer("bb" + tag);
        approveOrg(adminToken, buyerB.at("/user/orgId").asLong());
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode sup1 = registerSupplier("s1" + tag, "Bao Bì Số 1");
        long sup1Id = sup1.at("/user/orgId").asLong();
        approveOrg(adminToken, sup1Id);
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerSupplier("s2" + tag, "Uninvited Sup");
        approveOrg(adminToken, sup2.at("/user/orgId").asLong());
        String sup2Token = sup2.at("/accessToken").asText();

        JsonNode sup3 = registerSupplier("s3" + tag, "Competitor Sup");
        long sup3Id = sup3.at("/user/orgId").asLong();
        approveOrg(adminToken, sup3Id);
        String sup3Token = sup3.at("/accessToken").asText();

        // Draft RFQ invited directly in DB should stay hidden from supplier until OPEN
        long draftRfqId = createDraftRfq(buyerAToken, "Draft RFQ", false, 5000000);
        jdbcTemplate.update("INSERT INTO rfq_invitations (rfq_id, supplier_org_id, status) VALUES (?, ?, 'INVITED')",
                draftRfqId, sup1Id);
        mockMvc.perform(get("/api/supplier/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/supplier/rfqs/" + draftRfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));

        // Publish RFQ inviting sup1 and sup3 (not sup2)
        long rfqId = createDraftRfq(buyerAToken, "Sealed RFQ", false, 10000000);
        publishRfq(buyerAToken, rfqId, List.of(sup1Id, sup3Id));

        // Uninvited supplier sees empty list and 403 on detail & submit
        mockMvc.perform(get("/api/supplier/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/supplier/rfqs/" + rfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(15000, 500))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));

        // Sup1 submits quote + attaches QUOTATION_DOC
        MvcResult q1Res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(19500, 500))))
                .andExpect(status().isOk())
                .andReturn();
        long q1Id = objectMapper.readTree(q1Res.getResponse().getContentAsString()).get("id").asLong();

        MockMultipartFile quotePdf = new MockMultipartFile(
                "file", "s1-quote.pdf", "application/pdf", "%PDF-1.4 s1".getBytes(StandardCharsets.UTF_8));
        MvcResult up1 = mockMvc.perform(multipart("/api/files/upload")
                        .file(quotePdf)
                        .param("entityType", "QUOTATION_DOC")
                        .param("entityId", String.valueOf(q1Id))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isCreated())
                .andReturn();
        long q1DocId = objectMapper.readTree(up1.getResponse().getContentAsString()).get("id").asLong();

        // Sup3 submits own quote; cannot see Sup1's quote, upload to it, or download its doc
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(18000, 500))))
                .andExpect(status().isOk());
        MvcResult sup3List = mockMvc.perform(get("/api/supplier/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].totalPrice").value(9000000.0))
                .andReturn();
        assertThat(sup3List.getResponse().getContentAsString())
                .doesNotContain("Bao Bì Số 1")
                .doesNotContain("9750000")
                .doesNotContain("passwordHash");

        mockMvc.perform(get("/api/files/" + q1DocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/files/upload")
                        .file(quotePdf)
                        .param("entityType", "QUOTATION_DOC")
                        .param("entityId", String.valueOf(q1Id))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token))
                .andExpect(status().isForbidden());

        // Buyer B cannot download Sup1's QUOTATION_DOC
        mockMvc.perform(get("/api/files/" + q1DocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden());

        // UNDER_REVIEW quotation cannot be overwritten -> 400 QUOTATION_LOCKED
        jdbcTemplate.update("UPDATE quotations SET status = 'UNDER_REVIEW' WHERE id = ?", q1Id);
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(17000, 500))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("QUOTATION_LOCKED"));

        // Past deadline -> 400 RFQ_DEADLINE_PASSED and canSubmitQuotation=false
        jdbcTemplate.update("UPDATE rfqs SET quotation_deadline = NOW() - INTERVAL '1 hour' WHERE id = ?", rfqId);
        mockMvc.perform(get("/api/supplier/rfqs/" + rfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canSubmitQuotation").value(false));
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(17000, 500))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_DEADLINE_PASSED"));

        // RFQ with showBudgetToSupplier=true exposes targetBudget
        long publicBudgetRfqId = createDraftRfq(buyerAToken, "Visible budget RFQ", true, 12000000);
        publishRfq(buyerAToken, publicBudgetRfqId, List.of(sup1Id));
        mockMvc.perform(get("/api/supplier/rfqs/" + publicBudgetRfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showBudgetToSupplier").value(true))
                .andExpect(jsonPath("$.targetBudget").value(12000000.0));
    }

    private long createDraftRfq(String buyerToken, String title, boolean showBudget, int budget) throws Exception {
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
        body.put("showBudgetToSupplier", showBudget);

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

    private Map<String, Object> quotationPayload(int unitPrice, int quantity) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", quantity);
        body.put("deliveryDays", 4);
        body.put("paymentTerms", "Công nợ 30 ngày");
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", "Báo giá chính thức");
        return body;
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

    private JsonNode registerBuyer(String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T23 " + key,
                                "taxCode", "041" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t23-buyer-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
    }

    private JsonNode registerSupplier(String key, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", name + " " + key,
                                "taxCode", "049" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t23-sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", "SecurePass123!",
                                "categories", "Bao bì carton"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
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
