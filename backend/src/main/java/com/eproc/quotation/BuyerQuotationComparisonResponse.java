package com.eproc.quotation;

import com.eproc.rfq.RfqStatus;

import java.math.BigDecimal;
import java.util.List;

public record BuyerQuotationComparisonResponse(
        Long rfqId,
        String rfqCode,
        String rfqTitle,
        int quantity,
        String unit,
        BigDecimal targetBudget,
        RfqStatus rfqStatus,
        List<BuyerQuotationItemResponse> quotations
) {
}
