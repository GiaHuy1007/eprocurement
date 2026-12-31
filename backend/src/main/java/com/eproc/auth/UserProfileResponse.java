package com.eproc.auth;

import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import com.eproc.storage.AttachmentSummary;

import java.util.List;

public record UserProfileResponse(
        Long userId,
        String fullName,
        String email,
        Long orgId,
        String orgName,
        OrganizationType orgType,
        String taxCode,
        UserRole role,
        UserStatus userStatus,
        OrganizationStatus orgStatus,
        String rejectionReason,
        List<AttachmentSummary> certificates
) {
}
