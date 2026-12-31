package com.eproc.approval;

import com.eproc.quotation.AiEvaluationResponse;
import com.eproc.quotation.BuyerQuotationComparisonResponse;

public record ApprovalRequestDetailResponse(
        ApprovalRequestSummaryResponse approval,
        BuyerQuotationComparisonResponse comparison,
        AiEvaluationResponse aiEvaluation,
        boolean canDecide
) {
}
