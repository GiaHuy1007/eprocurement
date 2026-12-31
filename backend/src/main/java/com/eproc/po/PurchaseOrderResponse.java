package com.eproc.po;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PurchaseOrderResponse(
        Long id,
        String poNumber,
        Long rfqId,
        String rfqCode,
        String rfqTitle,
        String itemName,
        int quantity,
        String unit,
        Long quotationId,
        Long buyerOrgId,
        String buyerOrgName,
        Long supplierOrgId,
        String supplierOrgName,
        String supplierTaxCode,
        Long issuedById,
        String issuedByName,
        BigDecimal totalAmount,
        String deliveryLocation,
        LocalDate expectedDeliveryDate,
        String paymentTerms,
        PoStatus status,
        boolean isDemoData,
        boolean canReview,
        PoReviewResponse review,
        Instant createdAt,
        Instant updatedAt
) {
}
