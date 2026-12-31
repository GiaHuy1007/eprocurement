package com.eproc.approval;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.quotation.AiEvaluationResponse;
import com.eproc.quotation.BuyerQuotationComparisonResponse;
import com.eproc.quotation.BuyerQuotationService;
import com.eproc.quotation.Quotation;
import com.eproc.quotation.QuotationRepository;
import com.eproc.quotation.QuotationStatus;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqRepository;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ApprovalService {

    private final ApprovalRequestRepository approvalRepository;
    private final RfqRepository rfqRepository;
    private final QuotationRepository quotationRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final BuyerQuotationService buyerQuotationService;
    private final AuditLogService auditLogService;

    public ApprovalService(ApprovalRequestRepository approvalRepository,
                           RfqRepository rfqRepository,
                           QuotationRepository quotationRepository,
                           OrganizationRepository organizationRepository,
                           UserRepository userRepository,
                           BuyerQuotationService buyerQuotationService,
                           AuditLogService auditLogService) {
        this.approvalRepository = approvalRepository;
        this.rfqRepository = rfqRepository;
        this.quotationRepository = quotationRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.buyerQuotationService = buyerQuotationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ApprovalRequestSummaryResponse submitApprovalRequest(UserPrincipal principal, Long rfqId,
                                                                SubmitApprovalRequest req) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() != RfqStatus.OPEN && rfq.getStatus() != RfqStatus.EVALUATING) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Chỉ có thể gửi trình duyệt khi RFQ đang ở trạng thái OPEN hoặc EVALUATING.");
        }
        if (approvalRepository.existsByRfqIdAndStatus(rfqId, ApprovalStatus.PENDING)) {
            throw AppException.badRequest("APPROVAL_ALREADY_PENDING",
                    "RFQ này đã có yêu cầu phê duyệt đang chờ xử lý.");
        }

        List<Quotation> rfqQuotes = quotationRepository.findByRfqIdOrderByTotalPriceAsc(rfqId);
        Quotation selected = rfqQuotes.stream()
                .filter(q -> q.getId().equals(req.quotationId()))
                .findFirst()
                .orElseThrow(() -> AppException.badRequest("INVALID_QUOTATION",
                        "Báo giá được chọn không thuộc RFQ này."));

        AiEvaluationResponse aiEval = buyerQuotationService.evaluateQuotationsWithSimulatedAi(principal, rfqId);
        String snapshot = aiEval.summary() + " [" + aiEval.disclaimer() + "]";

        ApprovalRequest saved = approvalRepository.save(new ApprovalRequest(
                rfqId,
                selected.getId(),
                principal.userId(),
                snapshot,
                trimOrNull(req.justification())
        ));

        rfq.markPendingApproval();
        rfqRepository.save(rfq);

        List<Quotation> toLock = rfqQuotes.stream()
                .filter(q -> q.getStatus() == QuotationStatus.SUBMITTED)
                .toList();
        if (!toLock.isEmpty()) {
            toLock.forEach(q -> q.updateStatus(QuotationStatus.UNDER_REVIEW));
            quotationRepository.saveAll(toLock);
        }

        auditLogService.log(AuditAction.APPROVAL_SUBMITTED, "APPROVAL_REQUEST", saved.getId(), Map.of(
                "rfqId", rfq.getId(),
                "rfqCode", rfq.getCode(),
                "quotationId", selected.getId(),
                "supplierOrgId", selected.getSupplierOrgId()
        ));

        return toSummaries(List.of(saved), Map.of(rfq.getId(), rfq)).get(0);
    }

    public List<ApprovalRequestSummaryResponse> listApprovals(UserPrincipal principal, ApprovalStatus status) {
        List<Rfq> buyerRfqs = rfqRepository.findByBuyerOrgIdOrderByCreatedAtDesc(principal.orgId());
        if (buyerRfqs.isEmpty()) {
            return List.of();
        }
        Map<Long, Rfq> rfqsById = buyerRfqs.stream()
                .collect(Collectors.toMap(Rfq::getId, r -> r));
        List<ApprovalRequest> approvals = approvalRepository
                .findByRfqIdInOrderByCreatedAtDesc(rfqsById.keySet())
                .stream()
                .filter(a -> status == null || a.getStatus() == status)
                .toList();
        return toSummaries(approvals, rfqsById);
    }

    public List<ApprovalRequestSummaryResponse> listApprovalsForRfq(UserPrincipal principal, Long rfqId) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        List<ApprovalRequest> approvals = approvalRepository.findByRfqIdOrderByCreatedAtDesc(rfqId);
        return toSummaries(approvals, Map.of(rfq.getId(), rfq));
    }

    public ApprovalRequestDetailResponse getApprovalDetail(UserPrincipal principal, Long approvalId) {
        ApprovalRequest approval = requireApproval(approvalId);
        Rfq rfq = requireOwnRfq(principal.orgId(), approval.getRfqId());
        return buildDetailResponse(principal, approval, rfq);
    }

    @Transactional
    public ApprovalRequestDetailResponse approve(UserPrincipal principal, Long approvalId,
                                                 ApproveApprovalRequest req) {
        ApprovalRequest approval = requireApproval(approvalId);
        Rfq rfq = requireOwnRfq(principal.orgId(), approval.getRfqId());
        requireApproverRole(principal);
        requirePendingApproval(approval, rfq);

        approval.approve(principal.userId(), trimOrNull(req == null ? null : req.decisionNote()));
        approvalRepository.save(approval);

        rfq.markApproved();
        rfqRepository.save(rfq);

        List<Quotation> rfqQuotes = quotationRepository.findByRfqIdOrderByTotalPriceAsc(rfq.getId());
        Long chosenSupplierOrgId = null;
        for (Quotation q : rfqQuotes) {
            if (q.getId().equals(approval.getQuotationId())) {
                q.updateStatus(QuotationStatus.SELECTED);
                chosenSupplierOrgId = q.getSupplierOrgId();
            } else {
                q.updateStatus(QuotationStatus.NOT_SELECTED);
            }
        }
        quotationRepository.saveAll(rfqQuotes);

        auditLogService.log(AuditAction.APPROVAL_APPROVED, "APPROVAL_REQUEST", approval.getId(), Map.of(
                "rfqId", rfq.getId(),
                "rfqCode", rfq.getCode(),
                "quotationId", approval.getQuotationId(),
                "supplierOrgId", chosenSupplierOrgId == null ? -1L : chosenSupplierOrgId
        ));

        return buildDetailResponse(principal, approval, rfq);
    }

    @Transactional
    public ApprovalRequestDetailResponse reject(UserPrincipal principal, Long approvalId,
                                                RejectApprovalRequest req) {
        ApprovalRequest approval = requireApproval(approvalId);
        Rfq rfq = requireOwnRfq(principal.orgId(), approval.getRfqId());
        requireApproverRole(principal);
        requirePendingApproval(approval, rfq);

        String note = req.decisionNote().trim();
        approval.reject(principal.userId(), note);
        approvalRepository.save(approval);

        rfq.markEvaluating();
        rfqRepository.save(rfq);

        auditLogService.log(AuditAction.APPROVAL_REJECTED, "APPROVAL_REQUEST", approval.getId(), Map.of(
                "rfqId", rfq.getId(),
                "rfqCode", rfq.getCode(),
                "quotationId", approval.getQuotationId(),
                "decisionNote", note
        ));

        return buildDetailResponse(principal, approval, rfq);
    }

    private ApprovalRequestDetailResponse buildDetailResponse(UserPrincipal principal,
                                                              ApprovalRequest approval, Rfq rfq) {
        ApprovalRequestSummaryResponse summary = toSummaries(List.of(approval), Map.of(rfq.getId(), rfq)).get(0);
        BuyerQuotationComparisonResponse comparison = buyerQuotationService.getQuotationComparison(principal, rfq.getId());
        AiEvaluationResponse aiEval = buyerQuotationService.evaluateQuotationsWithSimulatedAi(principal, rfq.getId());
        boolean canDecide = principal.isBuyerApprover()
                && approval.getStatus() == ApprovalStatus.PENDING
                && rfq.getStatus() == RfqStatus.PENDING_APPROVAL;
        return new ApprovalRequestDetailResponse(summary, comparison, aiEval, canDecide);
    }

    private List<ApprovalRequestSummaryResponse> toSummaries(List<ApprovalRequest> approvals,
                                                             Map<Long, Rfq> rfqsById) {
        if (approvals.isEmpty()) {
            return List.of();
        }
        Set<Long> quoteIds = approvals.stream().map(ApprovalRequest::getQuotationId).collect(Collectors.toSet());
        Map<Long, Quotation> quotesById = quotationRepository.findAllById(quoteIds).stream()
                .collect(Collectors.toMap(Quotation::getId, q -> q));

        Set<Long> supplierIds = quotesById.values().stream()
                .map(Quotation::getSupplierOrgId)
                .collect(Collectors.toSet());
        Map<Long, String> supplierNames = supplierIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(supplierIds).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));

        Set<Long> userIds = new HashSet<>();
        for (ApprovalRequest a : approvals) {
            userIds.add(a.getRequestedBy());
            if (a.getApproverId() != null) {
                userIds.add(a.getApproverId());
            }
        }
        Map<Long, String> userNames = userIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));

        return approvals.stream()
                .map(a -> {
                    Rfq rfq = rfqsById.get(a.getRfqId());
                    Quotation q = quotesById.get(a.getQuotationId());
                    return new ApprovalRequestSummaryResponse(
                            a.getId(),
                            a.getRfqId(),
                            rfq == null ? "—" : rfq.getCode(),
                            rfq == null ? "—" : rfq.getTitle(),
                            rfq == null ? null : rfq.getStatus(),
                            a.getQuotationId(),
                            q == null ? null : q.getSupplierOrgId(),
                            q == null ? "—" : supplierNames.getOrDefault(q.getSupplierOrgId(), "—"),
                            q == null ? BigDecimal.ZERO : q.getTotalPrice(),
                            q == null ? 0 : q.getDeliveryDays(),
                            q == null ? "" : q.getPaymentTerms(),
                            a.getRequestedBy(),
                            userNames.getOrDefault(a.getRequestedBy(), "—"),
                            a.getApproverId(),
                            a.getApproverId() == null ? null : userNames.getOrDefault(a.getApproverId(), "—"),
                            a.getJustification(),
                            a.getAiSummarySnapshot(),
                            a.getDecisionNote(),
                            a.getStatus(),
                            a.getCreatedAt(),
                            a.getDecidedAt()
                    );
                })
                .toList();
    }

    private ApprovalRequest requireApproval(Long approvalId) {
        return approvalRepository.findById(approvalId)
                .orElseThrow(() -> AppException.notFound("APPROVAL_NOT_FOUND", "Không tìm thấy yêu cầu phê duyệt."));
    }

    private Rfq requireOwnRfq(Long buyerOrgId, Long rfqId) {
        Rfq rfq = rfqRepository.findById(rfqId)
                .orElseThrow(() -> AppException.notFound("RFQ_NOT_FOUND", "Không tìm thấy RFQ."));
        if (!rfq.getBuyerOrgId().equals(buyerOrgId)) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền truy cập RFQ của doanh nghiệp khác.");
        }
        return rfq;
    }

    private void requireApproverRole(UserPrincipal principal) {
        if (!principal.isBuyerApprover()) {
            throw AppException.forbidden("APPROVER_ROLE_REQUIRED",
                    "Chỉ người có thẩm quyền phê duyệt (BUYER_APPROVER / BUYER_ADMIN) mới được thực hiện thao tác này.");
        }
    }

    private void requirePendingApproval(ApprovalRequest approval, Rfq rfq) {
        if (approval.getStatus() != ApprovalStatus.PENDING) {
            throw AppException.badRequest("APPROVAL_ALREADY_DECIDED",
                    "Yêu cầu phê duyệt này đã được xử lý trước đó.");
        }
        if (rfq.getStatus() != RfqStatus.PENDING_APPROVAL) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Trạng thái RFQ hiện tại không cho phép phê duyệt.");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
