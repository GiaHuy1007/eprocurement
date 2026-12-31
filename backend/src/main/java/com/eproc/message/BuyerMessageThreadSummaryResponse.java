package com.eproc.message;

import java.time.Instant;

public record BuyerMessageThreadSummaryResponse(
        Long supplierOrgId,
        String supplierName,
        String supplierTaxCode,
        long messageCount,
        String lastMessagePreview,
        Instant lastMessageAt
) {
}
