package com.eproc.admin;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLog;
import com.eproc.audit.AuditLogRepository;
import com.eproc.audit.AuditLogService;
import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import com.eproc.storage.Attachment;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final AttachmentRepository attachmentRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;

    public AdminService(OrganizationRepository organizationRepository,
                        UserRepository userRepository,
                        AttachmentRepository attachmentRepository,
                        AuditLogRepository auditLogRepository,
                        AuditLogService auditLogService) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
    }

    public AdminSummaryResponse getSummary() {
        return new AdminSummaryResponse(
                organizationRepository.countByTypeNotAndStatus(OrganizationType.PLATFORM, OrganizationStatus.PENDING),
                organizationRepository.countByTypeNotAndStatus(OrganizationType.PLATFORM, OrganizationStatus.APPROVED),
                organizationRepository.countByTypeNotAndStatus(OrganizationType.PLATFORM, OrganizationStatus.REJECTED),
                organizationRepository.countByTypeNotAndStatus(OrganizationType.PLATFORM, OrganizationStatus.SUSPENDED),
                userRepository.countByStatus(UserStatus.ACTIVE),
                userRepository.countByStatus(UserStatus.LOCKED)
        );
    }

    public List<AdminOrganizationResponse> listOrganizations(OrganizationStatus status,
                                                             OrganizationType type,
                                                             String q) {
        String query = normalizeQuery(q);
        List<Organization> orgs = organizationRepository.findByTypeNotOrderByCreatedAtDesc(OrganizationType.PLATFORM)
                .stream()
                .filter(org -> status == null || org.getStatus() == status)
                .filter(org -> type == null || org.getType() == type)
                .filter(org -> query == null
                        || containsIgnoreCase(org.getName(), query)
                        || containsIgnoreCase(org.getTaxCode(), query)
                        || containsIgnoreCase(org.getEmail(), query))
                .sorted(Comparator
                        .comparingInt((Organization org) -> org.getStatus() == OrganizationStatus.PENDING ? 0 : 1)
                        .thenComparing(Organization::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        if (orgs.isEmpty()) {
            return List.of();
        }

        List<Long> orgIds = orgs.stream().map(Organization::getId).toList();
        Map<Long, List<AttachmentSummary>> certsByOrg = attachmentRepository
                .findByEntityTypeAndEntityIdInOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, orgIds)
                .stream()
                .collect(Collectors.groupingBy(Attachment::getEntityId,
                        Collectors.mapping(Attachment::toSummary, Collectors.toList())));
        Map<Long, Long> userCounts = loadUserCountsByOrg();

        return orgs.stream()
                .map(org -> toOrgResponse(org, userCounts.getOrDefault(org.getId(), 0L),
                        certsByOrg.getOrDefault(org.getId(), List.of())))
                .toList();
    }

    public AdminOrganizationResponse getOrganization(Long orgId) {
        Organization org = findManageableOrganization(orgId);
        List<AttachmentSummary> certs = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, orgId)
                .stream()
                .map(Attachment::toSummary)
                .toList();
        long userCount = loadUserCountsByOrg().getOrDefault(orgId, 0L);
        return toOrgResponse(org, userCount, certs);
    }

    @Transactional
    public AdminOrganizationResponse approveOrganization(Long orgId) {
        Organization org = findManageableOrganization(orgId);
        OrganizationStatus previous = org.getStatus();
        org.approve();
        organizationRepository.save(org);
        auditLogService.log(AuditAction.ORG_APPROVED, "ORGANIZATION", org.getId(), Map.of(
                "previousStatus", previous.name(),
                "newStatus", org.getStatus().name(),
                "taxCode", org.getTaxCode()
        ));
        return getOrganization(org.getId());
    }

    @Transactional
    public AdminOrganizationResponse rejectOrganization(Long orgId, String reason) {
        Organization org = findManageableOrganization(orgId);
        OrganizationStatus previous = org.getStatus();
        String cleanReason = reason.trim();
        org.reject(cleanReason);
        organizationRepository.save(org);
        auditLogService.log(AuditAction.ORG_REJECTED, "ORGANIZATION", org.getId(), Map.of(
                "previousStatus", previous.name(),
                "newStatus", org.getStatus().name(),
                "reason", cleanReason
        ));
        return getOrganization(org.getId());
    }

    @Transactional
    public AdminOrganizationResponse suspendOrganization(Long orgId, String reason) {
        Organization org = findManageableOrganization(orgId);
        OrganizationStatus previous = org.getStatus();
        String cleanReason = reason == null ? null : reason.trim();
        org.suspend(cleanReason);
        organizationRepository.save(org);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("previousStatus", previous.name());
        metadata.put("newStatus", org.getStatus().name());
        if (cleanReason != null && !cleanReason.isEmpty()) {
            metadata.put("reason", cleanReason);
        }
        auditLogService.log(AuditAction.ORG_SUSPENDED, "ORGANIZATION", org.getId(), metadata);
        return getOrganization(org.getId());
    }

    public List<AdminUserResponse> listUsers(UserStatus status, UserRole role, String q) {
        String query = normalizeQuery(q);
        List<User> users = userRepository.findAllByOrderByCreatedAtDesc();
        Set<Long> orgIds = users.stream().map(User::getOrganizationId).collect(Collectors.toSet());
        Map<Long, Organization> orgsById = orgIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(orgIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));

        return users.stream()
                .filter(user -> status == null || user.getStatus() == status)
                .filter(user -> role == null || user.getRole() == role)
                .map(user -> toUserResponse(user, orgsById.get(user.getOrganizationId())))
                .filter(res -> query == null
                        || containsIgnoreCase(res.fullName(), query)
                        || containsIgnoreCase(res.email(), query)
                        || containsIgnoreCase(res.orgName(), query))
                .toList();
    }

    @Transactional
    public AdminUserResponse lockUser(UserPrincipal actor, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Không tìm thấy tài khoản."));
        if (user.getId().equals(actor.userId())) {
            throw AppException.badRequest("CANNOT_LOCK_SELF", "Bạn không thể tự tạm khóa tài khoản của chính mình.");
        }
        if (user.getRole() == UserRole.ADMIN && user.getStatus() == UserStatus.ACTIVE
                && userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw AppException.badRequest("CANNOT_LOCK_LAST_ADMIN", "Không thể tạm khóa quản trị viên hoạt động cuối cùng.");
        }
        user.lock();
        userRepository.save(user);
        auditLogService.log(AuditAction.USER_LOCKED, "USER", user.getId(), Map.of(
                "email", user.getEmail(),
                "role", user.getRole().name()
        ));
        Organization org = organizationRepository.findById(user.getOrganizationId()).orElse(null);
        return toUserResponse(user, org);
    }

    @Transactional
    public AdminUserResponse unlockUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Không tìm thấy tài khoản."));
        user.unlock();
        userRepository.save(user);
        auditLogService.log(AuditAction.USER_UNLOCKED, "USER", user.getId(), Map.of(
                "email", user.getEmail(),
                "role", user.getRole().name()
        ));
        Organization org = organizationRepository.findById(user.getOrganizationId()).orElse(null);
        return toUserResponse(user, org);
    }

    public PageResponse<AdminAuditLogResponse> listAuditLogs(String action, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        String cleanAction = normalizeAction(action);

        Page<AuditLog> result = cleanAction == null
                ? auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : auditLogRepository.findByActionOrderByCreatedAtDesc(cleanAction, pageable);

        Set<Long> userIds = result.getContent().stream()
                .map(AuditLog::getActorUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> orgIds = result.getContent().stream()
                .map(AuditLog::getActorOrgId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> emailByUserId = userIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getEmail));
        Map<Long, String> nameByOrgId = orgIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(orgIds).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));

        List<AdminAuditLogResponse> items = result.getContent().stream()
                .map(log -> new AdminAuditLogResponse(
                        log.getId(),
                        log.getActorUserId(),
                        log.getActorUserId() == null ? null : emailByUserId.get(log.getActorUserId()),
                        log.getActorOrgId(),
                        log.getActorOrgId() == null ? null : nameByOrgId.get(log.getActorOrgId()),
                        log.getActorRole(),
                        log.getAction(),
                        log.getTargetType(),
                        log.getTargetId(),
                        log.getMetadataJson(),
                        log.getIpAddress(),
                        log.getCreatedAt()
                ))
                .toList();

        return new PageResponse<>(items, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private Organization findManageableOrganization(Long orgId) {
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> AppException.notFound("ORG_NOT_FOUND", "Không tìm thấy doanh nghiệp."));
        if (org.getType() == OrganizationType.PLATFORM) {
            throw AppException.badRequest("CANNOT_MODIFY_PLATFORM", "Không thể thay đổi trạng thái tổ chức nền tảng.");
        }
        return org;
    }

    private Map<Long, Long> loadUserCountsByOrg() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : userRepository.countUsersGroupedByOrganization()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private AdminOrganizationResponse toOrgResponse(Organization org, long userCount,
                                                    List<AttachmentSummary> certificates) {
        return new AdminOrganizationResponse(
                org.getId(), org.getName(), org.getTaxCode(), org.getType(), org.getStatus(),
                org.getAddress(), org.getContactPerson(), org.getEmail(), org.getPhone(),
                org.getCategories(), org.getProductsServices(), org.getCapabilities(),
                org.getRejectionReason(), org.isDemoData(), userCount, certificates,
                org.getCreatedAt(), org.getUpdatedAt()
        );
    }

    private AdminUserResponse toUserResponse(User user, Organization org) {
        return new AdminUserResponse(
                user.getId(),
                user.getOrganizationId(),
                org == null ? "" : org.getName(),
                org == null ? null : org.getType(),
                org == null ? null : org.getStatus(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }

    private String normalizeQuery(String q) {
        if (q == null) {
            return null;
        }
        String trimmed = q.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeAction(String action) {
        if (action == null) {
            return null;
        }
        String trimmed = action.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean containsIgnoreCase(String value, String queryLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(queryLower);
    }
}
