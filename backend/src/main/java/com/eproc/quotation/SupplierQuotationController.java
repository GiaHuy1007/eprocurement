package com.eproc.quotation;

import com.eproc.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/supplier/quotations")
public class SupplierQuotationController {

    private final SupplierQuotationService supplierQuotationService;

    public SupplierQuotationController(SupplierQuotationService supplierQuotationService) {
        this.supplierQuotationService = supplierQuotationService;
    }

    @GetMapping
    public List<SupplierQuotationResponse> listMyQuotations(
            @AuthenticationPrincipal UserPrincipal principal) {
        return supplierQuotationService.listMyQuotations(principal);
    }

    @GetMapping("/{quotationId}")
    public SupplierQuotationResponse getMyQuotation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long quotationId) {
        return supplierQuotationService.getMyQuotation(principal, quotationId);
    }
}
