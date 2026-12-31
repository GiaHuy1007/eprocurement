package com.eproc.quotation;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/supplier/rfqs")
public class SupplierRfqController {

    private final SupplierQuotationService supplierQuotationService;

    public SupplierRfqController(SupplierQuotationService supplierQuotationService) {
        this.supplierQuotationService = supplierQuotationService;
    }

    @GetMapping
    public List<SupplierRfqSummaryResponse> listInvitedRfqs(
            @AuthenticationPrincipal UserPrincipal principal) {
        return supplierQuotationService.listInvitedRfqs(principal);
    }

    @GetMapping("/{rfqId}")
    public SupplierRfqDetailResponse getInvitedRfqDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return supplierQuotationService.getInvitedRfqDetail(principal, rfqId);
    }

    @PostMapping("/{rfqId}/quotation")
    public SupplierQuotationResponse submitOrUpdateQuotation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody SubmitQuotationRequest request) {
        return supplierQuotationService.submitOrUpdateQuotation(principal, rfqId, request);
    }
}
