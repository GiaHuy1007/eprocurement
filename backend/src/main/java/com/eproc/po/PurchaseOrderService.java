package com.eproc.po;

import com.eproc.approval.ApprovalRequest;
import com.eproc.approval.ApprovalRequestRepository;
import com.eproc.approval.ApprovalStatus;
import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.SupplierReview;
import com.eproc.organization.SupplierReviewRepository;
import com.eproc.quotation.Quotation;
import com.eproc.quotation.QuotationRepository;
import com.eproc.quotation.QuotationStatus;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqRepository;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Year;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository poRepository;
    private final RfqRepository rfqRepository;
    private final QuotationRepository quotationRepository;
    private final ApprovalRequestRepository approvalRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final SupplierReviewRepository reviewRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AuditLogService auditLogService;

    public PurchaseOrderService(PurchaseOrderRepository poRepository,
                                RfqRepository rfqRepository,
                                QuotationRepository quotationRepository,
                                ApprovalRequestRepository approvalRepository,
                                OrganizationRepository organizationRepository,
                                UserRepository userRepository,
                                SupplierReviewRepository reviewRepository,
                                JdbcTemplate jdbcTemplate,
                                AuditLogService auditLogService) {
        this.poRepository = poRepository;
        this.rfqRepository = rfqRepository;
        this.quotationRepository = quotationRepository;
        this.approvalRepository = approvalRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PurchaseOrderResponse issuePo(UserPrincipal principal, Long rfqId, CreatePoRequest req) {
        Rfq rfq = rfqRepository.findById(rfqId)
                .orElseThrow(() -> AppException.notFound("RFQ_NOT_FOUND", "Không tìm thấy RFQ."));
        if (!rfq.getBuyerOrgId().equals(principal.orgId())) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền phát hành PO cho RFQ của doanh nghiệp khác.");
        }
        if (!principal.isBuyerApprover()) {
            throw AppException.forbidden("APPROVER_ROLE_REQUIRED",
                    "Chỉ người có thẩm quyền (BUYER_APPROVER / BUYER_ADMIN) mới được phát hành PO.");
        }
        if (rfq.getStatus() == RfqStatus.PO_ISSUED || poRepository.existsByRfqId(rfqId)) {
            throw AppException.conflict("PO_ALREADY_EXISTS",
                    "RFQ này đã được phát hành đơn đặt hàng (PO).");
        }
        if (rfq.getStatus() != RfqStatus.APPROVED) {
            throw AppException.badRequest("APPROVAL_REQUIRED",
                    "Chỉ được phát hành PO khi yêu cầu phê duyệt đã ở trạng thái APPROVED.");
        }

        ApprovalRequest approval = approvalRepository
                .findFirstByRfqIdAndStatusOrderByDecidedAtDesc(rfqId, ApprovalStatus.APPROVED)
                .orElseThrow(() -> AppException.badRequest("APPROVAL_REQUIRED",
                        "Không tìm thấy phê duyệt hợp lệ (APPROVED) cho RFQ này."));

        Quotation winningQuote = quotationRepository.findById(approval.getQuotationId())
                .filter(q -> q.getRfqId().equals(rfqId) && q.getStatus() == QuotationStatus.SELECTED)
                .orElseThrow(() -> AppException.badRequest("INVALID_QUOTATION",
                        "Báo giá trúng thầu không hợp lệ để phát hành PO."));

        // Flush Rfq status transition with @Version optimistic lock before inserting PO.
        rfq.markPoIssued();
        rfqRepository.saveAndFlush(rfq);

        String poNumber = generateSequentialPoNumber();
        String deliveryLocation = trimOrDefault(
                req == null ? null : req.deliveryLocation(), rfq.getDeliveryLocation());
        LocalDate expectedDeliveryDate = (req != null && req.expectedDeliveryDate() != null)
                ? req.expectedDeliveryDate()
                : LocalDate.now().plusDays(winningQuote.getDeliveryDays());
        String paymentTerms = trimOrDefault(
                req == null ? null : req.paymentTerms(), winningQuote.getPaymentTerms());

        PurchaseOrder saved = poRepository.save(new PurchaseOrder(
                poNumber,
                rfq.getId(),
                winningQuote.getId(),
                principal.orgId(),
                winningQuote.getSupplierOrgId(),
                principal.userId(),
                winningQuote.getTotalPrice(),
                deliveryLocation,
                expectedDeliveryDate,
                paymentTerms
        ));

        auditLogService.log(AuditAction.PO_ISSUED, "PURCHASE_ORDER", saved.getId(), Map.of(
                "poNumber", saved.getPoNumber(),
                "rfqId", rfq.getId(),
                "rfqCode", rfq.getCode(),
                "quotationId", winningQuote.getId(),
                "supplierOrgId", winningQuote.getSupplierOrgId(),
                "totalAmount", saved.getTotalAmount()
        ));

        return toResponses(List.of(saved), true).get(0);
    }

    public List<PurchaseOrderResponse> listBuyerPos(UserPrincipal principal, PoStatus status) {
        List<PurchaseOrder> pos = poRepository.findByBuyerOrgIdOrderByCreatedAtDesc(principal.orgId())
                .stream()
                .filter(po -> status == null || po.getStatus() == status)
                .toList();
        return toResponses(pos, true);
    }

    public PurchaseOrderResponse getBuyerPoDetail(UserPrincipal principal, Long poId) {
        PurchaseOrder po = requireBuyerPo(principal.orgId(), poId);
        return toResponses(List.of(po), true).get(0);
    }

    public List<PurchaseOrderResponse> listSupplierPos(UserPrincipal principal, PoStatus status) {
        List<PurchaseOrder> pos = poRepository.findBySupplierOrgIdOrderByCreatedAtDesc(principal.orgId())
                .stream()
                .filter(po -> status == null || po.getStatus() == status)
                .toList();
        return toResponses(pos, false);
    }

    public PurchaseOrderResponse getSupplierPoDetail(UserPrincipal principal, Long poId) {
        PurchaseOrder po = requireSupplierPo(principal.orgId(), poId);
        return toResponses(List.of(po), false).get(0);
    }

    @Transactional
    public PurchaseOrderResponse updateSupplierPoStatus(UserPrincipal principal, Long poId,
                                                        UpdatePoStatusRequest req) {
        PurchaseOrder po = requireSupplierPo(principal.orgId(), poId);
        PoStatus current = po.getStatus();
        PoStatus next = req.status();
        if (!isValidForwardTransition(current, next)) {
            throw AppException.badRequest("INVALID_PO_TRANSITION",
                    "Chuyển trạng thái đơn hàng không hợp lệ (chỉ cho phép ISSUED → CONFIRMED → DELIVERING → COMPLETED).");
        }

        po.updateStatus(next);
        PurchaseOrder saved = poRepository.save(po);

        auditLogService.log(AuditAction.PO_STATUS_UPDATED, "PURCHASE_ORDER", saved.getId(), Map.of(
                "poNumber", saved.getPoNumber(),
                "fromStatus", current.name(),
                "toStatus", next.name()
        ));

        return toResponses(List.of(saved), false).get(0);
    }

    @Transactional
    public PurchaseOrderResponse submitReview(UserPrincipal principal, Long poId,
                                              SubmitSupplierReviewRequest req) {
        PurchaseOrder po = requireBuyerPo(principal.orgId(), poId);
        if (po.getStatus() != PoStatus.COMPLETED) {
            throw AppException.badRequest("PO_NOT_COMPLETED",
                    "Chỉ có thể đánh giá nhà cung cấp sau khi đơn hàng hoàn tất (COMPLETED).");
        }
        if (reviewRepository.existsByPoId(poId)) {
            throw AppException.badRequest("PO_ALREADY_REVIEWED",
                    "Đơn hàng này đã được đánh giá trước đó.");
        }

        reviewRepository.save(new SupplierReview(
                po.getId(),
                principal.orgId(),
                po.getSupplierOrgId(),
                req.rating().shortValue(),
                trimOrNull(req.comment())
        ));

        auditLogService.log(AuditAction.SUPPLIER_REVIEWED, "PURCHASE_ORDER", po.getId(), Map.of(
                "poNumber", po.getPoNumber(),
                "supplierOrgId", po.getSupplierOrgId(),
                "rating", req.rating()
        ));

        return toResponses(List.of(po), true).get(0);
    }

    private PurchaseOrder requireBuyerPo(Long buyerOrgId, Long poId) {
        PurchaseOrder po = poRepository.findById(poId)
                .orElseThrow(() -> AppException.notFound("PO_NOT_FOUND", "Không tìm thấy đơn đặt hàng (PO)."));
        if (!po.getBuyerOrgId().equals(buyerOrgId)) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền truy cập đơn đặt hàng của doanh nghiệp khác.");
        }
        return po;
    }

    private PurchaseOrder requireSupplierPo(Long supplierOrgId, Long poId) {
        PurchaseOrder po = poRepository.findById(poId)
                .orElseThrow(() -> AppException.notFound("PO_NOT_FOUND", "Không tìm thấy đơn đặt hàng (PO)."));
        if (!po.getSupplierOrgId().equals(supplierOrgId)) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền truy cập đơn đặt hàng của nhà cung cấp khác.");
        }
        return po;
    }

    private boolean isValidForwardTransition(PoStatus current, PoStatus next) {
        return (current == PoStatus.ISSUED && next == PoStatus.CONFIRMED)
                || (current == PoStatus.CONFIRMED && next == PoStatus.DELIVERING)
                || (current == PoStatus.DELIVERING && next == PoStatus.COMPLETED);
    }

    // shortcut: scans current year's PO numbers in-memory, upgrade to a yearly DB sequence if volume exceeds thousands/year.
    private String generateSequentialPoNumber() {
        int year = Year.now().getValue();
        String prefix = "PO-" + year + "-";
        List<String> existing = jdbcTemplate.queryForList(
                "SELECT po_number FROM purchase_orders WHERE po_number LIKE ?",
                String.class, prefix + "%");
        int maxSeq = 0;
        for (String code : existing) {
            if (code != null && code.startsWith(prefix)) {
                String tail = code.substring(prefix.length());
                try {
                    maxSeq = Math.max(maxSeq, Integer.parseInt(tail));
                } catch (NumberFormatException ignored) {
                    // Ignore non-numeric legacy codes if present.
                }
            }
        }
        int next = maxSeq + 1;
        String candidate = String.format("PO-%d-%03d", year, next);
        while (poRepository.existsByPoNumber(candidate)) {
            next++;
            candidate = String.format("PO-%d-%03d", year, next);
        }
        return candidate;
    }

    private List<PurchaseOrderResponse> toResponses(List<PurchaseOrder> pos, boolean isBuyerView) {
        if (pos.isEmpty()) {
            return List.of();
        }
        Set<Long> rfqIds = pos.stream().map(PurchaseOrder::getRfqId).collect(Collectors.toSet());
        Map<Long, Rfq> rfqsById = rfqRepository.findAllById(rfqIds).stream()
                .collect(Collectors.toMap(Rfq::getId, r -> r));

        Set<Long> orgIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (PurchaseOrder po : pos) {
            orgIds.add(po.getBuyerOrgId());
            orgIds.add(po.getSupplierOrgId());
            userIds.add(po.getIssuedBy());
        }
        Map<Long, Organization> orgsById = organizationRepository.findAllById(orgIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));
        Map<Long, String> userNames = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));

        List<Long> poIds = pos.stream().map(PurchaseOrder::getId).toList();
        Map<Long, SupplierReview> reviewsByPoId = reviewRepository.findByPoIdIn(poIds).stream()
                .collect(Collectors.toMap(SupplierReview::getPoId, r -> r));

        return pos.stream()
                .map(po -> {
                    Rfq rfq = rfqsById.get(po.getRfqId());
                    Organization buyer = orgsById.get(po.getBuyerOrgId());
                    Organization supplier = orgsById.get(po.getSupplierOrgId());
                    SupplierReview rev = reviewsByPoId.get(po.getId());
                    PoReviewResponse revRes = rev == null
                            ? null
                            : new PoReviewResponse(rev.getId(), rev.getRating(), rev.getComment(), rev.getCreatedAt());
                    boolean canReview = isBuyerView && po.getStatus() == PoStatus.COMPLETED && rev == null;
                    return new PurchaseOrderResponse(
                            po.getId(),
                            po.getPoNumber(),
                            po.getRfqId(),
                            rfq == null ? "—" : rfq.getCode(),
                            rfq == null ? "—" : rfq.getTitle(),
                            rfq == null ? "—" : rfq.getItemName(),
                            rfq == null ? 0 : rfq.getQuantity(),
                            rfq == null ? "" : rfq.getUnit(),
                            po.getQuotationId(),
                            po.getBuyerOrgId(),
                            buyer == null ? "—" : buyer.getName(),
                            po.getSupplierOrgId(),
                            supplier == null ? "—" : supplier.getName(),
                            supplier == null ? "" : supplier.getTaxCode(),
                            po.getIssuedBy(),
                            userNames.getOrDefault(po.getIssuedBy(), "—"),
                            po.getTotalAmount(),
                            po.getDeliveryLocation(),
                            po.getExpectedDeliveryDate(),
                            po.getPaymentTerms(),
                            po.getStatus(),
                            po.isDemoData(),
                            canReview,
                            revRes,
                            po.getCreatedAt(),
                            po.getUpdatedAt()
                    );
                })
                .toList();
    }

    private String trimOrDefault(String value, String fallback) {
        String trimmed = trimOrNull(value);
        return trimmed != null ? trimmed : fallback;
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
