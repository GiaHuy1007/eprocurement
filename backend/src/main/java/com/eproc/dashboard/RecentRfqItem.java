package com.eproc.dashboard;

import com.eproc.rfq.RfqStatus;

import java.time.Instant;

public record RecentRfqItem(
        Long id,
        String code,
        String title,
        RfqStatus status,
        boolean isDemoData,
        Instant createdAt
) {
}
