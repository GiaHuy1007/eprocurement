package com.eproc;

import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DemoScenario8StepsIntegrationTest {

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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<Long> createdOrgIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdRfqIds = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (Long rfqId : createdRfqIds) {
            jdbcTemplate.update(
                    "DELETE FROM audit_logs WHERE target_type = 'PURCHASE_ORDER' AND target_id IN (SELECT id FROM purchase_orders WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update(
                    "DELETE FROM supplier_reviews WHERE po_id IN (SELECT id FROM purchase_orders WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update("DELETE FROM purchase_orders WHERE rfq_id = ?", rfqId);
            jdbcTemplate.update(
                    "DELETE FROM audit_logs WHERE target_type = 'APPROVAL_REQUEST' AND target_id IN (SELECT id FROM approval_requests WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update("DELETE FROM approval_requests WHERE rfq_id = ?", rfqId);
            jdbcTemplate.update(
                    "DELETE FROM audit_logs WHERE target_type = 'QUOTATION' AND target_id IN (SELECT id FROM quotations WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update("DELETE FROM quotations WHERE rfq_id = ?", rfqId);
            jdbcTemplate.update("DELETE FROM rfq_messages WHERE rfq_id = ?", rfqId);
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
    void seededV2DemoDataAllowsAllDemoAccountsToLoginAndCompareSampleRfq() throws Exception {
        Boolean v2Success = jdbcTemplate.queryForObject(
                "SELECT success FROM flyway_schema_history WHERE version = '2'",
                Boolean.class);
        assertThat(v2Success).isTrue();

        // All seeded accounts login successfully
        login("admin@procurevn.demo", "Admin@123456");
        String buyerToken = login("buyer@anviet.demo", "Demo@123456").at("/accessToken").asText();
        login("staff@anviet.demo", "Demo@123456");
        login("approver@anviet.demo", "Demo@123456");
        login("sales@minhphat.demo", "Demo@123456");
        login("sales@dainam.demo", "Demo@123456");
        login("sales@tantien.demo", "Demo@123456");
        String pendingSupToken = login("sales@phugia.demo", "Demo@123456").at("/accessToken").asText();

        // Pending seeded Supplier Phú Gia is blocked by Verification Gate
        mockMvc.perform(get("/api/supplier/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingSupToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        // Buyer An Việt sees all 3 approved Carton Suppliers with baseline historical ratings
        String dirBody = mockMvc.perform(get("/api/buyer/suppliers")
                        .param("category", "Bao bì carton")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(dirBody)
                .contains("Bao Bì Minh Phát")
                .contains("Carton Đại Nam")
                .contains("Bao Bì Tân Tiến")
                .doesNotContain("Phú Gia");

        // Open sample RFQ-2026-DEMO-04 has 3 quotations & Simulated AI recommends Minh Phát
        Long demoRfqId = jdbcTemplate.queryForObject(
                "SELECT id FROM rfqs WHERE code = 'RFQ-2026-DEMO-04'", Long.class);
        mockMvc.perform(get("/api/buyer/rfqs/" + demoRfqId + "/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotations.length()").value(3));

        mockMvc.perform(post("/api/buyer/rfqs/" + demoRfqId + "/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.disclaimer").value("AI Mô phỏng — Quyết định cuối do người có thẩm quyền"))
                .andExpect(jsonPath("$.recommendedSupplierName").value("Công ty CP Bao Bì Minh Phát"));

        // Dashboard distinguishes demo data cleanly
        mockMvc.perform(get("/api/buyer/dashboard")
                        .param("includeDemo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(true))
                .andExpect(jsonPath("$.demoRfqCount").value(4))
                .andExpect(jsonPath("$.demoPoCount").value(3));

        mockMvc.perform(get("/api/buyer/dashboard")
                        .param("includeDemo", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(false))
                .andExpect(jsonPath("$.totalRfqs").value(0))
                .andExpect(jsonPath("$.totalPos").value(0));
    }

    @Test
    void full8StepEndToEndDemoWorkflowFromRegistrationToDashboard() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        // Step 1: Register Buyer An Việt Run & Suppliers (blocked before approval), then Admin approves
        JsonNode buyerAdmin = registerBuyer(tag, "An Việt Run " + tag);
        long buyerOrgId = buyerAdmin.at("/user/orgId").asLong();
        String buyerAdminToken = buyerAdmin.at("/accessToken").asText();

        mockMvc.perform(get("/api/buyer/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        JsonNode sup1 = registerSupplier("s1" + tag, "Minh Phát Run " + tag);
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerSupplier("s2" + tag, "Đại Nam Run " + tag);
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        JsonNode sup3 = registerSupplier("s3" + tag, "Tân Tiến Run " + tag);
        long sup3Id = sup3.at("/user/orgId").asLong();
        String sup3Token = sup3.at("/accessToken").asText();

        JsonNode sup4 = registerSupplier("s4" + tag, "Uninvited Run " + tag);
        long sup4Id = sup4.at("/user/orgId").asLong();
        String sup4Token = sup4.at("/accessToken").asText();

        for (Long orgId : List.of(buyerOrgId, sup1Id, sup2Id, sup3Id, sup4Id)) {
            approveOrg(adminToken, orgId);
        }

        // Create BUYER_STAFF and BUYER_APPROVER inside Buyer org
        String staffEmail = "demo8-staff-" + tag + "@eproc.test";
        String approverEmail = "demo8-approver-" + tag + "@eproc.test";
        createUserInOrg(buyerOrgId, "Lê Thu Hà", staffEmail, UserRole.BUYER_STAFF);
        createUserInOrg(buyerOrgId, "Trần Quốc Bảo", approverEmail, UserRole.BUYER_APPROVER);
        String staffToken = login(staffEmail, "SecurePass123!").at("/accessToken").asText();
        String approverToken = login(approverEmail, "SecurePass123!").at("/accessToken").asText();

        // Step 2: Buyer creates 500-carton DRAFT RFQ with hidden targetBudget = 10,000,000
        long rfqId = createDraftRfq(staffToken, "Mua 500 thùng carton 5 lớp " + tag);

        // Step 3: Buyer publishes RFQ inviting 3 Suppliers (4th supplier remains uninvited)
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(sup1Id, sup2Id, sup3Id)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.invitations.length()").value(3));

        mockMvc.perform(get("/api/supplier/rfqs/" + rfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup4Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));

        // Step 4: Each invited supplier views RFQ (no targetBudget key), clarifies via isolated chat, and quotes
        String sup1Detail = mockMvc.perform(get("/api/supplier/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(sup1Detail).has("targetBudget")).isFalse();

        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("content", "Hỏi quy cách in mặt thùng"))))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/supplier/rfqs/" + rfqId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        long q1Id = submitQuotation(sup1Token, rfqId, 18500, 5, "Công nợ 30 ngày");
        submitQuotation(sup2Token, rfqId, 17900, 9, "Tạm ứng 50%");
        submitQuotation(sup3Token, rfqId, 19200, 6, "Công nợ 15 ngày");

        // Step 5: Buyer views side-by-side comparison & runs Simulated AI evaluation
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId + "/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotations.length()").value(3));

        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/ai-evaluate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.disclaimer").value("AI Mô phỏng — Quyết định cuối do người có thẩm quyền"))
                .andExpect(jsonPath("$.recommendedQuotationId").value(q1Id));

        // Step 6: Staff submits approval, Approver approves (SELECTED / NOT_SELECTED)
        MvcResult appRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", q1Id, "justification", "Cân bằng tốt nhất"))))
                .andExpect(status().isCreated())
                .andReturn();
        long approvalId = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "Phê duyệt Minh Phát"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approval.status").value("APPROVED"));

        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SELECTED"));
        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("NOT_SELECTED"));

        // Step 7: Approver issues PO, Supplier 1 tracks CONFIRMED -> DELIVERING -> COMPLETED, Buyer reviews
        MvcResult poRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andReturn();
        JsonNode poJson = objectMapper.readTree(poRes.getResponse().getContentAsString());
        long poId = poJson.get("id").asLong();
        assertThat(poJson.get("poNumber").asText()).matches("^PO-\\d{4}-\\d{3,}$");

        mockMvc.perform(get("/api/supplier/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isForbidden());

        for (String nextStatus : List.of("CONFIRMED", "DELIVERING", "COMPLETED")) {
            mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("status", nextStatus))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(nextStatus));
        }

        mockMvc.perform(post("/api/buyer/pos/" + poId + "/review")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("rating", 5, "comment", "Xuất sắc"))))
                .andExpect(status().isCreated());

        // Step 8: Buyer & Supplier dashboards reflect live totals; Audit logs contain no secrets
        mockMvc.perform(get("/api/buyer/dashboard")
                        .param("includeDemo", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRfqs").value(1))
                .andExpect(jsonPath("$.supplierResponseRatePercent").value(100.0))
                .andExpect(jsonPath("$.totalPos").value(1))
                .andExpect(jsonPath("$.totalPoValue").value(9250000.0))
                .andExpect(jsonPath("$.avgProcessingHours").isNumber());

        mockMvc.perform(get("/api/supplier/dashboard")
                        .param("includeDemo", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.winRatePercent").value(100.0))
                .andExpect(jsonPath("$.completedPos").value(1));

        String auditBody = mockMvc.perform(get("/api/admin/audit-logs")
                        .param("page", "0")
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(auditBody)
                .doesNotContain("passwordHash")
                .doesNotContain("$2a$")
                .doesNotContain("SecurePass123!");
    }

    private void createUserInOrg(long orgId, String fullName, String email, UserRole role) {
        User user = userRepository.save(new User(
                orgId, fullName, email, "0900000000",
                passwordEncoder.encode("SecurePass123!"),
                role, UserStatus.ACTIVE
        ));
        createdUserIds.add(user.getId());
    }

    private long createDraftRfq(String token, String title) throws Exception {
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
        body.put("targetBudget", 10000000);
        body.put("showBudgetToSupplier", false);

        MvcResult res = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        long rfqId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);
        return rfqId;
    }

    private long submitQuotation(String supToken, long rfqId, int unitPrice,
                                 int deliveryDays, String paymentTerms) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", 500);
        body.put("deliveryDays", deliveryDays);
        body.put("paymentTerms", paymentTerms);
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", "Báo giá kịch bản 8 bước");

        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode registerBuyer(String key, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", name,
                                "taxCode", "098" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "d8-buyer-" + key + "@eproc.test",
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
                                "companyName", name,
                                "taxCode", "097" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "d8-sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", "SecurePass123!",
                                "categories", "Bao bì carton"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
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
