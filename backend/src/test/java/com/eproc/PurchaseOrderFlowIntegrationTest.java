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
class PurchaseOrderFlowIntegrationTest {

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
    void fullPoLifecycleApprovalGateCodeFormatSupplierTransitionsAndBuyerReview() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerAdmin = registerAndApproveBuyer(adminToken, "ba" + tag);
        long buyerOrgId = buyerAdmin.at("/user/orgId").asLong();
        String buyerAdminToken = buyerAdmin.at("/accessToken").asText();

        String staffEmail = "po-staff-" + tag + "@eproc.test";
        String approverEmail = "po-approver-" + tag + "@eproc.test";
        createUserInOrg(buyerOrgId, "Nhân viên Mua", staffEmail, UserRole.BUYER_STAFF);
        createUserInOrg(buyerOrgId, "Người Duyệt", approverEmail, UserRole.BUYER_APPROVER);
        String staffToken = login(staffEmail, "SecurePass123!").at("/accessToken").asText();
        String approverToken = login(approverEmail, "SecurePass123!").at("/accessToken").asText();

        JsonNode sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Bao Bì Minh Phát");
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Carton Đại Nam");
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAdminToken, "PO 500 thùng carton");
        publishRfq(buyerAdminToken, rfqId, List.of(sup1Id, sup2Id));

        long q1Id = submitQuotation(sup1Token, rfqId, 18500, 5, "Công nợ 30 ngày");
        submitQuotation(sup2Token, rfqId, 19200, 6, "Công nợ 15 ngày");

        // Cannot issue PO while RFQ is OPEN -> 400 APPROVAL_REQUIRED
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"));

        // Submit approval -> still cannot issue PO while PENDING_APPROVAL -> 400 APPROVAL_REQUIRED
        long approvalId = submitApproval(staffToken, rfqId, q1Id);
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"));

        // Approve
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approval.status").value("APPROVED"));

        // BUYER_STAFF cannot issue PO -> 403 APPROVER_ROLE_REQUIRED
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("APPROVER_ROLE_REQUIRED"));

        // BUYER_APPROVER issues PO -> 201 CREATED with PO-YYYY-NNN format
        MvcResult poRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andExpect(jsonPath("$.totalAmount").value(9250000.0))
                .andExpect(jsonPath("$.supplierOrgId").value(sup1Id))
                .andReturn();
        JsonNode poJson = objectMapper.readTree(poRes.getResponse().getContentAsString());
        long poId = poJson.get("id").asLong();
        String poNumber = poJson.get("poNumber").asText();
        assertThat(poNumber).matches("^PO-\\d{4}-\\d{3,}$");

        // RFQ transitioned to PO_ISSUED and duplicate PO issuance returns 409 PO_ALREADY_EXISTS
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PO_ISSUED"));
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approverToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PO_ALREADY_EXISTS"));

        // Winning Supplier 1 sees PO; losing Supplier 2 sees [] and 403 on detail/update
        mockMvc.perform(get("/api/supplier/pos").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(poId));
        mockMvc.perform(get("/api/supplier/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poNumber").value(poNumber));

        mockMvc.perform(get("/api/supplier/pos").header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/supplier/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Invalid skip transition ISSUED -> COMPLETED rejected
        mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PO_TRANSITION"));

        // Valid forward transitions: ISSUED -> CONFIRMED -> DELIVERING -> COMPLETED
        mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "DELIVERING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERING"));

        // Cannot review while DELIVERING -> 400 PO_NOT_COMPLETED
        mockMvc.perform(post("/api/buyer/pos/" + poId + "/review")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("rating", 5, "comment", "Sớm"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PO_NOT_COMPLETED"));

        mockMvc.perform(patch("/api/supplier/pos/" + poId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Review after COMPLETED succeeds, duplicate review rejected, Supplier Directory reflects rating
        mockMvc.perform(post("/api/buyer/pos/" + poId + "/review")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("rating", 5, "comment", "Giao đúng hẹn, chất lượng tốt"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.canReview").value(false))
                .andExpect(jsonPath("$.review.rating").value(5));
        mockMvc.perform(post("/api/buyer/pos/" + poId + "/review")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("rating", 4, "comment", "Trùng"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PO_ALREADY_REVIEWED"));

        mockMvc.perform(get("/api/buyer/suppliers/" + sup1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.myPoCount").value(1));

        // Verify audit logs
        assertThat(countAudit(poId, "PO_ISSUED")).isEqualTo(1);
        assertThat(countAudit(poId, "PO_STATUS_UPDATED")).isEqualTo(3);
        assertThat(countAudit(poId, "SUPPLIER_REVIEWED")).isEqualTo(1);
    }

    @Test
    void crossBuyerAndCrossRolePoIsolation() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerAndApproveBuyer(adminToken, "ba" + tag);
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerAndApproveBuyer(adminToken, "bb" + tag);
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode sup = registerAndApproveSupplier(adminToken, "s" + tag, "Isolated PO Sup");
        long supId = sup.at("/user/orgId").asLong();
        String supToken = sup.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAToken, "Tenant isolated PO RFQ");
        publishRfq(buyerAToken, rfqId, List.of(supId));
        long qId = submitQuotation(supToken, rfqId, 18000, 5, "Công nợ 30 ngày");
        long approvalId = submitApproval(buyerAToken, rfqId, qId);
        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk());

        // Buyer B cannot issue PO for Buyer A's RFQ
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        MvcResult poRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isCreated())
                .andReturn();
        long poId = objectMapper.readTree(poRes.getResponse().getContentAsString()).get("id").asLong();

        // Buyer B sees empty list and 403 ACCESS_DENIED on Buyer A's PO
        mockMvc.perform(get("/api/buyer/pos").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/buyer/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/pos/" + poId + "/review")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("rating", 1, "comment", "Cross tenant"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Cross-role route guards
        mockMvc.perform(get("/api/buyer/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/supplier/pos/" + poId).header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isForbidden());
    }

    private Integer countAudit(long poId, String action) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE target_type = 'PURCHASE_ORDER' AND target_id = ? AND action = ?",
                Integer.class, poId, action);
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
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", 500);
        body.put("deliveryDays", deliveryDays);
        body.put("paymentTerms", paymentTerms);
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", "Báo giá PO test");

        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long submitApproval(String token, long rfqId, long quotationId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", quotationId))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode registerAndApproveBuyer(String adminToken, String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T33 " + key,
                                "taxCode", "081" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t33-buyer-" + key + "@eproc.test",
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
                                "taxCode", "089" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t33-sup-" + key + "@eproc.test",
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
