package com.eproc.quotation;

import java.util.List;

public record AiEvaluationResponse(
        Long rfqId,
        boolean simulated,
        String disclaimer,
        String methodology,
        AiCriteriaWeights weights,
        Long recommendedQuotationId,
        String recommendedSupplierName,
        String summary,
        List<AiQuotationScore> scores
) {
}
