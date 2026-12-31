package com.eproc.dashboard;

import java.math.BigDecimal;
import java.util.List;

public record BuyerDashboardResponse(
        boolean includeDemo,
        boolean containsDemoData,
        long totalRfqs,
        long demoRfqCount,
        long totalInvitations,
        long totalQuotationsReceived,
        double supplierResponseRatePercent,
        long totalPos,
        long demoPoCount,
        BigDecimal totalPoValue,
        Double avgProcessingHours,
        List<StatusCountPoint> rfqsByStatus,
        List<StatusCountPoint> posByStatus,
        List<MonthlySpendPoint> monthlyPoSpend,
        List<TopSupplierPoint> topSuppliers,
        List<RecentRfqItem> recentRfqs
) {
}
