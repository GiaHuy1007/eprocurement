package com.eproc.quotation;

import java.util.List;

public record AiQuotationScore(
        Long quotationId,
        Long supplierOrgId,
        String supplierName,
        int rank,
        int totalScore,
        int priceScore,
        int deliveryScore,
        int paymentScore,
        int reputationScore,
        boolean recommended,
        String badgeText,
        List<String> pros,
        List<String> cons
) {
}
