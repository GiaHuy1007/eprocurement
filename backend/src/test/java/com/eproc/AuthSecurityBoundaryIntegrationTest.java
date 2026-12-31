package com.eproc;

import com.eproc.security.JwtService;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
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
@Import(AuthSecurityBoundaryIntegrationTest.ProbeController.class)
class AuthSecurityBoundaryIntegrationTest {

    private static final List<String> FORBIDDEN_PASSWORD_FRAGMENTS = List.of(
            "passwordHash",
            "password_hash",
            "$2a$",
            "$2b$",
            "$2y$",
            "UltraSecretPass987!",
            "WrongSecretPass999!"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private final List<Long> createdOrgIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE target_type = 'ORGANIZATION' AND target_id = ?", orgId);
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_org_id = ?", orgId);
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
    void unverifiedAndSuspendedAccountsReceive403AcrossBuyerAndSupplierApis() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();

        JsonNode pendingBuyer = registerBuyer(uniqueKey(), "UltraSecretPass987!");
        String pendingBuyerToken = pendingBuyer.at("/accessToken").asText();

        JsonNode pendingSupplier = registerSupplier(uniqueKey(), "UltraSecretPass987!");
        String pendingSupplierToken = pendingSupplier.at("/accessToken").asText();

        JsonNode suspendedBuyer = registerBuyer(uniqueKey(), "UltraSecretPass987!");
        String suspendedBuyerToken = suspendedBuyer.at("/accessToken").asText();
        suspendOrg(adminToken, suspendedBuyer.at("/user/orgId").asLong());

        JsonNode suspendedSupplier = registerSupplier(uniqueKey(), "UltraSecretPass987!");
        String suspendedSupplierToken = suspendedSupplier.at("/accessToken").asText();
        suspendOrg(adminToken, suspendedSupplier.at("/user/orgId").asLong());

        JsonNode rejectedBuyer = registerBuyer(uniqueKey(), "UltraSecretPass987!");
        String rejectedBuyerToken = rejectedBuyer.at("/accessToken").asText();
        rejectOrg(adminToken, rejectedBuyer.at("/user/orgId").asLong(), "Thiếu thông tin pháp lý");

        JsonNode rejectedSupplier = registerSupplier(uniqueKey(), "UltraSecretPass987!");
        String rejectedSupplierToken = rejectedSupplier.at("/accessToken").asText();
        rejectOrg(adminToken, rejectedSupplier.at("/user/orgId").asLong(), "Thiếu chứng nhận");

        for (String buyerToken : List.of(pendingBuyerToken, suspendedBuyerToken, rejectedBuyerToken)) {
            mockMvc.perform(get("/api/buyer/security-probe")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));
        }

