package com.eproc.rfq;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/buyer/rfqs")
public class BuyerRfqController {

    private final BuyerRfqService buyerRfqService;

    public BuyerRfqController(BuyerRfqService buyerRfqService) {
        this.buyerRfqService = buyerRfqService;
    }

    @GetMapping
    public List<BuyerRfqSummaryResponse> listRfqs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) RfqStatus status,
            @RequestParam(required = false) String q) {
        return buyerRfqService.listRfqs(principal, status, q);
    }

    @PostMapping
    public ResponseEntity<BuyerRfqDetailResponse> createDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateOrUpdateRfqRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(buyerRfqService.createDraft(principal, request));
    }

    @GetMapping("/{rfqId}")
    public BuyerRfqDetailResponse getRfqDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return buyerRfqService.getRfqDetail(principal, rfqId);
    }

    @PutMapping("/{rfqId}")
    public BuyerRfqDetailResponse updateDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody CreateOrUpdateRfqRequest request) {
        return buyerRfqService.updateDraft(principal, rfqId, request);
    }

    @PostMapping("/{rfqId}/publish")
    public BuyerRfqDetailResponse publish(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody InviteSuppliersRequest request) {
        return buyerRfqService.publish(principal, rfqId, request);
    }

    @PostMapping("/{rfqId}/invitations")
    public BuyerRfqDetailResponse inviteSuppliers(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody InviteSuppliersRequest request) {
        return buyerRfqService.inviteSuppliers(principal, rfqId, request);
    }

    @PatchMapping("/{rfqId}/cancel")
    public BuyerRfqDetailResponse cancel(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return buyerRfqService.cancel(principal, rfqId);
    }
}
