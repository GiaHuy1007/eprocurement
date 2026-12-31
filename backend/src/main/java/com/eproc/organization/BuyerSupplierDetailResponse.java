package com.eproc.organization;

import com.eproc.storage.AttachmentSummary;

import java.time.Instant;
import java.util.List;

public record BuyerSupplierDetailResponse(
        Long id,
        String name,
        String taxCode,
        String address,
        String contactPerson,
        String email,
        String phone,
        String categories,
        String productsServices,
        String capabilities,
        boolean isDemoData,
        Double averageRating,
        int reviewCount,
        long myPoCount,
        List<AttachmentSummary> certificates,
        List<SupplierReviewResponse> reviews,
        Instant createdAt
) {
}
