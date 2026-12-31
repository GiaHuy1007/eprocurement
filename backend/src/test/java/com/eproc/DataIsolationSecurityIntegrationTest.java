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
class DataIsolationSecurityIntegrationTest {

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
    void uninvitedSupplierGets403WhenViewingOrQuotingRfqAndDownloadingRfqDoc() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "b" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode supA = registerAndApproveSupplier(adminToken, "sa" + tag, "Invited Sup");
        long supAId = supA.at("/user/orgId").asLong();
        String supAToken = supA.at("/accessToken").asText();

        JsonNode supB = registerAndApproveSupplier(adminToken, "sb" + tag, "Uninvited Sup");
        String supBToken = supB.at("/accessToken").asText();

        // Published RFQ inviting Supplier A only, with RFQ_DOC attached
        long openRfqId = createDraftRfq(buyerToken, "Open private RFQ", false, 15000000);
        long openDocId = uploadFile(buyerToken, "RFQ_DOC", openRfqId, "open-spec.pdf");
        publishRfq(buyerToken, openRfqId, List.of(supAId));

        // Uninvited Supplier B sees empty list and 403 on detail, quote submit, and RFQ_DOC download
        mockMvc.perform(get("/api/supplier/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + supBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/supplier/rfqs/" + openRfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + supBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));
        mockMvc.perform(post("/api/supplier/rfqs/" + openRfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(15000, 500, "Uninvited quote"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));
        mockMvc.perform(get("/api/files/" + openDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Draft RFQ invited in DB + RFQ_DOC: even invited Supplier A gets 403 while still DRAFT
        long draftRfqId = createDraftRfq(buyerToken, "Draft private RFQ", false, 9000000);
        long draftDocId = uploadFile(buyerToken, "RFQ_DOC", draftRfqId, "draft-spec.pdf");
        jdbcTemplate.update(
                "INSERT INTO rfq_invitations (rfq_id, supplier_org_id, status) VALUES (?, ?, 'INVITED')",
                draftRfqId, supAId);

        mockMvc.perform(get("/api/supplier/rfqs/" + draftRfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_INVITED"));
        mockMvc.perform(get("/api/files/" + draftDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void supplierACannotViewCompetitorQuotationOrAttachmentsGets403() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "b" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode supA = registerAndApproveSupplier(adminToken, "sa" + tag, "Alpha Packaging");
        long supAId = supA.at("/user/orgId").asLong();
        String supAToken = supA.at("/accessToken").asText();

        JsonNode supB = registerAndApproveSupplier(adminToken, "sb" + tag, "BetaCompetitorCorp");
        long supBId = supB.at("/user/orgId").asLong();
        String supBToken = supB.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerToken, "Sealed competition RFQ", false, 20000000);
        publishRfq(buyerToken, rfqId, List.of(supAId, supBId));

        long supAQuoteId = submitQuotation(supAToken, rfqId, 19111, 500, "ALPHA-SECRET-NOTE");
        long supADocId = uploadFile(supAToken, "QUOTATION_DOC", supAQuoteId, "alpha-quote.pdf");

        long supBQuoteId = submitQuotation(supBToken, rfqId, 17333, 500, "BETA-SECRET-NOTE");
        long supBDocId = uploadFile(supBToken, "QUOTATION_DOC", supBQuoteId, "beta-quote.pdf");

        // Supplier A cannot access Supplier B's quotation by ID or attachment
        mockMvc.perform(get("/api/supplier/quotations/" + supBQuoteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/files/" + supBDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        MockMultipartFile spoofFile = new MockMultipartFile(
                "file", "spoof.pdf", "application/pdf", "%PDF-1.4 spoof".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(spoofFile)
                        .param("entityType", "QUOTATION_DOC")
                        .param("entityId", String.valueOf(supBQuoteId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Supplier A list and RFQ detail never leak Supplier B's name, prices, or notes
        String supAQuotesBody = mockMvc.perform(get("/api/supplier/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        assertThat(supAQuotesBody)
                .doesNotContain("BetaCompetitorCorp")
                .doesNotContain("17333")
                .doesNotContain("8666500")
                .doesNotContain("BETA-SECRET-NOTE");

        String supARfqDetailBody = mockMvc.perform(get("/api/supplier/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(supARfqDetailBody)
                .doesNotContain("BetaCompetitorCorp")
                .doesNotContain("17333")
                .doesNotContain("8666500")
                .doesNotContain("BETA-SECRET-NOTE");

        // Positive check: Supplier A can read own quotation and download own attachment
        mockMvc.perform(get("/api/supplier/quotations/" + supAQuoteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(supAQuoteId));
        mockMvc.perform(get("/api/files/" + supADocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isOk());
    }

    @Test
    void supplierJsonOmitsTargetBudgetWhenNotAllowedAndShowsWhenEnabled() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "b" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode sup = registerAndApproveSupplier(adminToken, "s" + tag, "Budget Check Sup");
        long supId = sup.at("/user/orgId").asLong();
        String supToken = sup.at("/accessToken").asText();

        // Hidden budget RFQ
        long hiddenRfqId = createDraftRfq(buyerToken, "Hidden budget RFQ", false, 12345678);
        publishRfq(buyerToken, hiddenRfqId, List.of(supId));

        String listBody = mockMvc.perform(get("/api/supplier/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(listBody).doesNotContain("targetBudget").doesNotContain("12345678");

        String detailBody = mockMvc.perform(get("/api/supplier/rfqs/" + hiddenRfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showBudgetToSupplier").value(false))
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(detailBody).has("targetBudget")).isFalse();
        assertThat(detailBody).doesNotContain("targetBudget").doesNotContain("12345678");

        MvcResult quoteRes = mockMvc.perform(post("/api/supplier/rfqs/" + hiddenRfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(18000, 500, "Quote body"))))
                .andExpect(status().isOk())
                .andReturn();
        String quoteBody = quoteRes.getResponse().getContentAsString();
        long quoteId = objectMapper.readTree(quoteBody).get("id").asLong();
        assertThat(quoteBody).doesNotContain("targetBudget").doesNotContain("12345678");

        String myQuotesBody = mockMvc.perform(get("/api/supplier/quotations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(myQuotesBody).doesNotContain("targetBudget").doesNotContain("12345678");

        String singleQuoteBody = mockMvc.perform(get("/api/supplier/quotations/" + quoteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(singleQuoteBody).doesNotContain("targetBudget").doesNotContain("12345678");

        // Visible budget RFQ exposes targetBudget when explicitly allowed
        long visibleRfqId = createDraftRfq(buyerToken, "Visible budget RFQ", true, 87654321);
        publishRfq(buyerToken, visibleRfqId, List.of(supId));

        mockMvc.perform(get("/api/supplier/rfqs/" + visibleRfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showBudgetToSupplier").value(true))
                .andExpect(jsonPath("$.targetBudget").value(87654321.0));
    }

    @Test
    void supplierSubmittingOrUpdatingQuotationAfterDeadlineGets400() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyer = registerAndApproveBuyer(adminToken, "b" + tag);
        String buyerToken = buyer.at("/accessToken").asText();

        JsonNode supA = registerAndApproveSupplier(adminToken, "sa" + tag, "Early Sup");
        long supAId = supA.at("/user/orgId").asLong();
        String supAToken = supA.at("/accessToken").asText();

        JsonNode supB = registerAndApproveSupplier(adminToken, "sb" + tag, "Late Sup");
        long supBId = supB.at("/user/orgId").asLong();
        String supBToken = supB.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerToken, "Deadline test RFQ", false, 15000000);
        publishRfq(buyerToken, rfqId, List.of(supAId, supBId));

        // Supplier A submits quote and uploads doc before deadline
        long supAQuoteId = submitQuotation(supAToken, rfqId, 19000, 500, "Before deadline");
        uploadFile(supAToken, "QUOTATION_DOC", supAQuoteId, "before-deadline.pdf");

        // Move deadline into the past
        jdbcTemplate.update("UPDATE rfqs SET quotation_deadline = NOW() - INTERVAL '5 minutes' WHERE id = ?", rfqId);

        // Supplier B cannot submit first quote after deadline
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(17000, 500, "Too late"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_DEADLINE_PASSED"));
        Integer supBQuoteCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM quotations WHERE rfq_id = ? AND supplier_org_id = ?",
                Integer.class, rfqId, supBId);
        assertThat(supBQuoteCount).isZero();

        // Supplier A cannot update quote or upload new QUOTATION_DOC after deadline
        mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(16000, 500, "Late update"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_DEADLINE_PASSED"));

        MockMultipartFile lateDoc = new MockMultipartFile(
                "file", "late.pdf", "application/pdf", "%PDF-1.4 late".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(lateDoc)
                        .param("entityType", "QUOTATION_DOC")
                        .param("entityId", String.valueOf(supAQuoteId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RFQ_DEADLINE_PASSED"));

        // Detail reflects closed submission state
        mockMvc.perform(get("/api/supplier/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canSubmitQuotation").value(false));
    }

    @Test
    void buyerBCannotAccessBuyerARfqOrQuotationsGets403() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        String tag = uniqueKey();

        JsonNode buyerA = registerAndApproveBuyer(adminToken, "ba" + tag);
        String buyerAToken = buyerA.at("/accessToken").asText();

        JsonNode buyerB = registerAndApproveBuyer(adminToken, "bb" + tag);
        String buyerBToken = buyerB.at("/accessToken").asText();

        JsonNode supA = registerAndApproveSupplier(adminToken, "sa" + tag, "BuyerA Supplier");
        long supAId = supA.at("/user/orgId").asLong();
        String supAToken = supA.at("/accessToken").asText();

        long rfqId = createDraftRfq(buyerAToken, "Buyer A confidential RFQ", false, 10000000);
        long rfqDocId = uploadFile(buyerAToken, "RFQ_DOC", rfqId, "buyer-a-spec.pdf");
        publishRfq(buyerAToken, rfqId, List.of(supAId));

        long supAQuoteId = submitQuotation(supAToken, rfqId, 18500, 500, "For Buyer A only");
        long quoteDocId = uploadFile(supAToken, "QUOTATION_DOC", supAQuoteId, "buyer-a-quote.pdf");

        // Buyer B list does not leak Buyer A's RFQ
        mockMvc.perform(get("/api/buyer/rfqs").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Buyer B gets 403 ACCESS_DENIED on every mutation/read of Buyer A's RFQ and documents
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId).header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(put("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rfqPayload("Tamper", false, 1000))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(supAId)))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/invitations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", List.of(supAId)))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(patch("/api/buyer/rfqs/" + rfqId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        MockMultipartFile spoofRfqDoc = new MockMultipartFile(
                "file", "spoof-rfq.pdf", "application/pdf", "%PDF-1.4 spoof".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(spoofRfqDoc)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", String.valueOf(rfqId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/files/" + rfqDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/files/" + quoteDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Cross-role route protection
        mockMvc.perform(get("/api/supplier/quotations/" + supAQuoteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supAToken))
                .andExpect(status().isForbidden());

        // Non-existent RFQ still returns 404 RFQ_NOT_FOUND
        mockMvc.perform(get("/api/buyer/rfqs/999999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerBToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RFQ_NOT_FOUND"));

        // Positive check: Buyer A accesses own RFQ, own RFQ_DOC, and invited Supplier A's QUOTATION_DOC
        mockMvc.perform(get("/api/buyer/rfqs/" + rfqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + rfqDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + quoteDocId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerAToken))
                .andExpect(status().isOk());
    }

    private long createDraftRfq(String buyerToken, String title, boolean showBudget, int budget) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/buyer/rfqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rfqPayload(title, showBudget, budget))))
                .andExpect(status().isCreated())
                .andReturn();
        long rfqId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        createdRfqIds.add(rfqId);
        return rfqId;
    }

    private Map<String, Object> rfqPayload(String title, boolean showBudget, int budget) {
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
        return body;
    }

    private void publishRfq(String buyerToken, long rfqId, List<Long> supplierOrgIds) throws Exception {
        mockMvc.perform(post("/api/buyer/rfqs/" + rfqId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("supplierOrgIds", supplierOrgIds))))
                .andExpect(status().isOk());
    }

    private long submitQuotation(String supToken, long rfqId, int unitPrice, int quantity, String notes) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/supplier/rfqs/" + rfqId + "/quotation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quotationPayload(unitPrice, quantity, notes))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Map<String, Object> quotationPayload(int unitPrice, int quantity, String notes) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unitPrice", unitPrice);
        body.put("quantity", quantity);
        body.put("deliveryDays", 4);
        body.put("paymentTerms", "Công nợ 30 ngày");
        body.put("validUntil", LocalDate.now().plusDays(10).toString());
        body.put("notes", notes);
        return body;
    }

    private long uploadFile(String token, String entityType, long entityId, String filename) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", filename, "application/pdf", ("%PDF-1.4 " + filename).getBytes(StandardCharsets.UTF_8));
        MvcResult res = mockMvc.perform(multipart("/api/files/upload")
                        .file(file)
                        .param("entityType", entityType)
                        .param("entityId", String.valueOf(entityId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode registerAndApproveBuyer(String adminToken, String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt T24 " + key,
                                "taxCode", "051" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "t24-buyer-" + key + "@eproc.test",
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
                                "taxCode", "059" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "t24-sup-" + key + "@eproc.test",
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
