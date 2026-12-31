package com.eproc.quotation;

import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.SupplierReview;
import com.eproc.organization.SupplierReviewRepository;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqRepository;
import com.eproc.security.UserPrincipal;
import com.eproc.storage.Attachment;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class BuyerQuotationService {

    private final RfqRepository rfqRepository;
    private final QuotationRepository quotationRepository;
    private final OrganizationRepository organizationRepository;
    private final SupplierReviewRepository reviewRepository;
    private final AttachmentRepository attachmentRepository;
    private final SimulatedAiScorer simulatedAiScorer;

    public BuyerQuotationService(RfqRepository rfqRepository,
                                 QuotationRepository quotationRepository,
                                 OrganizationRepository organizationRepository,
                                 SupplierReviewRepository reviewRepository,
                                 AttachmentRepository attachmentRepository,
                                 SimulatedAiScorer simulatedAiScorer) {
        this.rfqRepository = rfqRepository;
        this.quotationRepository = quotationRepository;
        this.organizationRepository = organizationRepository;
        this.reviewRepository = reviewRepository;
        this.attachmentRepository = attachmentRepository;
        this.simulatedAiScorer = simulatedAiScorer;
    }

    public BuyerQuotationComparisonResponse getQuotationComparison(UserPrincipal principal, Long rfqId) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        List<Quotation> quotes = quotationRepository.findByRfqIdOrderByTotalPriceAsc(rfqId);
        if (quotes.isEmpty()) {
            return new BuyerQuotationComparisonResponse(
                    rfq.getId(), rfq.getCode(), rfq.getTitle(),
                    rfq.getQuantity(), rfq.getUnit(), rfq.getTargetBudget(),
                    rfq.getStatus(), List.of()
            );
        }

        Set<Long> supplierIds = quotes.stream().map(Quotation::getSupplierOrgId).collect(Collectors.toSet());
        Map<Long, Organization> suppliersById = organizationRepository.findAllById(supplierIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));
        Map<Long, List<SupplierReview>> reviewsBySupplier = reviewRepository.findBySupplierOrgIdIn(supplierIds)
                .stream()
                .collect(Collectors.groupingBy(SupplierReview::getSupplierOrgId));
        List<Long> quoteIds = quotes.stream().map(Quotation::getId).toList();
        Map<Long, List<AttachmentSummary>> docsByQuoteId = attachmentRepository
                .findByEntityTypeAndEntityIdInOrderByCreatedAtDesc(AttachmentEntityType.QUOTATION_DOC, quoteIds)
                .stream()
                .collect(Collectors.groupingBy(
                        Attachment::getEntityId,
                        Collectors.mapping(Attachment::toSummary, Collectors.toList())
                ));

        BigDecimal targetBudget = rfq.getTargetBudget();
        List<BuyerQuotationItemResponse> items = quotes.stream()
                .map(q -> {
                    Organization sup = suppliersById.get(q.getSupplierOrgId());
                    List<SupplierReview> reviews = reviewsBySupplier.getOrDefault(q.getSupplierOrgId(), List.of());
                    Boolean withinBudget = targetBudget == null
                            ? null
                            : q.getTotalPrice().compareTo(targetBudget) <= 0;
                    return new BuyerQuotationItemResponse(
                            q.getId(),
                            q.getSupplierOrgId(),
                            sup == null ? "—" : sup.getName(),
                            sup == null ? "" : sup.getTaxCode(),
                            q.getUnitPrice(),
                            q.getQuantity(),
                            q.getTotalPrice(),
                            q.getDeliveryDays(),
                            q.getPaymentTerms(),
                            q.getValidUntil(),
                            q.getNotes(),
                            q.getStatus(),
                            computeAverageRating(reviews),
                            reviews.size(),
                            withinBudget,
                            docsByQuoteId.getOrDefault(q.getId(), List.of()),
                            q.getSubmittedAt(),
                            q.getUpdatedAt()
                    );
                })
                .toList();

        return new BuyerQuotationComparisonResponse(
                rfq.getId(), rfq.getCode(), rfq.getTitle(),
                rfq.getQuantity(), rfq.getUnit(), targetBudget,
                rfq.getStatus(), items
        );
    }

    public AiEvaluationResponse evaluateQuotationsWithSimulatedAi(UserPrincipal principal, Long rfqId) {
        BuyerQuotationComparisonResponse comparison = getQuotationComparison(principal, rfqId);
        List<SimulatedAiScorer.ScorerInput> inputs = comparison.quotations().stream()
                .map(q -> new SimulatedAiScorer.ScorerInput(
                        q.id(),
                        q.supplierOrgId(),
                        q.supplierName(),
                        q.unitPrice(),
                        q.totalPrice(),
                        q.deliveryDays(),
                        q.paymentTerms(),
                        q.averageRating(),
                        q.reviewCount()
                ))
                .toList();
        return simulatedAiScorer.evaluate(rfqId, comparison.targetBudget(), inputs);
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

    private Double computeAverageRating(List<SupplierReview> reviews) {
        if (reviews.isEmpty()) {
            return null;
        }
        double sum = 0;
        for (SupplierReview r : reviews) {
            sum += r.getRating();
        }
        return Math.round((sum / reviews.size()) * 10.0) / 10.0;
    }
}