        for (String supplierToken : List.of(pendingSupplierToken, suspendedSupplierToken, rejectedSupplierToken)) {
            mockMvc.perform(get("/api/supplier/security-probe")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + supplierToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));
        }

        mockMvc.perform(get("/api/supplier/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingBuyerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingBuyerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/buyer/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingSupplierToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingSupplierToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void approvedJwtIsImmediatelyRevokedWhenOrgSuspendedOrUserLocked() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();

        JsonNode buyer = registerBuyer(uniqueKey(), "UltraSecretPass987!");
        long buyerOrgId = buyer.at("/user/orgId").asLong();
        approveOrg(adminToken, buyerOrgId);
        String approvedBuyerToken = login(buyer.at("/user/email").asText(), "UltraSecretPass987!").at("/accessToken").asText();

        JsonNode supplier = registerSupplier(uniqueKey(), "UltraSecretPass987!");
        long supplierOrgId = supplier.at("/user/orgId").asLong();
        long supplierUserId = supplier.at("/user/userId").asLong();
        approveOrg(adminToken, supplierOrgId);
        String approvedSupplierToken = login(supplier.at("/user/email").asText(), "UltraSecretPass987!").at("/accessToken").asText();

        mockMvc.perform(get("/api/buyer/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedBuyerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/supplier/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedSupplierToken))
                .andExpect(status().isOk());

        suspendOrg(adminToken, buyerOrgId);
        mockMvc.perform(get("/api/buyer/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedBuyerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        mockMvc.perform(patch("/api/admin/users/" + supplierUserId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/supplier/security-probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedSupplierToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedSupplierToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void forgedExpiredAndDeletedUserJwtsReturn401() throws Exception {
        SecretKey wrongKey = Keys.hmacShaKeyFor("different-secret-key-at-least-32-bytes-long-9999".getBytes(StandardCharsets.UTF_8));
        String forgedToken = Jwts.builder()
                .subject("1")
                .claim("role", "ADMIN")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(wrongKey)
                .compact();

        SecretKey realKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .subject("1")
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(realKey)
                .compact();

        String deletedUserToken = jwtService.generateToken(new UserPrincipal(
                999_999_999L, "ghost@eproc.test", 999_999_999L,
                UserRole.BUYER_ADMIN, UserStatus.ACTIVE, OrganizationStatus.APPROVED
        ));

        for (String badToken : List.of(forgedToken, expiredToken, deletedUserToken)) {
            mockMvc.perform(get("/api/buyer/security-probe")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + badToken))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }

        for (String protectedPath : List.of(
                "/api/buyer/security-probe",
                "/api/supplier/security-probe",
                "/api/admin/security-probe",
                "/api/auth/me",
                "/api/files/1/download"
        )) {
            mockMvc.perform(get(protectedPath))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    @Test
    void nonAdminRolesCannotMutateOrReadAdminRoutes() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();

        JsonNode buyer = registerBuyer(uniqueKey(), "UltraSecretPass987!");
        long buyerOrgId = buyer.at("/user/orgId").asLong();
        long buyerUserId = buyer.at("/user/userId").asLong();
        approveOrg(adminToken, buyerOrgId);

        JsonNode supplier = registerSupplier(uniqueKey(), "UltraSecretPass987!");
        long supplierOrgId = supplier.at("/user/orgId").asLong();
        approveOrg(adminToken, supplierOrgId);

        for (String token : List.of(buyer.at("/accessToken").asText(), supplier.at("/accessToken").asText())) {
            for (String path : List.of(
                    "/api/admin/summary",
                    "/api/admin/organizations",
                    "/api/admin/users",
                    "/api/admin/audit-logs"
            )) {
                mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                        .andExpect(status().isForbidden());
            }

            mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/approve")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/reject")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"No permission\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/organizations/" + buyerOrgId + "/suspend")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"No permission\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/users/" + buyerUserId + "/lock")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/admin/users/" + buyerUserId + "/unlock")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void noAuthOrAdminResponseEverExposesPasswordOrHash() throws Exception {
        String adminToken = login("admin@procurevn.demo", "Admin@123456").at("/accessToken").asText();

        String buyerKey = uniqueKey();
        MvcResult regBuyerRes = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt Security " + buyerKey,
                                "taxCode", "031" + buyerKey,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "sec-buyer-" + buyerKey + "@eproc.test",
                                "phone", "0901234567",
                                "password", "UltraSecretPass987!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        assertNoPasswordLeak("POST /api/auth/register/buyer", regBuyerRes);
        JsonNode buyer = track(regBuyerRes);
        long buyerOrgId = buyer.at("/user/orgId").asLong();
        String buyerEmail = buyer.at("/user/email").asText();

        String supKey = uniqueKey();
        MvcResult regSupRes = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Bao Bì Security " + supKey,
                                "taxCode", "039" + supKey,
                                "address", "TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "sec-sup-" + supKey + "@eproc.test",
                                "phone", "0912345678",
                                "password", "UltraSecretPass987!",
                                "categories", "Bao bì carton"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        assertNoPasswordLeak("POST /api/auth/register/supplier", regSupRes);
        JsonNode supplier = track(regSupRes);

        MvcResult loginOkRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", buyerEmail,
                                "password", "UltraSecretPass987!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("POST /api/auth/login (ok)", loginOkRes);

        MvcResult loginFailRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", buyerEmail,
                                "password", "WrongSecretPass999!"
                        ))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertNoPasswordLeak("POST /api/auth/login (fail)", loginFailRes);

        MvcResult meRes = mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supplier.at("/accessToken").asText()))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("GET /api/auth/me", meRes);

        MvcResult usersRes = mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("GET /api/admin/users", usersRes);

        MvcResult orgsRes = mockMvc.perform(get("/api/admin/organizations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("GET /api/admin/organizations", orgsRes);

        MvcResult orgDetailRes = mockMvc.perform(get("/api/admin/organizations/" + buyerOrgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("GET /api/admin/organizations/{id}", orgDetailRes);

        MvcResult auditRes = mockMvc.perform(get("/api/admin/audit-logs")
                        .param("page", "0")
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPasswordLeak("GET /api/admin/audit-logs", auditRes);
    }

    @Test
    void validationFailureNeverEchoesRejectedPasswordValue() throws Exception {
        String key = uniqueKey();
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Test " + key,
                                "taxCode", "033" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Người A",
                                "email", "val-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", "Tiny1!"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andReturn();

        assertThat(res.getResponse().getContentAsString()).doesNotContain("Tiny1!");
    }

    private void assertNoPasswordLeak(String endpoint, MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        for (String fragment : FORBIDDEN_PASSWORD_FRAGMENTS) {
            assertThat(body)
                    .as("Endpoint %s must never contain %s", endpoint, fragment)
                    .doesNotContain(fragment);
        }
    }

    private void approveOrg(String adminToken, long orgId) throws Exception {
        mockMvc.perform(patch("/api/admin/organizations/" + orgId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private void rejectOrg(String adminToken, long orgId, String reason) throws Exception {
        mockMvc.perform(patch("/api/admin/organizations/" + orgId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", reason))))
                .andExpect(status().isOk());
    }

    private void suspendOrg(String adminToken, long orgId) throws Exception {
        mockMvc.perform(patch("/api/admin/organizations/" + orgId + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Tạm ngưng kiểm tra"))))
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

    private JsonNode registerBuyer(String key, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/buyer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "An Việt Probe " + key,
                                "taxCode", "031" + key,
                                "address", "TP.HCM",
                                "contactPerson", "Nguyễn A",
                                "email", "probe-buyer-" + key + "@eproc.test",
                                "phone", "0901234567",
                                "password", password
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return track(res);
    }

    private JsonNode registerSupplier(String key, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Bao Bì Probe " + key,
                                "taxCode", "039" + key,
                                "address", "KCN Tân Bình, TP.HCM",
                                "contactPerson", "Trần B",
                                "email", "probe-sup-" + key + "@eproc.test",
                                "phone", "0912345678",
                                "password", password,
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

    @RestController
    static class ProbeController {

        @GetMapping("/api/buyer/security-probe")
        String buyerProbe() {
            return "buyer-probe-ok";
        }

        @GetMapping("/api/supplier/security-probe")
        String supplierProbe() {
            return "supplier-probe-ok";
        }

        @GetMapping("/api/admin/security-probe")
        String adminProbe() {
            return "admin-probe-ok";
        }
    }
}
