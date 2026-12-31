package com.eproc.dashboard;

import java.math.BigDecimal;

public record TopSupplierPoint(
        Long supplierOrgId,
        String supplierName,
        long poCount,
        BigDecimal totalSpend,
        boolean isDemoData
) {
}
