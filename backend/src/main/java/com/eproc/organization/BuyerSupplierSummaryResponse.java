package com.eproc.organization;

public record BuyerSupplierSummaryResponse(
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
        int certificateCount
) {
}
