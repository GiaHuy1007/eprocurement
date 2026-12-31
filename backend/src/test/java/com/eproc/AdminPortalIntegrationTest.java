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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminPortalIntegrationTest {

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

    @AfterEach
    void tearDown() {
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
        createdUserIds.clear();
        createdOrgIds.clear();
    }

    @Test
    void defaultAdminCanLoginAndReadSummary() throws Exception {
        JsonNode admin = login("admin@procurevn.demo", "Admin@123456");
        String adminToken = admin.at("/accessToken").asText();

        mockMvc.perform(get("/api/admin/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeUsers").isNumber())
                .andExpect(jsonPath("$.pendingOrganizations").isNumber());
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        JsonNode buyer = registerBuyer(uniqueKey());
        String buyerToken = buyer.at("/accessToken").asText();
        long buyerOrgId = buyer.at("/user/orgId").asLong();

        mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        for (String path : List.of("/api/admin/summary", "/api/admin/organizations", "/api/admin/users", "/api/admin/audit-logs")) {
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void adminApproveRejectSuspendFlowTakesEffectImmediately() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        JsonNode buyer = registerBuyer(uniqueKey());
        String buyerToken = buyer.at("/accessToken").asText();
        long buyerOrgId = buyer.at("/user/orgId").asLong();

        MockMultipartFile pdf = new MockMultipartFile(
                "file", "rfq-spec.pdf", "application/pdf", "%PDF-1.4 spec".getBytes(StandardCharsets.UTF_8));

        // Before approval: uploading RFQ_DOC is blocked
        mockMvc.perform(multipart("/api/files/upload")
                        .file(pdf)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        // Approve -> immediate effect on existing JWT
        mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.rejectionReason").doesNotExist());

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orgStatus").value("APPROVED"));

        // Suspend
        mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Kiểm tra vi phạm"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orgStatus").value("SUSPENDED"));

        // Reject requires reason
        JsonNode otherBuyer = registerBuyer(uniqueKey());
        long otherOrgId = otherBuyer.at("/user/orgId").asLong();
        mockMvc.perform(patch("/api/admin/organizations/" + otherOrgId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/admin/organizations/" + otherOrgId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Thiếu giấy phép kinh doanh"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Thiếu giấy phép kinh doanh"));

        Integer approvedAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'ORG_APPROVED' AND target_id = ?",
                Integer.class, buyerOrgId);
        assertThat(approvedAudits).isEqualTo(1);
    }

    @Test
    void adminCanViewAndDownloadSupplierCertificate() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        JsonNode sup = registerSupplier(uniqueKey());
        String supToken = sup.at("/accessToken").asText();
        long supOrgId = sup.at("/user/orgId").asLong();

        MockMultipartFile cert = new MockMultipartFile(
                "file", "gpkd.pdf", "application/pdf", "%PDF-1.4 gpkd".getBytes(StandardCharsets.UTF_8));
        MvcResult upload = mockMvc.perform(multipart("/api/files/upload")
                        .file(cert)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(supOrgId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isCreated())
                .andReturn();
        long fileId = objectMapper.readTree(upload.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/admin/organizations/" + supOrgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificates[0].id").value(fileId));

        mockMvc.perform(get("/api/files/" + fileId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().bytes("%PDF-1.4 gpkd".getBytes(StandardCharsets.UTF_8)));

        Integer dlAudit = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'DOCUMENT_DOWNLOADED' AND target_id = ?",
                Integer.class, fileId);
        assertThat(dlAudit).isEqualTo(1);
    }

    @Test
    void adminUserLockUnlockPreventsSelfLockAndHidesPasswords() throws Exception {
        JsonNode admin = login("admin@procurevn.demo", "Admin@123456");
        String adminToken = admin.at("/accessToken").asText();
        long adminUserId = admin.at("/user/userId").asLong();

        JsonNode buyer = registerBuyer(uniqueKey());
        String buyerToken = buyer.at("/accessToken").asText();
        long buyerUserId = buyer.at("/user/userId").asLong();

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("$2a$"))));

        // Cannot lock self
        mockMvc.perform(patch("/api/admin/users/" + adminUserId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_LOCK_SELF"));

        // Lock buyer -> immediate 403 ACCOUNT_LOCKED on existing JWT
        mockMvc.perform(patch("/api/admin/users/" + buyerUserId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Unlock buyer -> immediate 200
        mockMvc.perform(patch("/api/admin/users/" + buyerUserId + "/unlock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk());
    }

    @Test
    void adminAuditLogsFilterAndPaginationWork() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();
        JsonNode buyer = registerBuyer(uniqueKey());
        long buyerOrgId = buyer.at("/user/orgId").asLong();

        mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "ORG_APPROVED")
                        .param("page", "0")
                        .param("size", "5")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.items[0].action").value("ORG_APPROVED"))
                .andExpect(jsonPath("$.items[0].actorEmail").value("admin@procurevn.demo"))
                .andExpect(jsonPath("$.items[0].actorOrgName").value("ProcureVN Platform"));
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
                                "companyName", "An Việt Test " + key,
                                "taxCode", "031" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "adm-buyer-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
    }

    private JsonNode registerSupplier(String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Bao Bì Test " + key,
                                "taxCode", "039" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "adm-sup-" + key + "@eproc.test",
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
