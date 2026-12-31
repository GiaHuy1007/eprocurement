package com.eproc.auth;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.OrganizationType;
import com.eproc.security.JwtService;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String GENERIC_RESET_MESSAGE =
            "Nếu email tồn tại trong hệ thống và đang hoạt động, hướng dẫn đặt lại mật khẩu đã được tạo.";

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final AttachmentRepository attachmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final String frontendUrl;
    private final long resetTokenMinutes;

    public AuthService(OrganizationRepository organizationRepository,
                       UserRepository userRepository,
                       PasswordResetTokenRepository resetTokenRepository,
                       AttachmentRepository attachmentRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuditLogService auditLogService,
                       @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
                       @Value("${app.auth.reset-token-minutes:30}") long resetTokenMinutes) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.attachmentRepository = attachmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.resetTokenMinutes = resetTokenMinutes;
    }

    @Transactional
    public AuthResponse registerBuyer(RegisterBuyerRequest req) {
        return registerOrganizationAndUser(
                req.companyName(), req.taxCode(), OrganizationType.BUYER, UserRole.BUYER_ADMIN,
                req.address(), req.contactPerson(), req.email(), req.phone(), req.password(),
                null, null, null
        );
    }

    @Transactional
    public AuthResponse registerSupplier(RegisterSupplierRequest req) {
        return registerOrganizationAndUser(
                req.companyName(), req.taxCode(), OrganizationType.SUPPLIER, UserRole.SUPPLIER,
                req.address(), req.contactPerson(), req.email(), req.phone(), req.password(),
                trimOrNull(req.categories()), trimOrNull(req.productsServices()), trimOrNull(req.capabilities())
        );
    }

    private AuthResponse registerOrganizationAndUser(
            String companyName, String taxCode, OrganizationType orgType, UserRole role,
            String address, String contactPerson, String rawEmail, String phone, String password,
            String categories, String productsServices, String capabilities) {
        String email = normalizeEmail(rawEmail);
        String cleanTaxCode = taxCode.trim();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw AppException.conflict("EMAIL_EXISTS", "Email công ty này đã được đăng ký.");
        }
        if (organizationRepository.existsByTaxCode(cleanTaxCode)) {
            throw AppException.conflict("TAX_CODE_EXISTS", "Mã số thuế này đã được đăng ký.");
        }

        Organization org = organizationRepository.save(new Organization(
                companyName.trim(), cleanTaxCode, orgType, OrganizationStatus.PENDING,
                address.trim(), contactPerson.trim(), email, phone.trim(),
                categories, productsServices, capabilities
        ));
        User user = userRepository.save(new User(
                org.getId(), contactPerson.trim(), email, phone.trim(),
                passwordEncoder.encode(password), role, UserStatus.ACTIVE
        ));

        auditLogService.logExplicit(
                user.getId(), org.getId(), role.name(),
                AuditAction.REGISTER_ORG, "ORGANIZATION", org.getId(),
                Map.of("orgType", orgType.name(), "taxCode", cleanTaxCode)
        );
        return issueAuthResponse(user, org);
    }

    public AuthResponse login(LoginRequest req) {
        String email = normalizeEmail(req.email());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            auditLogService.logExplicit(
                    user == null ? null : user.getId(),
                    user == null ? null : user.getOrganizationId(),
                    user == null ? null : user.getRole().name(),
                    AuditAction.LOGIN_FAILED, "USER", user == null ? null : user.getId(),
                    Map.of("email", email)
            );
            throw AppException.unauthorized("INVALID_CREDENTIALS", "Email hoặc mật khẩu không đúng.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            auditLogService.logExplicit(
                    user.getId(), user.getOrganizationId(), user.getRole().name(),
                    AuditAction.LOGIN_FAILED, "USER", user.getId(),
                    Map.of("reason", "ACCOUNT_LOCKED")
            );
            throw AppException.forbidden("ACCOUNT_LOCKED", "Tài khoản đã bị tạm khóa.");
        }
        Organization org = organizationRepository.findById(user.getOrganizationId())
                .orElseThrow(() -> AppException.unauthorized("INVALID_CREDENTIALS", "Không tìm thấy doanh nghiệp của tài khoản."));

        auditLogService.logExplicit(
                user.getId(), org.getId(), user.getRole().name(),
                AuditAction.LOGIN_SUCCESS, "USER", user.getId(),
                Map.of("orgStatus", org.getStatus().name())
        );
        return issueAuthResponse(user, org);
    }

    public UserProfileResponse getProfile(UserPrincipal principal) {
        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> AppException.unauthorized("UNAUTHORIZED", "Phiên đăng nhập không hợp lệ."));
        Organization org = organizationRepository.findById(user.getOrganizationId())
                .orElseThrow(() -> AppException.notFound("ORG_NOT_FOUND", "Không tìm thấy thông tin doanh nghiệp."));
        return toProfileResponse(user, org);
    }

    public void logout(UserPrincipal principal) {
        auditLogService.log(AuditAction.LOGOUT, "USER", principal.userId(), Map.of());
    }

    @Transactional
    public MessageResponse requestPasswordReset(ForgotPasswordRequest req) {
        String email = normalizeEmail(req.email());
        userRepository.findByEmailIgnoreCase(email)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    String rawToken = generateRawToken();
                    String tokenHash = sha256Hex(rawToken);
                    Instant expiresAt = Instant.now().plus(resetTokenMinutes, ChronoUnit.MINUTES);
                    resetTokenRepository.save(new PasswordResetToken(user.getId(), tokenHash, expiresAt));

                    // shortcut: prototype logs reset link to console instead of sending SMTP email; plug mail sender in production
                    log.info("[PROTOTYPE PASSWORD RESET] email={} link={}/reset-password?token={}",
                            user.getEmail(), frontendUrl, rawToken);
                    auditLogService.logExplicit(
                            user.getId(), user.getOrganizationId(), user.getRole().name(),
                            AuditAction.PASSWORD_RESET_REQUESTED, "USER", user.getId(),
                            Map.of("expiresInMinutes", resetTokenMinutes)
                    );
                });
        return new MessageResponse(GENERIC_RESET_MESSAGE);
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest req) {
        String tokenHash = sha256Hex(req.token().trim());
        Instant now = Instant.now();
        PasswordResetToken resetToken = resetTokenRepository.findByTokenHash(tokenHash)
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(now))
                .orElseThrow(() -> AppException.badRequest("INVALID_RESET_TOKEN",
                        "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn."));

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> AppException.badRequest("INVALID_RESET_TOKEN",
                        "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn."));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw AppException.forbidden("ACCOUNT_LOCKED", "Tài khoản đã bị tạm khóa.");
        }

        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);

        List<PasswordResetToken> activeTokens = resetTokenRepository.findAllByUserIdAndUsedAtIsNull(user.getId());
        for (PasswordResetToken token : activeTokens) {
            token.markUsed(now);
        }
        resetTokenRepository.saveAll(activeTokens);

        auditLogService.logExplicit(
                user.getId(), user.getOrganizationId(), user.getRole().name(),
                AuditAction.PASSWORD_RESET_COMPLETED, "USER", user.getId(),
                Map.of("invalidatedTokenCount", activeTokens.size())
        );
        return new MessageResponse("Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");
    }

    private AuthResponse issueAuthResponse(User user, Organization org) {
        UserPrincipal principal = new UserPrincipal(
                user.getId(), user.getEmail(), org.getId(), user.getRole(), user.getStatus(), org.getStatus()
        );
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, toProfileResponse(user, org));
    }

    private UserProfileResponse toProfileResponse(User user, Organization org) {
        List<AttachmentSummary> certificates = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, org.getId())
                .stream()
                .map(a -> a.toSummary())
                .toList();
        return new UserProfileResponse(
                user.getId(), user.getFullName(), user.getEmail(),
                org.getId(), org.getName(), org.getType(), org.getTaxCode(),
                user.getRole(), user.getStatus(), org.getStatus(),
                org.getRejectionReason(), certificates
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
