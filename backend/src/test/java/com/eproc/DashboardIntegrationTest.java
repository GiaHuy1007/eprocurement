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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardIntegrationTest {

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
    void buyerAndSupplierDashboardsComputeLiveDbMetricsAndRespectDemoFilter() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "b" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode sup1 = registerAndApproveSupplier(adminToken, "s1" + tag, "Sup One");
        long sup1Id = sup1.at("/user/orgId").asLong();
        String sup1Token = sup1.at("/accessToken").asText();

        JsonNode sup2 = registerAndApproveSupplier(adminToken, "s2" + tag, "Sup Two");
        long sup2Id = sup2.at("/user/orgId").asLong();
        String sup2Token = sup2.at("/accessToken").asText();

        // Real RFQ 1: both suppliers quote -> 2/2 response rate, PO 1 = 9,000,000
        long rfq1Id = createAndPublishRfq(buyerToken, "Real RFQ 1", List.of(sup1Id, sup2Id));
        long q1Sup1 = submitQuotation(sup1Token, rfq1Id, 18000);
        submitQuotation(sup2Token, rfq1Id, 19000);
        approveAndIssuePo(buyerToken, rfq1Id, q1Sup1);

        // Demo RFQ 2: only sup1 quotes -> total 3/4 = 75.0%, PO 2 = 5,000,000 marked is_demo_data
        long rfq2Id = createAndPublishRfq(buyerToken, "Demo RFQ 2", List.of(sup1Id, sup2Id));
        long q2Sup1 = submitQuotation(sup1Token, rfq2Id, 10000);
        long po2Id = approveAndIssuePo(buyerToken, rfq2Id, q2Sup1);
        jdbcTemplate.update("UPDATE rfqs SET is_demo_data = TRUE WHERE id = ?", rfq2Id);
        jdbcTemplate.update("UPDATE purchase_orders SET is_demo_data = TRUE WHERE id = ?", po2Id);

        // Buyer dashboard including demo data
        mockMvc.perform(get("/api/buyer/dashboard")
                        .param("includeDemo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(true))
                .andExpect(jsonPath("$.totalRfqs").value(2))
                .andExpect(jsonPath("$.demoRfqCount").value(1))
                .andExpect(jsonPath("$.totalInvitations").value(4))
                .andExpect(jsonPath("$.totalQuotationsReceived").value(3))
                .andExpect(jsonPath("$.supplierResponseRatePercent").value(75.0))
                .andExpect(jsonPath("$.totalPos").value(2))
                .andExpect(jsonPath("$.demoPoCount").value(1))
                .andExpect(jsonPath("$.totalPoValue").value(14000000.0))
                .andExpect(jsonPath("$.avgProcessingHours").isNumber())
                .andExpect(jsonPath("$.monthlyPoSpend.length()").value(1))
                .andExpect(jsonPath("$.topSuppliers.length()").value(1))
                .andExpect(jsonPath("$.recentRfqs.length()").value(2));

        // Buyer dashboard excluding demo data
        mockMvc.perform(get("/api/buyer/dashboard")
                        .param("includeDemo", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(false))
                .andExpect(jsonPath("$.totalRfqs").value(1))
                .andExpect(jsonPath("$.demoRfqCount").value(0))
                .andExpect(jsonPath("$.totalInvitations").value(2))
                .andExpect(jsonPath("$.totalQuotationsReceived").value(2))
                .andExpect(jsonPath("$.supplierResponseRatePercent").value(100.0))
                .andExpect(jsonPath("$.totalPos").value(1))
                .andExpect(jsonPath("$.demoPoCount").value(0))
                .andExpect(jsonPath("$.totalPoValue").value(9000000.0));

        // Supplier 1 dashboard with and without demo filter
        mockMvc.perform(get("/api/supplier/dashboard")
                        .param("includeDemo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(true))
                .andExpect(jsonPath("$.invitedRfqCount").value(2))
                .andExpect(jsonPath("$.totalQuotations").value(2))
                .andExpect(jsonPath("$.selectedQuotations").value(2))
                .andExpect(jsonPath("$.winRatePercent").value(100.0))
                .andExpect(jsonPath("$.totalPos").value(2))
                .andExpect(jsonPath("$.totalPoValue").value(14000000.0));

        mockMvc.perform(get("/api/supplier/dashboard")
                        .param("includeDemo", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sup1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.containsDemoData").value(false))
                .andExpect(jsonPath("$.invitedRfqCount").value(1))
                .andExpect(jsonPath("$.totalPos").value(1))
                .andExpect(jsonPath("$.totalPoValue").value(9000000.0));
    }

    @Test
    void dashboardMetricsAreStrictlyTenantIsolatedAndRoleGuarded() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerB = registerAndApproveBuyer(adminToken, "bb" + tag);
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode sup = registerAndApproveSupplier(adminToken, "s" + tag, "Empty Sup");
        String supToken = sup.at("/accessToken").asText();

        mockMvc.perform(get("/api/buyer/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRfqs").value(0))
                .andExpect(jsonPath("$.totalPos").value(0))
                .andExpect(jsonPath("$.totalPoValue").value(0))
                .andExpect(jsonPath("$.avgProcessingHours").doesNotExist())
                .andExpect(jsonPath("$.topSuppliers.length()").value(0));

        mockMvc.perform(get("/api/buyer/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/supplier/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden());
    }

    private long createAndPublishRfq(String buyerToken, String title, List<Long> supplierIds) throws Exception {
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

        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", supplierIds))))
                .andExpect(status().isOk());
        return rfqId;
    }

    private long submitQuotation(String supToken, long rfqId, int unitPrice) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", 500);
        body.put("deliveryDays", 5);
        body.put("paymentTerms", "Công nợ 30 ngày");
        body.put("validUntil", LocalDate.now().plusDays(10).toString());

        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long approveAndIssuePo(String buyerToken, long rfqId, long quotationId) throws Exception {
        MvcResult appRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/approval-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quotationId", quotationId))))
                .andExpect(status().isCreated())
                .andReturn();
        long approvalId = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/buyer/approvals/" + approvalId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk());

        MvcResult poRes = mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/po")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(poRes.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode registerAndApproveBuyer(String adminToken, String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T42 " + key,
                                "taxCode", "021" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t42-buyer-" + key + "@eproc.test",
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
                                "taxCode", "029" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t42-sup-" + key + "@eproc.test",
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
