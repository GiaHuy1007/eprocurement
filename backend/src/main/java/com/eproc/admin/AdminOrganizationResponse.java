package com.eproc.admin;

import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.storage.AttachmentSummary;

import java.time.Instant;
import java.util.List;

public record AdminOrganizationResponse(
        Long id,
        String name,
        String taxCode,
        OrganizationType type,
        OrganizationStatus status,
        String address,
        String contactPerson,
        String email,
        String phone,
        String categories,
        String productsServices,
        String capabilities,
        String rejectionReason,
        boolean isDemoData,
        long userCount,
        List<AttachmentSummary> certificates,
        Instant createdAt,
        Instant updatedAt
) {
}
