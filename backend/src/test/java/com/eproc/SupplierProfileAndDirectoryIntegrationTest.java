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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SupplierProfileAndDirectoryIntegrationTest {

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
    private final List<Long> createdQuoteIds = new ArrayList<>();
    private final List<Long> createdPoIds = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (Long poId : createdPoIds) {
            jdbcTemplate.update("DELETE FROM supplier_reviews WHERE po_id = ?", poId);
            jdbcTemplate.update("DELETE FROM purchase_orders WHERE id = ?", poId);
        }
        for (Long quoteId : createdQuoteIds) {
            jdbcTemplate.update("DELETE FROM quotations WHERE id = ?", quoteId);
        }
        for (Long rfqId : createdRfqIds) {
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
        createdPoIds.clear();
        createdQuoteIds.clear();
        createdRfqIds.clear();
        createdUserIds.clear();
        createdOrgIds.clear();
    }

    @Test
    void supplierCanViewAndUpdateOwnProfileWithoutChangingLegalIdentity() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String key = uniqueKey();
        JsonNode sup = registerSupplier(key, "Bao Bì Cũ", "Bao bì carton");
        long orgId = sup.at("/user/orgId").asLong();
        String originalTax = sup.at("/user/taxCode").asText();
        String originalName = sup.at("/user/orgName").asText();
        approveOrg(adminToken, orgId);
        String supToken = sup.at("/accessToken").asText();

        mockMvc.perform(get("/api/supplier/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taxCode").value(originalTax))
                .andExpect(jsonPath("$.name").value(originalName));

        mockMvc.perform(put("/api/supplier/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "address", "KCN VSIP 1, Bình Dương",
                                "contactPerson", "Lê Văn Mới",
                                "phone", "0988777666",
                                "categories", "Bao bì carton, Pallet gỗ",
                                "productsServices", "Thùng carton 5 lớp in flexo",
                                "capabilities", "120.000 thùng/tháng"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(originalName))
                .andExpect(jsonPath("$.taxCode").value(originalTax))
                .andExpect(jsonPath("$.address").value("KCN VSIP 1, Bình Dương"))
                .andExpect(jsonPath("$.categories").value("Bao bì carton, Pallet gỗ"))
                .andExpect(jsonPath("$.capabilities").value("120.000 thùng/tháng"));

        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'SUPPLIER_PROFILE_UPDATED' AND target_id = ?",
                Integer.class, orgId);
        assertThat(auditCount).isEqualTo(1);
    }

    @Test
    void buyerDirectoryListsOnlyApprovedSuppliersAndFiltersByCategory() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerBuyer(tag);
        approveOrg(adminToken, buyer.at("/user/orgId").asLong());
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode supCarton = registerSupplier("c" + tag, "Minh Phát " + tag, "Bao bì carton " + tag + ", Đóng gói");
        long supCartonId = supCarton.at("/user/orgId").asLong();
        approveOrg(adminToken, supCartonId);

        JsonNode supOffice = registerSupplier("o" + tag, "Văn Phòng " + tag, "Văn phòng phẩm " + tag);
        long supOfficeId = supOffice.at("/user/orgId").asLong();
        approveOrg(adminToken, supOfficeId);

        JsonNode supPending = registerSupplier("p" + tag, "Chờ Duyệt " + tag, "Bao bì carton " + tag);
        long supPendingId = supPending.at("/user/orgId").asLong();

        mockMvc.perform(get("/api/buyer/suppliers")
                        .param("q", tag)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/buyer/suppliers")
                        .param("category", "Bao bì carton " + tag)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(supCartonId));

        mockMvc.perform(get("/api/buyer/suppliers/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bao bì carton " + tag)))
                .andExpect(content().string(containsString("Văn phòng phẩm " + tag)));

        mockMvc.perform(get("/api/buyer/suppliers/" + supPendingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SUPPLIER_NOT_FOUND"));
    }

    @Test
    void buyerSeesAnonymizedReviewsOwnPoCountAndDownloadsApprovedCertOnly() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerBuyer("a" + tag);
        approveOrg(adminToken, buyerA.at("/user/orgId").asLong());
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerBuyer("b" + tag);
        long buyerBOrgId = buyerB.at("/user/orgId").asLong();
        long buyerBUserId = buyerB.at("/user/userId").asLong();
        String buyerBName = buyerB.at("/user/orgName").asText();
        approveOrg(adminToken, buyerBOrgId);

        JsonNode supA = registerSupplier("sa" + tag, "Sup Approved " + tag, "Bao bì carton");
        long supAOrgId = supA.at("/user/orgId").asLong();
        long supAUserId = supA.at("/user/userId").asLong();
        approveOrg(adminToken, supAOrgId);

        JsonNode supB = registerSupplier("sb" + tag, "Sup Competitor " + tag, "Bao bì carton");
        approveOrg(adminToken, supB.at("/user/orgId").asLong());

        JsonNode supPending = registerSupplier("sp" + tag, "Sup Pending " + tag, "Bao bì carton");
        long supPendingOrgId = supPending.at("/user/orgId").asLong();

        // Insert a PO + review owned by Buyer B for Supplier A
        long rfqId = jdbcTemplate.queryForObject("""
                INSERT INTO rfqs (code, buyer_org_id, created_by, title, item_name, quantity, unit, delivery_location, quotation_deadline, status)
                VALUES (?, ?, ?, 'Test RFQ', 'Thùng carton', 500, 'thùng', 'TP.HCM', ?, 'PO_ISSUED')
                RETURNING id
                """, Long.class, "RFQ-T21-" + tag, buyerBOrgId, buyerBUserId,
                java.sql.Timestamp.from(Instant.now().plus(3, ChronoUnit.DAYS)));
        createdRfqIds.add(rfqId);

        long quoteId = jdbcTemplate.queryForObject("""
                INSERT INTO quotations (rfq_id, supplier_org_id, submitted_by, unit_price, quantity, total_price, delivery_days, payment_terms, valid_until, status)
                VALUES (?, ?, ?, 18000, 500, 9000000, 5, 'Net 30', ?, 'SELECTED')
                RETURNING id
                """, Long.class, rfqId, supAOrgId, supAUserId,
                java.sql.Date.valueOf(LocalDate.now().plusDays(15)));
        createdQuoteIds.add(quoteId);

        long poId = jdbcTemplate.queryForObject("""
                INSERT INTO purchase_orders (po_number, rfq_id, quotation_id, buyer_org_id, supplier_org_id, issued_by, total_amount, delivery_location, status)
                VALUES (?, ?, ?, ?, ?, ?, 9000000, 'TP.HCM', 'COMPLETED')
                RETURNING id
                """, Long.class, "PO-T21-" + tag, rfqId, quoteId, buyerBOrgId, supAOrgId, buyerBUserId);
        createdPoIds.add(poId);

        jdbcTemplate.update("""
                INSERT INTO supplier_reviews (po_id, buyer_org_id, supplier_org_id, rating, comment)
                VALUES (?, ?, ?, 5, 'Giao đúng hẹn, chất lượng tốt')
                """, poId, buyerBOrgId, supAOrgId);

        // Upload ORG_CERT for approved Supplier A and pending Supplier P
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "iso.pdf", "application/pdf", "%PDF-1.4 iso".getBytes(StandardCharsets.UTF_8));
        long certAId = uploadCert(supA.at("/accessToken").asText(), supAOrgId, pdf);
        long certPId = uploadCert(supPending.at("/accessToken").asText(), supPendingOrgId, pdf);

        // Buyer A sees anonymized review from Buyer B and myPoCount = 0
        mockMvc.perform(get("/api/buyer/suppliers/" + supAOrgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.myPoCount").value(0))
                .andExpect(jsonPath("$.reviews[0].comment").value("Giao đúng hẹn, chất lượng tốt"))
                .andExpect(jsonPath("$.reviews[0].reviewerLabel").value("Doanh nghiệp mua đã xác minh"))
                .andExpect(jsonPath("$.reviews[0].ownReview").value(false))
                .andExpect(content().string(not(containsString(buyerBName))));

        // Buyer A downloads approved Supplier A's cert -> 200
        mockMvc.perform(get("/api/files/" + certAId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk());

        // Competitor Supplier B cannot download Supplier A's cert -> 403
        mockMvc.perform(get("/api/files/" + certAId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supB.at("/accessToken").asText()))
                .andExpect(status().isForbidden());

        // Buyer A cannot download pending Supplier P's cert -> 403
        mockMvc.perform(get("/api/files/" + certPId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void crossRoleAndUnverifiedAccessBlocked() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode pendingBuyer = registerBuyer("pb" + tag);
        JsonNode pendingSup = registerSupplier("ps" + tag, "Pending Sup " + tag, "Bao bì");
        JsonNode approvedBuyer = registerBuyer("ab" + tag);
        approveOrg(adminToken, approvedBuyer.at("/user/orgId").asLong());
        JsonNode approvedSup = registerSupplier("as" + tag, "Approved Sup " + tag, "Bao bì");
        approveOrg(adminToken, approvedSup.at("/user/orgId").asLong());

        mockMvc.perform(get("/api/buyer/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedSup.at("/accessToken").asText()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/supplier/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedBuyer.at("/accessToken").asText()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/buyer/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingBuyer.at("/accessToken").asText()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));
        mockMvc.perform(get("/api/supplier/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingSup.at("/accessToken").asText()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));
    }

    private long uploadCert(String token, long orgId, MockMultipartFile file) throws Exception {
        MvcResult res = mockMvc.perform(multipart("/api/files/upload")
                        .file(file)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(orgId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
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
                                "companyName", "Buyer T21 " + key,
                                "taxCode", "031" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t21-buyer-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
    }

    private JsonNode registerSupplier(String key, String name, String categories) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", name,
                                "taxCode", "039" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t21-sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", "SecurePass123!",
                                "categories", categories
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
