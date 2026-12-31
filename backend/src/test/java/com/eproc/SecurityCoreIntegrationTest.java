package com.eproc;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLog;
import com.eproc.audit.AuditLogRepository;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.security.JwtService;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityCoreIntegrationTest.TestEndpointsController.class)
class SecurityCoreIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private final List<Long> createdOrgIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdAuditIds = new ArrayList<>();

    private UserPrincipal approvedAdmin;
    private UserPrincipal approvedBuyer;
    private UserPrincipal pendingBuyer;
    private UserPrincipal rejectedSupplier;
    private UserPrincipal suspendedBuyer;
    private UserPrincipal lockedBuyer;
    private UserPrincipal approvedSupplier;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        approvedAdmin = insertOrgAndUser("PLATFORM", OrganizationStatus.APPROVED, UserRole.ADMIN, UserStatus.ACTIVE, "admin-" + suffix);
        approvedBuyer = insertOrgAndUser("BUYER", OrganizationStatus.APPROVED, UserRole.BUYER_STAFF, UserStatus.ACTIVE, "buyer-ok-" + suffix);
        pendingBuyer = insertOrgAndUser("BUYER", OrganizationStatus.PENDING, UserRole.BUYER_STAFF, UserStatus.ACTIVE, "buyer-pend-" + suffix);
        rejectedSupplier = insertOrgAndUser("SUPPLIER", OrganizationStatus.REJECTED, UserRole.SUPPLIER, UserStatus.ACTIVE, "sup-rej-" + suffix);
        suspendedBuyer = insertOrgAndUser("BUYER", OrganizationStatus.SUSPENDED, UserRole.BUYER_STAFF, UserStatus.ACTIVE, "buyer-sus-" + suffix);
        lockedBuyer = insertOrgAndUser("BUYER", OrganizationStatus.APPROVED, UserRole.BUYER_STAFF, UserStatus.LOCKED, "buyer-lock-" + suffix);
        approvedSupplier = insertOrgAndUser("SUPPLIER", OrganizationStatus.APPROVED, UserRole.SUPPLIER, UserStatus.ACTIVE, "sup-ok-" + suffix);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        for (Long auditId : createdAuditIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE id = ?", auditId);
        }
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE actor_user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        for (Long orgId : createdOrgIds) {
            jdbcTemplate.update("DELETE FROM organizations WHERE id = ?", orgId);
        }
        createdAuditIds.clear();
        createdUserIds.clear();
        createdOrgIds.clear();
    }

    @Test
    void unauthenticatedAndInvalidTokenReturn401() throws Exception {
        mockMvc.perform(get("/api/buyer/test-ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/buyer/test-ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void pendingRejectedAndSuspendedOrgsAreBlockedFromBusinessApis() throws Exception {
        String pendingToken = jwtService.generateToken(pendingBuyer);
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orgStatus").value("PENDING"))
                .andExpect(jsonPath("$.email").value(pendingBuyer.email()));

        mockMvc.perform(get("/api/buyer/test-ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        mockMvc.perform(get("/api/supplier/test-ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(rejectedSupplier)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));

        mockMvc.perform(get("/api/buyer/test-ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(suspendedBuyer)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ORG_NOT_VERIFIED"));
    }

    @Test
    void lockedUserIsBlockedEverywhereEvenInApprovedOrg() throws Exception {
        String lockedToken = jwtService.generateToken(lockedBuyer);
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + lockedToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        mockMvc.perform(get("/api/buyer/test-ping")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + lockedToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void roleBasedAccessControlIsolatesAdminBuyerAndSupplier() throws Exception {
        String buyerToken = jwtService.generateToken(approvedBuyer);
        String supplierToken = jwtService.generateToken(approvedSupplier);
        String adminToken = jwtService.generateToken(approvedAdmin);

        mockMvc.perform(get("/api/buyer/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/supplier/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/supplier/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + supplierToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/buyer/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + supplierToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/test-ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void globalExceptionHandlerFormatsValidationAppAndUnexpectedErrors() throws Exception {
        String buyerToken = jwtService.generateToken(approvedBuyer);

        mockMvc.perform(post("/api/auth/register/test-validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        mockMvc.perform(get("/api/buyer/test-not-found")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));

        mockMvc.perform(get("/api/buyer/test-boom")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("sensitive db password leak"))));
    }

    @Test
    void auditLogServicePersistsActorAndStripsSensitiveMetadata() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(approvedBuyer, null, approvedBuyer.getAuthorities()));

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("note", "ok");
        metadata.put("password", "super-secret");
        metadata.put("rawToken", "jwt-abc");
        metadata.put("nested", Map.of("clientSecret", "hidden", "rfqCode", "RFQ-001"));

        AuditLog saved = auditLogService.log(AuditAction.RFQ_CREATED, "RFQ", 123L, metadata);
        createdAuditIds.add(saved.getId());

        AuditLog reloaded = auditLogRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getActorUserId()).isEqualTo(approvedBuyer.userId());
        assertThat(reloaded.getActorOrgId()).isEqualTo(approvedBuyer.orgId());
        assertThat(reloaded.getActorRole()).isEqualTo(UserRole.BUYER_STAFF.name());
        assertThat(reloaded.getAction()).isEqualTo(AuditAction.RFQ_CREATED.name());
        assertThat(reloaded.getTargetType()).isEqualTo("RFQ");
        assertThat(reloaded.getTargetId()).isEqualTo(123L);
        assertThat(reloaded.getMetadataJson())
                .contains("\"note\":\"ok\"")
                .contains("\"rfqCode\":\"RFQ-001\"")
                .doesNotContain("password")
                .doesNotContain("super-secret")
                .doesNotContain("rawToken")
                .doesNotContain("clientSecret");
    }

    private UserPrincipal insertOrgAndUser(String orgType, OrganizationStatus orgStatus,
                                           UserRole role, UserStatus userStatus, String key) {
        String email = key + "@eproc.test";
        Long orgId = jdbcTemplate.queryForObject("""
                INSERT INTO organizations (name, tax_code, type, status, email, is_demo_data)
                VALUES (?, ?, ?, ?, ?, true)
                RETURNING id
                """, Long.class, "Org " + key, "MST-" + key, orgType, orgStatus.name(), email);
        createdOrgIds.add(orgId);

        Long userId = jdbcTemplate.queryForObject("""
                INSERT INTO users (organization_id, full_name, email, password_hash, role, status)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, orgId, "User " + key, email, "$2a$10$dummyhashvaluefortestingonly1234567890", role.name(), userStatus.name());
        createdUserIds.add(userId);

        return new UserPrincipal(userId, email, orgId, role, userStatus, orgStatus);
    }

    @RestController
    static class TestEndpointsController {

        @GetMapping("/api/buyer/test-ping")
        String buyerPing() {
            return "buyer-ok";
        }

        @GetMapping("/api/supplier/test-ping")
        String supplierPing() {
            return "supplier-ok";
        }

        @GetMapping("/api/admin/test-ping")
        String adminPing() {
            return "admin-ok";
        }

        @PostMapping("/api/auth/register/test-validate")
        String testValidate(@Valid @RequestBody TestPayload payload) {
            return payload.name();
        }

        @GetMapping("/api/buyer/test-not-found")
        String testNotFound() {
            throw AppException.notFound("ITEM_NOT_FOUND", "Không tìm thấy");
        }

        @GetMapping("/api/buyer/test-boom")
        String testBoom() {
            throw new RuntimeException("sensitive db password leak");
        }

        record TestPayload(@NotBlank(message = "Không được để trống") String name) {
        }
    }
}
