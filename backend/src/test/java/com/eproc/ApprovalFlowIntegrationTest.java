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
class ApprovalFlowIntegrationTest {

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
                    "DELETE FROM audit_logs WHERE target_type = 'APPROVAL_REQUEST' AND target_id IN (SELECT id FROM approval_requests WHERE rfq_id = ?)",
                    rfqId);
            jdbcTemplate.update("DELETE FROM approval_requests WHERE rfq_id = ?", rfqId);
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
    void staffSubmitsApprovalApproverApprovesAndUpdatesAllQuotationStatuses() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerAdmin = registerAndApproveBuyer(adminToken, "ba" + tag);
        long buyerOrgId = buyerAdmin.at("/user/orgId").asLong();
        String buyerAdminToken = buyerAdmin.at("/accessToken").asText();

        String staffEmail = "staff-" + tag + "@eproc.test";
        String approverEmail = "approver-" + tag + "@eproc.test";
        createUserInOrg(buyerOrgId, "Nhân viên Mua", staffEmail, UserRole.BUYER_STAFF);
        createUserInOrg(buyerOrgId, "Trưởng phòng Duyệt", approverEmail, UserRole.BUYER_APPROVER);
        String staffToken = login(staffEmail, "SecurePass123!").at("/accessToken").asText();
        String approverToken = login(approverEmail, "SecurePass123!").at("/accessToken").asText();

        JsonNode sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Bao Bì Minh Phát");
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Carton Đại Nam");
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        JsonNode sup3 = registerAndApproveSupplier(adminToken, "s3" + tag, "Bao Bì Tân Tiến");
        long sup3Id = sup3.at("/user/orgId").asLong();
        String sup3Token = sup3.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAdminToken, "Mua 500 thùng carton");
        publishRfq(buyerAdminToken, rfqId, List.of(sup1Id, sup2Id, sup3Id));

        long q1Id = submitQuotation(sup1Token, rfqId, 18500, 5, "Công nợ 30 ngày");
        submitQuotation(sup2Token, rfqId, 17900, 9, "Tạm ứng 50%");
        submitQuotation(sup3Token, rfqId, 19200, 6, "Công nợ 15 ngày");

        // BUYER_STAFF submits approval choosing q1
        MvcResult submitRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "quotationId", q1Id,
                                "justification", "Cân bằng tốt tiến độ và công nợ 30 ngày"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.rfqStatus").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.quotationId").value(q1Id))
                .andReturn();
        JsonNode submitJson = objectMapper.readTree(submitRes.getResponse().getContentAsString());
        long approvalId = submitJson.get("id").asLong();
        assertThat(submitJson.get("aiSummarySnapshot").asText()).contains("AI Mô phỏng");

        // Supplier 1 can no longer edit quotation once RFQ enters PENDING_APPROVAL
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(17000, 4, "Công nợ 30 ngày"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_OPEN"));

        // BUYER_STAFF cannot approve or reject -> 403 APPROVER_ROLE_REQUIRED
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("APPROVER_ROLE_REQUIRED"));
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "Staff cannot reject"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("APPROVER_ROLE_REQUIRED"));

        // BUYER_APPROVER inspects detail with comparison + simulated AI
        mockMvc.perform(get("/api/buyer/approvals/" + approvalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canDecide").value(true))
                .andExpect(jsonPath("$.comparison.quotations.length()").value(3))
                .andExpect(jsonPath("$.aiEvaluation.simulated").value(true));

        // BUYER_APPROVER approves
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "Đồng ý chọn Minh Phát"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approval.status").value("APPROVED"))
                .andExpect(jsonPath("$.approval.rfqStatus").value("APPROVED"))
                .andExpect(jsonPath("$.canDecide").value(false));

        // Duplicate approve -> 400 APPROVAL_ALREADY_DECIDED
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("APPROVAL_ALREADY_DECIDED"));

        // Verify Supplier 1 is SELECTED and Suppliers 2 & 3 are NOT_SELECTED
        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SELECTED"));
        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("NOT_SELECTED"));
        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("NOT_SELECTED"));

        // Verify audit logs recorded submission and approval
        Integer submitLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'APPROVAL_REQUEST' AND target_id = ? AND action = 'APPROVAL_SUBMITTED'",
                Integer.class, approvalId);
        Integer approveLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'APPROVAL_REQUEST' AND target_id = ? AND action = 'APPROVAL_APPROVED'",
                Integer.class, approvalId);
        assertThat(submitLogs).isEqualTo(1);
        assertThat(approveLogs).isEqualTo(1);
    }

    @Test
    void approverRejectionRequiresNoteAllowsResubmissionAndEnforcesTenantIsolation() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerAndApproveBuyer(adminToken, "ba" + tag);
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerAndApproveBuyer(adminToken, "bb" + tag);
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Sup One");
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Sup Two");
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAToken, "Rejection flow RFQ");
        publishRfq(buyerAToken, rfqId, List.of(sup1Id, sup2Id));

        long q1Id = submitQuotation(sup1Token, rfqId, 18500, 5, "Công nợ 30 ngày");
        long q2Id = submitQuotation(sup2Token, rfqId, 17900, 7, "Công nợ 15 ngày");

        // Submit approval selecting q1
        MvcResult firstSubmit = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", q1Id))))
                .andExpect(status().isCreated())
                .andReturn();
        long approval1Id = objectMapper.readTree(firstSubmit.getResponse().getContentAsString()).get("id").asLong();

        // Blank decisionNote rejected with 400 VALIDATION_ERROR
        mockMvc.perform(post("/api/buyer/approvals/" + approval1Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Valid reject moves RFQ to EVALUATING and keeps quotes UNDER_REVIEW
        mockMvc.perform(post("/api/buyer/approvals/" + approval1Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "Ưu tiên giá thấp hơn"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approval.status").value("REJECTED"))
                .andExpect(jsonPath("$.approval.rfqStatus").value("EVALUATING"));
        mockMvc.perform(get("/api/supplier/quotations").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("UNDER_REVIEW"));

        Integer rejectLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'APPROVAL_REQUEST' AND target_id = ? AND action = 'APPROVAL_REJECTED'",
                Integer.class, approval1Id);
        assertThat(rejectLogs).isEqualTo(1);

        // Resubmit choosing q2
        MvcResult secondSubmit = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", q2Id, "justification", "Đổi sang Sup Two"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.rfqStatus").value("PENDING_APPROVAL"))
                .andReturn();
        long approval2Id = objectMapper.readTree(secondSubmit.getResponse().getContentAsString()).get("id").asLong();

        // Cross-buyer isolation: Buyer B sees empty list and 403 ACCESS_DENIED on all endpoints
        mockMvc.perform(get("/api/buyer/approvals").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", q2Id))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/buyer/approvals/" + approval2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/approvals/" + approval2Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/approvals/" + approval2Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decisionNote", "Unauthorized"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Supplier gets 403 on Buyer approval endpoints
        mockMvc.perform(get("/api/buyer/approvals/" + approval2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/buyer/approvals/" + approval2Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isForbidden());
    }

    private void createUserInOrg(long orgId, String fullName, String email, UserRole role) {
        User user = userRepository.save(new User(
                orgId, fullName, email, "0900000000",
                passwordEncoder.encode("SecurePass123!"),
                role, UserStatus.ACTIVE
        ));
        createdUserIds.add(user.getId());
    }

    private long createDraftRfq(String buyerToken, String title) throws Exception {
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

    private long submitQuotation(String supToken, long rfqId, int unitPrice,
                                 int deliveryDays, String paymentTerms) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(unitPrice, deliveryDays, paymentTerms))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Map<String, Object> quotationPayload(int unitPrice, int deliveryDays, String paymentTerms) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", 500);
        body.put("deliveryDays", deliveryDays);
        body.put("paymentTerms", paymentTerms);
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", "Báo giá trình duyệt");
        return body;
    }

    private JsonNode registerAndApproveBuyer(String adminToken, String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T32 " + key,
                                "taxCode", "071" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t32-buyer-" + key + "@eproc.test",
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
                                "taxCode", "079" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t32-sup-" + key + "@eproc.test",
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
