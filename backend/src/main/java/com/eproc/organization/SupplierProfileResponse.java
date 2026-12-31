package com.eproc.organization;

import com.eproc.security.OrganizationStatus;
import com.eproc.storage.AttachmentSummary;

import java.time.Instant;
import java.util.List;

public record SupplierProfileResponse(
        Long id,
        String name,
        String taxCode,
        OrganizationStatus status,
        String address,
        String contactPerson,
        String email,
        String phone,
        String categories,
        String productsServices,
        String capabilities,
        List<AttachmentSummary> certificates,
        Double averageRating,
        int reviewCount,
        Instant createdAt,
        Instant updatedAt
) {
}
