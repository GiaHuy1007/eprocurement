package com.eproc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AuthAndFileIntegrationTest {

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
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE user_id = ?", userId);
        }
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_org_id = ?", orgId);
            jdbcTemplate.update("DELETE FROM attachments WHERE owner_org_id = ?", orgId);
        }
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM organizations WHERE id = ?", orgId);
        }
        createdUserIds.clear();
        createdOrgIds.clear();
    }

    @Test
    void registerBuyerAndRejectDuplicates() throws Exception {
        String key = uniqueKey();
        String email = "buyer-" + key + "@eproc.test";
        String taxCode = "031" + key;

        MvcResult result = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Công ty An Việt " + key,
                                "taxCode", taxCode,
                                "address", "12 Nguyễn Trãi, Q.1, TP.HCM",
                                "contactPerson", "Nguyễn Văn A",
                                "email", email,
                                "phone", "0901234567",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.orgStatus").value("PENDING"))
                .andExpect(jsonPath("$.user.role").value("BUYER_ADMIN"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("SecurePass123!"))))
                .andReturn();

        JsonNode json = trackCreated(result);
        long orgId = json.at("/user/orgId").asLong();
        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'REGISTER_ORG' AND actor_org_id = ?",
                Integer.class, orgId);
        assertThat(auditCount).isEqualTo(1);

        // Duplicate email -> 409
        mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Khác " + key,
                                "taxCode", "032" + key,
                                "address", "Hà Nội",
                                "contactPerson", "Người B",
                                "email", email,
                                "phone", "0901234568",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));

        // Duplicate taxCode -> 409
        mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Khác " + key,
                                "taxCode", taxCode,
                                "address", "Hà Nội",
                                "contactPerson", "Người C",
                                "email", "other-" + key + "@eproc.test",
                                "phone", "0901234569",
                                "password", "SecurePass123!"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TAX_CODE_EXISTS"));
    }

    @Test
    void registerSupplierUploadAndDownloadOwnCertificate() throws Exception {
        String key = uniqueKey();
        JsonNode sup = registerSupplier(key);
        String token = sup.at("/accessToken").asText();
        long orgId = sup.at("/user/orgId").asLong();

        MockMultipartFile pdf = new MockMultipartFile(
                "file", "iso-cert.pdf", "application/pdf",
                "%PDF-1.4 sample cert".getBytes(StandardCharsets.UTF_8)
        );

        MvcResult uploadRes = mockMvc.perform(multipart("/api/files/upload")
                        .file(pdf)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(orgId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entityType").value("ORG_CERT"))
                .andExpect(jsonPath("$.originalFilename").value("iso-cert.pdf"))
                .andReturn();

        long fileId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificates[0].id").value(fileId));

        mockMvc.perform(get("/api/files/" + fileId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes("%PDF-1.4 sample cert".getBytes(StandardCharsets.UTF_8)));

        Integer dlAudit = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'DOCUMENT_DOWNLOADED' AND target_id = ?",
                Integer.class, fileId);
        assertThat(dlAudit).isEqualTo(1);
    }

    @Test
    void fileStorageEnforcesPendingAndTenantIsolation() throws Exception {
        JsonNode supA = registerSupplier(uniqueKey());
        String tokenA = supA.at("/accessToken").asText();
        long orgIdA = supA.at("/user/orgId").asLong();

        JsonNode supB = registerSupplier(uniqueKey());
        String tokenB = supB.at("/accessToken").asText();

        MockMultipartFile pdf = new MockMultipartFile(
                "file", "cert-a.pdf", "application/pdf",
                "%PDF-1.4 supplier A".getBytes(StandardCharsets.UTF_8)
        );

        // Supplier A uploads valid own ORG_CERT
        MvcResult uploadA = mockMvc.perform(multipart("/api/files/upload")
                        .file(pdf)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(orgIdA))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andReturn();
        long fileIdA = objectMapper.readTree(uploadA.getResponse().getContentAsString()).get("id").asLong();

        // Pending Supplier uploading RFQ_DOC -> 403 ORG_NOT_VERIFIED
        mockMvc.perform(multipart("/api/files/upload")
                        .file(pdf)
                        .param("entityType", "RFQ_DOC")
                        .param("entityId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        // Pending Supplier B uploading ORG_CERT for orgIdA -> 403 ORG_NOT_VERIFIED
        mockMvc.perform(multipart("/api/files/upload")
                        .file(pdf)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(orgIdA))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        // Supplier B downloading Supplier A's ORG_CERT -> 403
        mockMvc.perform(get("/api/files/" + fileIdA + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Uploading .exe -> 400 INVALID_FILE_TYPE
        MockMultipartFile exe = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream",
                "MZ".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/files/upload")
                        .file(exe)
                        .param("entityType", "ORG_CERT")
                        .param("entityId", String.valueOf(orgIdA))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));
    }

    @Test
    void loginHandlesSuccessWrongPasswordAndLockedUser() throws Exception {
        JsonNode sup = registerSupplier(uniqueKey());
        String email = sup.at("/user/email").asText();
        long userId = sup.at("/user/userId").asLong();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "SecurePass123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "WrongPass999!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        jdbcTemplate.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", userId);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "SecurePass123!"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void forgotAndResetPasswordFlowIsSingleUse(CapturedOutput output) throws Exception {
        JsonNode sup = registerSupplier(uniqueKey());
        String email = sup.at("/user/email").asText();
        long userId = sup.at("/user/userId").asLong();

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        Pattern pattern = Pattern.compile("\\[PROTOTYPE PASSWORD RESET\\] email=" + Pattern.quote(email)
                + " link=\\S+/reset-password\\?token=([A-Za-z0-9_-]+)");
        Matcher matcher = pattern.matcher(output.getAll());
        assertThat(matcher.find()).as("Expected prototype reset link logged to console").isTrue();
        String rawToken = matcher.group(1);

        // Stored value must be SHA-256 hash, never raw token
        String storedHash = jdbcTemplate.queryForObject(
                "SELECT token_hash FROM password_reset_tokens WHERE user_id = ?", String.class, userId);
        assertThat(storedHash).isNotEqualTo(rawToken).hasSize(64);

        // Reset password
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawToken,
                                "newPassword", "NewSecure456!"
                        ))))
                .andExpect(status().isOk());

        // New password works, old fails
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "NewSecure456!"))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "SecurePass123!"))))
                .andExpect(status().isUnauthorized());

        // Reusing token fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawToken,
                                "newPassword", "ThirdPass789!"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
    }

    private JsonNode registerSupplier(String key) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Bao Bì Test " + key,
                                "taxCode", "039" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần Minh",
                                "email", "sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", "SecurePass123!",
                                "categories", "Bao bì carton",
                                "productsServices", "Thùng carton 3-5 lớp",
                                "capabilities", "50.000 thùng/tháng"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.orgStatus").value("PENDING"))
                .andExpect(jsonPath("$.user.role").value("SUPPLIER"))
                .andReturn();
        return trackCreated(res);
    }

    private JsonNode trackCreated(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        createdOrgIds.add(json.at("/user/orgId").asLong());
        createdUserIds.add(json.at("/user/userId").asLong());
        return json;
    }

    private String uniqueKey() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}
