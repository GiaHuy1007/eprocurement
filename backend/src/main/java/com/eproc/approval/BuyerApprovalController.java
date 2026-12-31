package com.eproc.approval;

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
public class BuyerApprovalController {

    private final ApprovalService approvalService;

    public BuyerApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @PostMapping("/rfqs/{rfqId}/approval-requests")
    public ResponseEntity<ApprovalRequestSummaryResponse> submitApprovalRequest(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody SubmitApprovalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(approvalService.submitApprovalRequest(principal, rfqId, request));
    }

    @GetMapping("/rfqs/{rfqId}/approvals")
    public List<ApprovalRequestSummaryResponse> listApprovalsForRfq(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return approvalService.listApprovalsForRfq(principal, rfqId);
    }

    @GetMapping("/approvals")
    public List<ApprovalRequestSummaryResponse> listApprovals(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ApprovalStatus status) {
        return approvalService.listApprovals(principal, status);
    }

    @GetMapping("/approvals/{approvalId}")
    public ApprovalRequestDetailResponse getApprovalDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long approvalId) {
        return approvalService.getApprovalDetail(principal, approvalId);
    }

    @PostMapping("/approvals/{approvalId}/approve")
    public ApprovalRequestDetailResponse approve(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long approvalId,
            @Valid @RequestBody(required = false) ApproveApprovalRequest request) {
        return approvalService.approve(principal, approvalId, request);
    }

    @PostMapping("/approvals/{approvalId}/reject")
    public ApprovalRequestDetailResponse reject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long approvalId,
            @Valid @RequestBody RejectApprovalRequest request) {
        return approvalService.reject(principal, approvalId, request);
    }
}
