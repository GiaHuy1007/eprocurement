package com.eproc.organization;

import com.eproc.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/buyer/suppliers")
public class BuyerSupplierController {

    private final SupplierDirectoryService service;

    public BuyerSupplierController(SupplierDirectoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<BuyerSupplierSummaryResponse> listSuppliers(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q) {
        return service.listApprovedSuppliersForBuyer(principal, category, q);
    }

    @GetMapping("/categories")
    public List<String> listCategories() {
        return service.listAvailableCategories();
    }

    @GetMapping("/{supplierOrgId}")
    public BuyerSupplierDetailResponse getSupplierDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long supplierOrgId) {
        return service.getApprovedSupplierDetailForBuyer(principal, supplierOrgId);
    }
}
