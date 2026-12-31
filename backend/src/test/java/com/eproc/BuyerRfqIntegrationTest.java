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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BuyerRfqIntegrationTest {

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
    void buyerCreatesUpdatesAndPublishesRfqWith3Suppliers() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerBuyer("av" + tag);
        approveOrg(adminToken, buyer.at("/user/orgId").asLong());
        String buyerToken = buyer.at("/accessToken").asText();

        long sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Bao Bì Minh Phát");
        long sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Carton Đại Nam");
        long sup3 = registerAndApproveSupplier(adminToken, "s3" + tag, "Bao Bì Tân Tiến");
        long sup4 = registerAndApproveSupplier(adminToken, "s4" + tag, "Bao Bì Hoàng Gia");

        Map<String, Object> createPayload = rfqPayload("Mua 500 thùng carton 5 lớp", 500, Instant.now().plus(5, ChronoUnit.DAYS));
        MvcResult createRes = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.showBudgetToSupplier").value(false))
                .andExpect(jsonPath("$.targetBudget").value(10000000))
                .andReturn();
        long rfqId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);

        // Update DRAFT
        Map<String, Object> updatePayload = rfqPayload("Mua 500 thùng carton 5 lớp sóng BC", 500, Instant.now().plus(6, ChronoUnit.DAYS));
        mockMvc.perform(put("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Mua 500 thùng carton 5 lớp sóng BC"));

        // Publish with 3 approved suppliers
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(sup1, sup2, sup3)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.invitations.length()").value(3));

        // Cannot edit after publish
        mockMvc.perform(put("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_EDITABLE"));

        // Invite 4th supplier (and duplicate sup1 ignored cleanly)
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/invitations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(sup1, sup4)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitations.length()").value(4));

        // List shows invitedCount = 4
        mockMvc.perform(get("/api/buyer/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(rfqId))
                .andExpect(jsonPath("$[0].invitedCount").value(4));

        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'RFQ' AND target_id = ?",
                Integer.class, rfqId);
        assertThat(auditCount).isEqualTo(4); // CREATED, UPDATED, PUBLISHED, SUPPLIER_INVITED
    }

    @Test
    void validationRejectsUnapprovedSuppliersAndPastDeadlines() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerBuyer("v" + tag);
        long buyerOrgId = buyer.at("/user/orgId").asLong();
        approveOrg(adminToken, buyerOrgId);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode pendingSup = registerSupplier("p" + tag, "Pending Sup " + tag);
        long pendingSupId = pendingSup.at("/user/orgId").asLong();

        // Past deadline -> 400 INVALID_DEADLINE
        mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                rfqPayload("Past deadline RFQ", 100, Instant.now().minus(1, ChronoUnit.DAYS)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DEADLINE"));

        // Valid draft
        MvcResult draftRes = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                rfqPayload("Valid draft", 500, Instant.now().plus(3, ChronoUnit.DAYS)))))
                .andExpect(status().isCreated())
                .andReturn();
        long rfqId = objectMapper.readTree(draftRes.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);

        // Publish with PENDING supplier -> 400 INVALID_SUPPLIER
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(pendingSupId)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SUPPLIER"));

        // Publish with Buyer org ID -> 400 INVALID_SUPPLIER
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(buyerOrgId)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SUPPLIER"));
    }

    @Test
    void crossBuyerTenantIsolationAndRfqDocAccess() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerBuyer("ba" + tag);
        approveOrg(adminToken, buyerA.at("/user/orgId").asLong());
        String tokenA = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerBuyer("bb" + tag);
        approveOrg(adminToken, buyerB.at("/user/orgId").asLong());
        String tokenB = buyerB.at("/accessToken").asText();

        JsonNode invitedSup = registerSupplier("in" + tag, "Invited Sup " + tag);
        long invitedSupId = invitedSup.at("/user/orgId").asLong();
        approveOrg(adminToken, invitedSupId);

        JsonNode otherSup = registerSupplier("ou" + tag, "Other Sup " + tag);
        approveOrg(adminToken, otherSup.at("/user/orgId").asLong());

        // Buyer A creates draft RFQ
        MvcResult createRes = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                rfqPayload("RFQ riêng tư A", 500, Instant.now().plus(4, ChronoUnit.DAYS)))))
                .andExpect(status().isCreated())
                .andReturn();
        long rfqId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);

        MockMultipartFile specPdf = new MockMultipartFile(
                "file", "spec.pdf", "application/pdf", "%PDF-1.4 spec".getBytes(StandardCharsets.UTF_8));

        // Buyer B cannot upload doc to Buyer A's RFQ -> 403
        mockMvc.perform(multipart("/api/files/upload")
                        .file(specPdf)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", String.valueOf(rfqId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Buyer A uploads spec doc and publishes inviting invitedSup only
        MvcResult uploadRes = mockMvc.perform(multipart("/api/files/upload")
                        .file(specPdf)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", String.valueOf(rfqId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andReturn();
        long docId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(invitedSupId)))))
                .andExpect(status().isOk());

        // Buyer B cannot view/cancel/list Buyer A's RFQ
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(patch("/api/buyer/rfqs/" + rfqId + "/cancel").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/buyer/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // RFQ_DOC download rules
        mockMvc.perform(get("/api/files/" + docId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + invitedSup.at("/accessToken").asText()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + docId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherSup.at("/accessToken").asText()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/files/" + docId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());
    }

    private Map<String, Object> rfqPayload(String title, int quantity, Instant deadline) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("itemName", "Thùng carton 5 lớp sóng BC");
        body.put("specifications", "60 x 40 x 40 cm, in đen 1 màu");
        body.put("quantity", quantity);
        body.put("unit", "thùng");
        body.put("deliveryLocation", "KCN Tân Bình, TP.HCM");
        body.put("deliveryDeadline", LocalDate.now().plusDays(15).toString());
        body.put("quotationDeadline", deadline.toString());
        body.put("terms", "Công nợ 30 ngày, giao tại kho Buyer");
        body.put("targetBudget", 10000000);
        body.put("showBudgetToSupplier", false);
        return body;
    }

    private long registerAndApproveSupplier(String adminToken, String key, String name) throws Exception {
        JsonNode sup = registerSupplier(key, name);
        long orgId = sup.at("/user/orgId").asLong();
        approveOrg(adminToken, orgId);
        return orgId;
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
                                "companyName", "An Việt T22 " + key,
                                "taxCode", "031" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t22-buyer-" + key + "@eproc.test",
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
                                "taxCode", "039" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t22-sup-" + key + "@eproc.test",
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
