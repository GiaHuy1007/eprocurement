package com.eproc.approval;

import com.eproc.rfq.RfqStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ApprovalRequestSummaryResponse(
        Long id,
        Long rfqId,
        String rfqCode,
        String rfqTitle,
        RfqStatus rfqStatus,
        Long quotationId,
        Long supplierOrgId,
        String supplierName,
        BigDecimal totalPrice,
        int deliveryDays,
        String paymentTerms,
        Long requestedById,
        String requestedByName,
        Long approverId,
        String approverName,
        String justification,
        String aiSummarySnapshot,
        String decisionNote,
        ApprovalStatus status,
        Instant createdAt,
        Instant decidedAt
) {
}
