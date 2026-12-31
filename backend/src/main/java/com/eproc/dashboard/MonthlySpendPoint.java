package com.eproc.dashboard;

import java.math.BigDecimal;

public record MonthlySpendPoint(
        String month,
        long poCount,
        BigDecimal totalAmount
) {
}
