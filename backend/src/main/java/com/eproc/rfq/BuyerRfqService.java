package com.eproc.rfq;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.storage.Attachment;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class BuyerRfqService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RfqRepository rfqRepository;
    private final RfqInvitationRepository invitationRepository;
    private final OrganizationRepository organizationRepository;
    private final AttachmentRepository attachmentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AuditLogService auditLogService;

    public BuyerRfqService(RfqRepository rfqRepository,
                           RfqInvitationRepository invitationRepository,
                           OrganizationRepository organizationRepository,
                           AttachmentRepository attachmentRepository,
                           JdbcTemplate jdbcTemplate,
                           AuditLogService auditLogService) {
        this.rfqRepository = rfqRepository;
        this.invitationRepository = invitationRepository;
        this.organizationRepository = organizationRepository;
        this.attachmentRepository = attachmentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public BuyerRfqDetailResponse createDraft(UserPrincipal principal, CreateOrUpdateRfqRequest req) {
        validateFutureDeadline(req.quotationDeadline());
        String code = generateUniqueCode();
        Rfq rfq = rfqRepository.save(new Rfq(
                code,
                principal.orgId(),
                principal.userId(),
                req.title().trim(),
                req.itemName().trim(),
                trimOrNull(req.specifications()),
                req.quantity(),
                req.unit().trim(),
                req.deliveryLocation().trim(),
                req.deliveryDeadline(),
                req.quotationDeadline(),
                trimOrNull(req.terms()),
                req.targetBudget(),
                Boolean.TRUE.equals(req.showBudgetToSupplier())
        ));
        auditLogService.log(AuditAction.RFQ_CREATED, "RFQ", rfq.getId(), Map.of(
                "code", rfq.getCode(),
                "quantity", rfq.getQuantity(),
                "unit", rfq.getUnit()
        ));
        return toDetailResponse(rfq);
    }

    @Transactional
    public BuyerRfqDetailResponse updateDraft(UserPrincipal principal, Long rfqId,
                                              CreateOrUpdateRfqRequest req) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() != RfqStatus.DRAFT) {
            throw AppException.badRequest("RFQ_NOT_EDITABLE",
                    "Chỉ có thể chỉnh sửa yêu cầu mua hàng khi còn ở trạng thái Nháp (DRAFT).");
        }
        validateFutureDeadline(req.quotationDeadline());
        rfq.updateDraft(
                req.title().trim(),
                req.itemName().trim(),
                trimOrNull(req.specifications()),
                req.quantity(),
                req.unit().trim(),
                req.deliveryLocation().trim(),
                req.deliveryDeadline(),
                req.quotationDeadline(),
                trimOrNull(req.terms()),
                req.targetBudget(),
                Boolean.TRUE.equals(req.showBudgetToSupplier())
        );
        rfqRepository.save(rfq);
        auditLogService.log(AuditAction.RFQ_UPDATED, "RFQ", rfq.getId(), Map.of("code", rfq.getCode()));
        return toDetailResponse(rfq);
    }

    @Transactional
    public BuyerRfqDetailResponse publish(UserPrincipal principal, Long rfqId,
                                          InviteSuppliersRequest req) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() != RfqStatus.DRAFT) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Chỉ có thể phát hành RFQ đang ở trạng thái Nháp (DRAFT).");
        }
        validateFutureDeadline(rfq.getQuotationDeadline());
        List<Long> validSupplierIds = validateApprovedSuppliers(req.supplierOrgIds());
        int newlyInvited = saveMissingInvitations(rfq.getId(), validSupplierIds);

        rfq.publish();
        rfqRepository.save(rfq);
        auditLogService.log(AuditAction.RFQ_PUBLISHED, "RFQ", rfq.getId(), Map.of(
                "code", rfq.getCode(),
                "invitedCount", validSupplierIds.size(),
                "newlyInvited", newlyInvited
        ));
        return toDetailResponse(rfq);
    }

    @Transactional
    public BuyerRfqDetailResponse inviteSuppliers(UserPrincipal principal, Long rfqId,
                                                  InviteSuppliersRequest req) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() != RfqStatus.DRAFT && rfq.getStatus() != RfqStatus.OPEN) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Chỉ có thể mời nhà cung cấp khi RFQ đang ở trạng thái DRAFT hoặc OPEN.");
        }
        validateFutureDeadline(rfq.getQuotationDeadline());
        List<Long> validSupplierIds = validateApprovedSuppliers(req.supplierOrgIds());
        int newlyInvited = saveMissingInvitations(rfq.getId(), validSupplierIds);

        auditLogService.log(AuditAction.RFQ_SUPPLIER_INVITED, "RFQ", rfq.getId(), Map.of(
                "code", rfq.getCode(),
                "newlyInvited", newlyInvited
        ));
        return toDetailResponse(rfq);
    }

    @Transactional
    public BuyerRfqDetailResponse cancel(UserPrincipal principal, Long rfqId) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() != RfqStatus.DRAFT && rfq.getStatus() != RfqStatus.OPEN) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Chỉ có thể hủy RFQ khi còn ở trạng thái DRAFT hoặc OPEN.");
        }
        rfq.cancel();
        rfqRepository.save(rfq);
        auditLogService.log(AuditAction.RFQ_CANCELLED, "RFQ", rfq.getId(), Map.of("code", rfq.getCode()));
        return toDetailResponse(rfq);
    }

    public List<BuyerRfqSummaryResponse> listRfqs(UserPrincipal principal, RfqStatus status, String q) {
        String query = normalizeQuery(q);
        List<Rfq> rfqs = rfqRepository.findByBuyerOrgIdOrderByCreatedAtDesc(principal.orgId())
                .stream()
                .filter(rfq -> status == null || rfq.getStatus() == status)
                .filter(rfq -> query == null
                        || containsIgnoreCase(rfq.getCode(), query)
                        || containsIgnoreCase(rfq.getTitle(), query)
                        || containsIgnoreCase(rfq.getItemName(), query))
                .toList();

        if (rfqs.isEmpty()) {
            return List.of();
        }

        List<Long> rfqIds = rfqs.stream().map(Rfq::getId).toList();
        Map<Long, Long> invitedCounts = invitationRepository.findByRfqIdIn(rfqIds).stream()
                .collect(Collectors.groupingBy(RfqInvitation::getRfqId, Collectors.counting()));
        Map<Long, Long> quotedCounts = loadQuotedCountsForBuyer(principal.orgId());

        return rfqs.stream()
                .map(rfq -> new BuyerRfqSummaryResponse(
                        rfq.getId(), rfq.getCode(), rfq.getTitle(), rfq.getItemName(),
                        rfq.getQuantity(), rfq.getUnit(), rfq.getDeliveryLocation(),
                        rfq.getDeliveryDeadline(), rfq.getQuotationDeadline(),
                        rfq.getVisibility(), rfq.getStatus(), rfq.isDemoData(),
                        invitedCounts.getOrDefault(rfq.getId(), 0L).intValue(),
                        quotedCounts.getOrDefault(rfq.getId(), 0L).intValue(),
                        rfq.getCreatedAt()
                ))
                .toList();
    }

    public BuyerRfqDetailResponse getRfqDetail(UserPrincipal principal, Long rfqId) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        return toDetailResponse(rfq);
    }

    private BuyerRfqDetailResponse toDetailResponse(Rfq rfq) {
        List<RfqInvitation> invitations = invitationRepository.findByRfqIdOrderByInvitedAtAsc(rfq.getId());
        Set<Long> supplierIds = invitations.stream()
                .map(RfqInvitation::getSupplierOrgId)
                .collect(Collectors.toSet());
        Map<Long, Organization> suppliersById = supplierIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(supplierIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));

        List<RfqInvitationResponse> invitationResponses = invitations.stream()
                .map(inv -> {
                    Organization sup = suppliersById.get(inv.getSupplierOrgId());
                    return new RfqInvitationResponse(
                            inv.getId(),
                            inv.getSupplierOrgId(),
                            sup == null ? "—" : sup.getName(),
                            sup == null ? "" : sup.getTaxCode(),
                            sup == null ? null : sup.getCategories(),
                            inv.getStatus(),
                            inv.getInvitedAt(),
                            inv.getViewedAt()
                    );
                })
                .toList();

        List<AttachmentSummary> attachments = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.RFQ_DOC, rfq.getId())
                .stream()
                .map(Attachment::toSummary)
                .toList();

        Integer quotedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM quotations WHERE rfq_id = ?", Integer.class, rfq.getId());

        return new BuyerRfqDetailResponse(
                rfq.getId(), rfq.getCode(), rfq.getTitle(), rfq.getItemName(),
                rfq.getSpecifications(), rfq.getQuantity(), rfq.getUnit(),
                rfq.getDeliveryLocation(), rfq.getDeliveryDeadline(), rfq.getQuotationDeadline(),
                rfq.getTerms(), rfq.getTargetBudget(), rfq.isShowBudgetToSupplier(),
                rfq.getVisibility(), rfq.getStatus(), rfq.isDemoData(),
                invitationResponses, attachments, quotedCount == null ? 0 : quotedCount,
                rfq.getCreatedAt(), rfq.getUpdatedAt()
        );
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

    private void validateFutureDeadline(Instant deadline) {
        if (deadline == null || !deadline.isAfter(Instant.now())) {
            throw AppException.badRequest("INVALID_DEADLINE",
                    "Thời hạn nhận báo giá phải lớn hơn thời điểm hiện tại.");
        }
    }

    private List<Long> validateApprovedSuppliers(List<Long> rawIds) {
        Set<Long> uniqueIds = new LinkedHashSet<>(rawIds);
        if (uniqueIds.isEmpty()) {
            throw AppException.badRequest("INVALID_SUPPLIER", "Vui lòng chọn ít nhất 1 nhà cung cấp hợp lệ.");
        }
        Map<Long, Organization> found = organizationRepository.findAllById(uniqueIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));
        for (Long id : uniqueIds) {
            Organization org = found.get(id);
            if (org == null || org.getType() != OrganizationType.SUPPLIER
                    || org.getStatus() != OrganizationStatus.APPROVED) {
                throw AppException.badRequest("INVALID_SUPPLIER",
                        "Chỉ được mời các nhà cung cấp đã được Admin xác minh (id=" + id + ").");
            }
        }
        return new ArrayList<>(uniqueIds);
    }

    private int saveMissingInvitations(Long rfqId, List<Long> supplierIds) {
        Set<Long> existing = invitationRepository.findByRfqIdOrderByInvitedAtAsc(rfqId).stream()
                .map(RfqInvitation::getSupplierOrgId)
                .collect(Collectors.toSet());
        List<RfqInvitation> toSave = new ArrayList<>();
        for (Long supplierId : supplierIds) {
            if (!existing.contains(supplierId)) {
                toSave.add(new RfqInvitation(rfqId, supplierId));
            }
        }
        if (!toSave.isEmpty()) {
            invitationRepository.saveAll(toSave);
        }
        return toSave.size();
    }

    private Map<Long, Long> loadQuotedCountsForBuyer(Long buyerOrgId) {
        Map<Long, Long> counts = new HashMap<>();
        jdbcTemplate.query("""
                SELECT q.rfq_id, COUNT(*) AS cnt
                FROM quotations q
                JOIN rfqs r ON r.id = q.rfq_id
                WHERE r.buyer_org_id = ?
                GROUP BY q.rfq_id
                """, rs -> {
            counts.put(rs.getLong("rfq_id"), rs.getLong("cnt"));
        }, buyerOrgId);
        return counts;
    }

    private String generateUniqueCode() {
        int year = Year.now().getValue();
        for (int attempt = 0; attempt < 20; attempt++) {
            int suffix = 1000 + RANDOM.nextInt(9000);
            String candidate = "RFQ-" + year + "-" + suffix;
            if (!rfqRepository.existsByCode(candidate)) {
                return candidate;
            }
        }
        return "RFQ-" + year + "-" + System.currentTimeMillis() % 1_000_000;
    }

    private String normalizeQuery(String q) {
        if (q == null) {
            return null;
        }
        String trimmed = q.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean containsIgnoreCase(String value, String queryLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(queryLower);
    }
}
