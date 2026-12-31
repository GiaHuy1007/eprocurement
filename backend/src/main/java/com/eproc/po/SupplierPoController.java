package com.eproc.po;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/supplier/pos")
public class SupplierPoController {

    private final PurchaseOrderService poService;

    public SupplierPoController(PurchaseOrderService poService) {
        this.poService = poService;
    }

    @GetMapping
    public List<PurchaseOrderResponse> listSupplierPos(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) PoStatus status) {
        return poService.listSupplierPos(principal, status);
    }

    @GetMapping("/{poId}")
    public PurchaseOrderResponse getSupplierPoDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long poId) {
        return poService.getSupplierPoDetail(principal, poId);
    }

    @PatchMapping("/{poId}/status")
    public PurchaseOrderResponse updateStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long poId,
            @Valid @RequestBody UpdatePoStatusRequest request) {
        return poService.updateSupplierPoStatus(principal, poId, request);
    }
}
