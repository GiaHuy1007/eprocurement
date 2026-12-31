package com.eproc.quotation;

import com.eproc.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/buyer/rfqs")
public class BuyerQuotationController {

    private final BuyerQuotationService buyerQuotationService;

    public BuyerQuotationController(BuyerQuotationService buyerQuotationService) {
        this.buyerQuotationService = buyerQuotationService;
    }

    @GetMapping("/{rfqId}/quotations")
    public BuyerQuotationComparisonResponse getQuotationComparison(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return buyerQuotationService.getQuotationComparison(principal, rfqId);
    }

    @PostMapping("/{rfqId}/ai-evaluate")
    public AiEvaluationResponse evaluateWithSimulatedAi(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return buyerQuotationService.evaluateQuotationsWithSimulatedAi(principal, rfqId);
    }
}
