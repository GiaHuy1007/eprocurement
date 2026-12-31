package com.eproc.quotation;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqInvitation;
import com.eproc.rfq.RfqInvitationRepository;
import com.eproc.rfq.RfqRepository;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.storage.Attachment;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SupplierQuotationService {

    private final RfqInvitationRepository invitationRepository;
    private final RfqRepository rfqRepository;
    private final QuotationRepository quotationRepository;
    private final OrganizationRepository organizationRepository;
    private final AttachmentRepository attachmentRepository;
    private final AuditLogService auditLogService;

    public SupplierQuotationService(RfqInvitationRepository invitationRepository,
                                    RfqRepository rfqRepository,
                                    QuotationRepository quotationRepository,
                                    OrganizationRepository organizationRepository,
                                    AttachmentRepository attachmentRepository,
                                    AuditLogService auditLogService) {
        this.invitationRepository = invitationRepository;
        this.rfqRepository = rfqRepository;
        this.quotationRepository = quotationRepository;
        this.organizationRepository = organizationRepository;
        this.attachmentRepository = attachmentRepository;
        this.auditLogService = auditLogService;
    }

    public List<SupplierRfqSummaryResponse> listInvitedRfqs(UserPrincipal principal) {
        List<RfqInvitation> invitations = invitationRepository
                .findBySupplierOrgIdOrderByInvitedAtDesc(principal.orgId());
        if (invitations.isEmpty()) {
            return List.of();
        }

        List<Long> rfqIds = invitations.stream().map(RfqInvitation::getRfqId).toList();
        Map<Long, Rfq> visibleRfqs = rfqRepository.findAllById(rfqIds).stream()
                .filter(rfq -> rfq.getStatus() != RfqStatus.DRAFT)
                .collect(Collectors.toMap(Rfq::getId, r -> r));
        if (visibleRfqs.isEmpty()) {
            return List.of();
        }

        Map<Long, Quotation> myQuotesByRfqId = quotationRepository
                .findBySupplierOrgIdAndRfqIdIn(principal.orgId(), visibleRfqs.keySet()).stream()
                .collect(Collectors.toMap(Quotation::getRfqId, q -> q));

        return invitations.stream()
                .filter(inv -> visibleRfqs.containsKey(inv.getRfqId()))
                .map(inv -> {
                    Rfq rfq = visibleRfqs.get(inv.getRfqId());
                    Quotation q = myQuotesByRfqId.get(rfq.getId());
                    return new SupplierRfqSummaryResponse(
                            rfq.getId(),
                            rfq.getCode(),
                            rfq.getTitle(),
                            rfq.getItemName(),
                            rfq.getQuantity(),
                            rfq.getUnit(),
                            rfq.getDeliveryLocation(),
                            rfq.getDeliveryDeadline(),
                            rfq.getQuotationDeadline(),
                            rfq.getStatus(),
                            inv.getStatus(),
                            q == null ? null : q.getStatus(),
                            q == null ? null : q.getTotalPrice(),
                            rfq.isDemoData(),
                            inv.getInvitedAt(),
                            inv.getViewedAt()
                    );
                })
                .toList();
    }

    @Transactional
    public SupplierRfqDetailResponse getInvitedRfqDetail(UserPrincipal principal, Long rfqId) {
        RfqInvitation invitation = requireInvited(principal.orgId(), rfqId);
        Rfq rfq = requireVisibleRfq(rfqId);

        if (invitation.markViewed()) {
            invitationRepository.save(invitation);
        }

        String buyerOrgName = organizationRepository.findById(rfq.getBuyerOrgId())
                .map(Organization::getName)
                .orElse("—");

        List<AttachmentSummary> rfqAttachments = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.RFQ_DOC, rfq.getId())
                .stream()
                .map(Attachment::toSummary)
                .toList();

        Optional<Quotation> myQuoteOpt = quotationRepository.findByRfqIdAndSupplierOrgId(rfqId, principal.orgId());
        SupplierQuotationResponse myQuoteResponse = myQuoteOpt
                .map(q -> toQuotationResponse(q, rfq, buyerOrgName, loadQuotationDocs(q.getId())))
                .orElse(null);

        BigDecimal visibleBudget = rfq.isShowBudgetToSupplier() ? rfq.getTargetBudget() : null;
        boolean canSubmit = rfq.getStatus() == RfqStatus.OPEN
                && Instant.now().isBefore(rfq.getQuotationDeadline())
                && (myQuoteOpt.isEmpty() || myQuoteOpt.get().getStatus() == QuotationStatus.SUBMITTED);

        return new SupplierRfqDetailResponse(
                rfq.getId(),
                rfq.getCode(),
                rfq.getTitle(),
                rfq.getItemName(),
                rfq.getSpecifications(),
                rfq.getQuantity(),
                rfq.getUnit(),
                rfq.getDeliveryLocation(),
                rfq.getDeliveryDeadline(),
                rfq.getQuotationDeadline(),
                rfq.getTerms(),
                visibleBudget,
                rfq.isShowBudgetToSupplier(),
                rfq.getStatus(),
                invitation.getStatus(),
                rfq.isDemoData(),
                canSubmit,
                buyerOrgName,
                rfqAttachments,
                myQuoteResponse,
                invitation.getInvitedAt(),
                invitation.getViewedAt()
        );
    }

    @Transactional
    public SupplierQuotationResponse submitOrUpdateQuotation(UserPrincipal principal, Long rfqId,
                                                             SubmitQuotationRequest req) {
        RfqInvitation invitation = requireInvited(principal.orgId(), rfqId);
        Rfq rfq = requireVisibleRfq(rfqId);

        if (rfq.getStatus() != RfqStatus.OPEN) {
            throw AppException.badRequest("RFQ_NOT_OPEN",
                    "RFQ này không còn mở nhận báo giá.");
        }
        if (!Instant.now().isBefore(rfq.getQuotationDeadline())) {
            throw AppException.badRequest("RFQ_DEADLINE_PASSED",
                    "Đã hết thời hạn nộp báo giá cho RFQ này.");
        }
        if (req.validUntil().isBefore(LocalDate.now())) {
            throw AppException.badRequest("INVALID_VALID_UNTIL",
                    "Ngày hiệu lực báo giá phải từ hôm nay trở đi.");
        }

        // Compute total server-side so client payloads cannot tamper with quotation totals.
        BigDecimal normalizedUnitPrice = req.unitPrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPrice = normalizedUnitPrice
                .multiply(BigDecimal.valueOf(req.quantity()))
                .setScale(2, RoundingMode.HALF_UP);
        String paymentTerms = req.paymentTerms().trim();
        String notes = trimOrNull(req.notes());

        Optional<Quotation> existingOpt = quotationRepository.findByRfqIdAndSupplierOrgId(rfqId, principal.orgId());
        Quotation saved;
        boolean isUpdate;
        if (existingOpt.isPresent()) {
            Quotation existing = existingOpt.get();
            if (existing.getStatus() != QuotationStatus.SUBMITTED) {
                throw AppException.badRequest("QUOTATION_LOCKED",
                        "Báo giá đang được xem xét hoặc đã chốt kết quả, không thể chỉnh sửa.");
            }
            existing.updateSubmission(principal.userId(), normalizedUnitPrice, req.quantity(),
                    totalPrice, req.deliveryDays(), paymentTerms, req.validUntil(), notes);
            saved = quotationRepository.save(existing);
            isUpdate = true;
        } else {
            saved = quotationRepository.save(new Quotation(
                    rfqId, principal.orgId(), principal.userId(), normalizedUnitPrice,
                    req.quantity(), totalPrice, req.deliveryDays(), paymentTerms, req.validUntil(), notes
            ));
            isUpdate = false;
        }

        invitation.markQuoted();
        invitationRepository.save(invitation);

        auditLogService.log(
                isUpdate ? AuditAction.QUOTATION_UPDATED : AuditAction.QUOTATION_SUBMITTED,
                "QUOTATION",
                saved.getId(),
                Map.of(
                        "rfqId", rfq.getId(),
                        "rfqCode", rfq.getCode(),
                        "totalPrice", totalPrice,
                        "deliveryDays", req.deliveryDays(),
                        "isUpdate", isUpdate
                )
        );

        String buyerOrgName = organizationRepository.findById(rfq.getBuyerOrgId())
                .map(Organization::getName)
                .orElse("—");
        return toQuotationResponse(saved, rfq, buyerOrgName, loadQuotationDocs(saved.getId()));
    }

    public SupplierQuotationResponse getMyQuotation(UserPrincipal principal, Long quotationId) {
        Quotation q = quotationRepository.findById(quotationId)
                .orElseThrow(() -> AppException.notFound("QUOTATION_NOT_FOUND", "Không tìm thấy báo giá."));
        if (!q.getSupplierOrgId().equals(principal.orgId())) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền xem báo giá của nhà cung cấp khác.");
        }
        Rfq rfq = rfqRepository.findById(q.getRfqId()).orElse(null);
        String buyerName = rfq == null
                ? "—"
                : organizationRepository.findById(rfq.getBuyerOrgId())
                        .map(Organization::getName)
                        .orElse("—");
        return toQuotationResponse(q, rfq, buyerName, loadQuotationDocs(q.getId()));
    }

    public List<SupplierQuotationResponse> listMyQuotations(UserPrincipal principal) {
        List<Quotation> quotes = quotationRepository.findBySupplierOrgIdOrderBySubmittedAtDesc(principal.orgId());
        if (quotes.isEmpty()) {
            return List.of();
        }

        Set<Long> rfqIds = quotes.stream().map(Quotation::getRfqId).collect(Collectors.toSet());
        Map<Long, Rfq> rfqsById = rfqRepository.findAllById(rfqIds).stream()
                .collect(Collectors.toMap(Rfq::getId, r -> r));

        Set<Long> buyerOrgIds = rfqsById.values().stream()
                .map(Rfq::getBuyerOrgId)
                .collect(Collectors.toSet());
        Map<Long, String> buyerNamesById = buyerOrgIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(buyerOrgIds).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));

        List<Long> quoteIds = quotes.stream().map(Quotation::getId).toList();
        Map<Long, List<AttachmentSummary>> docsByQuoteId = attachmentRepository
                .findByEntityTypeAndEntityIdInOrderByCreatedAtDesc(AttachmentEntityType.QUOTATION_DOC, quoteIds)
                .stream()
                .collect(Collectors.groupingBy(
                        Attachment::getEntityId,
                        Collectors.mapping(Attachment::toSummary, Collectors.toList())
                ));

        return quotes.stream()
                .map(q -> {
                    Rfq rfq = rfqsById.get(q.getRfqId());
                    String buyerName = rfq == null ? "—" : buyerNamesById.getOrDefault(rfq.getBuyerOrgId(), "—");
                    return toQuotationResponse(
                            q,
                            rfq,
                            buyerName,
                            docsByQuoteId.getOrDefault(q.getId(), List.of())
                    );
                })
                .toList();
    }

    private RfqInvitation requireInvited(Long supplierOrgId, Long rfqId) {
        return invitationRepository.findByRfqIdAndSupplierOrgId(rfqId, supplierOrgId)
                .orElseThrow(() -> AppException.forbidden("RFQ_NOT_INVITED",
                        "Doanh nghiệp của bạn không được mời tham gia RFQ này."));
    }

    private Rfq requireVisibleRfq(Long rfqId) {
        return rfqRepository.findById(rfqId)
                .filter(rfq -> rfq.getStatus() != RfqStatus.DRAFT)
                .orElseThrow(() -> AppException.forbidden("RFQ_NOT_INVITED",
                        "Doanh nghiệp của bạn không được mời tham gia RFQ này."));
    }

    private List<AttachmentSummary> loadQuotationDocs(Long quotationId) {
        return attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.QUOTATION_DOC, quotationId)
                .stream()
                .map(Attachment::toSummary)
                .toList();
    }

    private SupplierQuotationResponse toQuotationResponse(Quotation q, Rfq rfq, String buyerOrgName,
                                                          List<AttachmentSummary> docs) {
        return new SupplierQuotationResponse(
                q.getId(),
                q.getRfqId(),
                rfq == null ? "—" : rfq.getCode(),
                rfq == null ? "—" : rfq.getTitle(),
                buyerOrgName,
                q.getUnitPrice(),
                q.getQuantity(),
                rfq == null ? "" : rfq.getUnit(),
                q.getTotalPrice(),
                q.getDeliveryDays(),
                q.getPaymentTerms(),
                q.getValidUntil(),
                q.getNotes(),
                q.getStatus(),
                rfq == null ? null : rfq.getQuotationDeadline(),
                docs,
                q.getSubmittedAt(),
                q.getUpdatedAt()
        );
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
