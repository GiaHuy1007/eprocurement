package com.eproc.rfq;

import java.time.Instant;
import java.time.LocalDate;

public record BuyerRfqSummaryResponse(
        Long id,
        String code,
        String title,
        String itemName,
        int quantity,
        String unit,
        String deliveryLocation,
        LocalDate deliveryDeadline,
        Instant quotationDeadline,
        RfqVisibility visibility,
        RfqStatus status,
        boolean isDemoData,
        int invitedCount,
        int quotedCount,
        Instant createdAt
) {
}
