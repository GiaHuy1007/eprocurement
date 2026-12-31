package com.eproc.dashboard;

import java.math.BigDecimal;
import java.util.List;

public record SupplierDashboardResponse(
        boolean includeDemo,
        boolean containsDemoData,
        long invitedRfqCount,
        long openUnquotedRfqCount,
        long totalQuotations,
        long selectedQuotations,
        double winRatePercent,
        long totalPos,
        long demoPoCount,
        long completedPos,
        BigDecimal totalPoValue,
        List<StatusCountPoint> quotationsByStatus,
        List<RecentPoItem> recentPos
) {
}
