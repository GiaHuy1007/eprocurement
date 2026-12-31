package com.eproc.rfq;

import com.eproc.storage.AttachmentSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record BuyerRfqDetailResponse(
        Long id,
        String code,
        String title,
        String itemName,
        String specifications,
        int quantity,
        String unit,
        String deliveryLocation,
        LocalDate deliveryDeadline,
        Instant quotationDeadline,
        String terms,
        BigDecimal targetBudget,
        boolean showBudgetToSupplier,
        RfqVisibility visibility,
        RfqStatus status,
        boolean isDemoData,
        List<RfqInvitationResponse> invitations,
        List<AttachmentSummary> attachments,
        int quotedCount,
        Instant createdAt,
        Instant updatedAt
) {
}
