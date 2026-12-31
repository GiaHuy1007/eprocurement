package com.eproc.dashboard;

import com.eproc.po.PoStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RecentPoItem(
        Long id,
        String poNumber,
        String counterpartyName,
        BigDecimal totalAmount,
        PoStatus status,
        boolean isDemoData,
        Instant createdAt
) {
}
