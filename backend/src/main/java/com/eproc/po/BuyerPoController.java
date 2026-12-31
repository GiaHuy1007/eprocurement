package com.eproc.po;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/buyer")
public class BuyerPoController {

    private final PurchaseOrderService poService;

    public BuyerPoController(PurchaseOrderService poService) {
        this.poService = poService;
    }

    @PostMapping("/rfqs/{rfqId}/po")
    public ResponseEntity<PurchaseOrderResponse> issuePo(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody(required = false) CreatePoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(poService.issuePo(principal, rfqId, request));
    }

    @GetMapping("/pos")
    public List<PurchaseOrderResponse> listBuyerPos(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) PoStatus status) {
        return poService.listBuyerPos(principal, status);
    }

    @GetMapping("/pos/{poId}")
    public PurchaseOrderResponse getBuyerPoDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long poId) {
        return poService.getBuyerPoDetail(principal, poId);
    }

    @PostMapping("/pos/{poId}/review")
    public ResponseEntity<PurchaseOrderResponse> submitReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long poId,
            @Valid @RequestBody SubmitSupplierReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(poService.submitReview(principal, poId, request));
    }
}
