package com.eproc.admin;

import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/summary")
    public AdminSummaryResponse summary() {
        return adminService.getSummary();
    }

    @GetMapping("/organizations")
    public List<AdminOrganizationResponse> listOrganizations(
            @RequestParam(required = false) OrganizationStatus status,
            @RequestParam(required = false) OrganizationType type,
            @RequestParam(required = false) String q) {
        return adminService.listOrganizations(status, type, q);
    }

    @GetMapping("/organizations/{orgId}")
    public AdminOrganizationResponse getOrganization(@PathVariable Long orgId) {
        return adminService.getOrganization(orgId);
    }

    @PatchMapping("/organizations/{orgId}/approve")
    public AdminOrganizationResponse approveOrganization(@PathVariable Long orgId) {
        return adminService.approveOrganization(orgId);
    }

    @PatchMapping("/organizations/{orgId}/reject")
    public AdminOrganizationResponse rejectOrganization(
            @PathVariable Long orgId,
            @Valid @RequestBody RejectOrganizationRequest request) {
        return adminService.rejectOrganization(orgId, request.reason());
    }

    @PatchMapping("/organizations/{orgId}/suspend")
    public AdminOrganizationResponse suspendOrganization(
            @PathVariable Long orgId,
            @Valid @RequestBody(required = false) SuspendOrganizationRequest request) {
        String reason = request == null ? null : request.reason();
        return adminService.suspendOrganization(orgId, reason);
    }

    @GetMapping("/users")
    public List<AdminUserResponse> listUsers(
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) String q) {
        return adminService.listUsers(status, role, q);
    }

    @PatchMapping("/users/{userId}/lock")
    public AdminUserResponse lockUser(
            @AuthenticationPrincipal UserPrincipal actor,
            @PathVariable Long userId) {
        return adminService.lockUser(actor, userId);
    }

    @PatchMapping("/users/{userId}/unlock")
    public AdminUserResponse unlockUser(@PathVariable Long userId) {
        return adminService.unlockUser(userId);
    }

    @GetMapping("/audit-logs")
    public PageResponse<AdminAuditLogResponse> listAuditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.listAuditLogs(action, page, size);
    }
}
