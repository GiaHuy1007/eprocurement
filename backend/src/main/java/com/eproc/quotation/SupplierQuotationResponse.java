package com.eproc.quotation;

import com.eproc.storage.AttachmentSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SupplierQuotationResponse(
        Long id,
        Long rfqId,
        String rfqCode,
        String rfqTitle,
        String buyerOrgName,
        BigDecimal unitPrice,
        int quantity,
        String unit,
        BigDecimal totalPrice,
        int deliveryDays,
        String paymentTerms,
        LocalDate validUntil,
        String notes,
        QuotationStatus status,
        Instant quotationDeadline,
        List<AttachmentSummary> attachments,
        Instant submittedAt,
        Instant updatedAt
) {
}
