package com.eproc.quotation;

import com.eproc.storage.AttachmentSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record BuyerQuotationItemResponse(
        Long id,
        Long supplierOrgId,
        String supplierName,
        String supplierTaxCode,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal totalPrice,
        int deliveryDays,
        String paymentTerms,
        LocalDate validUntil,
        String notes,
        QuotationStatus status,
        Double averageRating,
        int reviewCount,
        Boolean withinBudget,
        List<AttachmentSummary> attachments,
        Instant submittedAt,
        Instant updatedAt
) {
}
