package com.eproc.admin;

import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;

import java.time.Instant;

public record AdminUserResponse(
        Long id,
        Long orgId,
        String orgName,
        OrganizationType orgType,
        OrganizationStatus orgStatus,
        String fullName,
        String email,
        String phone,
        UserRole role,
        UserStatus status,
        Instant createdAt
) {
}
