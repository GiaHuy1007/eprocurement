package com.eproc.organization;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import com.eproc.storage.Attachment;
import com.eproc.storage.AttachmentEntityType;
import com.eproc.storage.AttachmentRepository;
import com.eproc.storage.AttachmentSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SupplierDirectoryService {

    private final OrganizationRepository organizationRepository;
    private final SupplierReviewRepository reviewRepository;
    private final AttachmentRepository attachmentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AuditLogService auditLogService;

    public SupplierDirectoryService(OrganizationRepository organizationRepository,
                                    SupplierReviewRepository reviewRepository,
                                    AttachmentRepository attachmentRepository,
                                    JdbcTemplate jdbcTemplate,
                                    AuditLogService auditLogService) {
        this.organizationRepository = organizationRepository;
        this.reviewRepository = reviewRepository;
        this.attachmentRepository = attachmentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.auditLogService = auditLogService;
    }

    public SupplierProfileResponse getOwnSupplierProfile(UserPrincipal principal) {
        Organization org = requireSupplierOrg(principal.orgId());
        return toOwnProfileResponse(org);
    }

    @Transactional
    public SupplierProfileResponse updateOwnSupplierProfile(UserPrincipal principal,
                                                              UpdateSupplierProfileRequest req) {
        Organization org = requireSupplierOrg(principal.orgId());
        org.updateSupplierProfile(
                req.address().trim(),
                req.contactPerson().trim(),
                req.phone().trim(),
                req.categories().trim(),
                trimOrNull(req.productsServices()),
                trimOrNull(req.capabilities())
        );
        organizationRepository.save(org);
        auditLogService.log(AuditAction.SUPPLIER_PROFILE_UPDATED, "ORGANIZATION", org.getId(), Map.of(
                "categories", org.getCategories()
        ));
        return toOwnProfileResponse(org);
    }

    public List<BuyerSupplierSummaryResponse> listApprovedSuppliersForBuyer(
            UserPrincipal principal, String category, String q) {
        String catFilter = normalizeQuery(category);
        String textFilter = normalizeQuery(q);

        List<Organization> suppliers = organizationRepository
                .findByTypeAndStatusOrderByNameAsc(OrganizationType.SUPPLIER, OrganizationStatus.APPROVED)
                .stream()
                .filter(org -> catFilter == null || containsIgnoreCase(org.getCategories(), catFilter))
                .filter(org -> textFilter == null
                        || containsIgnoreCase(org.getName(), textFilter)
                        || containsIgnoreCase(org.getTaxCode(), textFilter)
                        || containsIgnoreCase(org.getCategories(), textFilter)
                        || containsIgnoreCase(org.getProductsServices(), textFilter)
                        || containsIgnoreCase(org.getCapabilities(), textFilter))
                .toList();

        if (suppliers.isEmpty()) {
            return List.of();
        }

        List<Long> supplierIds = suppliers.stream().map(Organization::getId).toList();
        Map<Long, List<SupplierReview>> reviewsBySupplier = reviewRepository.findBySupplierOrgIdIn(supplierIds)
                .stream()
                .collect(Collectors.groupingBy(SupplierReview::getSupplierOrgId));
        Map<Long, Long> certCounts = attachmentRepository
                .findByEntityTypeAndEntityIdInOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, supplierIds)
                .stream()
                .collect(Collectors.groupingBy(Attachment::getEntityId, Collectors.counting()));
        Map<Long, Long> myPoCounts = loadPoCountsForBuyer(principal.orgId());

        return suppliers.stream()
                .map(org -> {
                    List<SupplierReview> reviews = reviewsBySupplier.getOrDefault(org.getId(), List.of());
                    return new BuyerSupplierSummaryResponse(
                            org.getId(), org.getName(), org.getTaxCode(), org.getAddress(),
                            org.getContactPerson(), org.getEmail(), org.getPhone(),
                            org.getCategories(), org.getProductsServices(), org.getCapabilities(),
                            org.isDemoData(), computeAverageRating(reviews), reviews.size(),
                            myPoCounts.getOrDefault(org.getId(), 0L),
                            certCounts.getOrDefault(org.getId(), 0L).intValue()
                    );
                })
                .toList();
    }

    public List<String> listAvailableCategories() {
        Map<String, String> unique = new LinkedHashMap<>();
        List<Organization> suppliers = organizationRepository
                .findByTypeAndStatusOrderByNameAsc(OrganizationType.SUPPLIER, OrganizationStatus.APPROVED);
        for (Organization org : suppliers) {
            if (org.getCategories() == null) {
                continue;
            }
            for (String raw : org.getCategories().split(",")) {
                String token = raw.trim();
                if (!token.isEmpty()) {
                    unique.putIfAbsent(token.toLowerCase(Locale.ROOT), token);
                }
            }
        }
        return unique.values().stream()
                .sorted(Comparator.comparing(s -> s.toLowerCase(Locale.ROOT)))
                .toList();
    }

    public BuyerSupplierDetailResponse getApprovedSupplierDetailForBuyer(
            UserPrincipal principal, Long supplierOrgId) {
        Organization supplier = organizationRepository
                .findByIdAndTypeAndStatus(supplierOrgId, OrganizationType.SUPPLIER, OrganizationStatus.APPROVED)
                .orElseThrow(() -> AppException.notFound("SUPPLIER_NOT_FOUND", "Không tìm thấy nhà cung cấp đã xác minh."));

        String ownBuyerName = organizationRepository.findById(principal.orgId())
                .map(Organization::getName)
                .orElse("Doanh nghiệp của bạn");

        List<AttachmentSummary> certificates = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, supplierOrgId)
                .stream()
                .map(Attachment::toSummary)
                .toList();
        List<SupplierReview> rawReviews = reviewRepository.findBySupplierOrgIdOrderByCreatedAtDesc(supplierOrgId);
        List<SupplierReviewResponse> reviews = rawReviews.stream()
                .map(r -> {
                    boolean own = r.getBuyerOrgId().equals(principal.orgId());
                    // Never expose other Buyers' company names in shared supplier review history.
                    return new SupplierReviewResponse(
                            r.getId(), r.getRating(), r.getComment(),
                            own ? ownBuyerName : "Doanh nghiệp mua đã xác minh",
                            own, r.getCreatedAt()
                    );
                })
                .toList();
        long myPoCount = loadPoCountsForBuyer(principal.orgId()).getOrDefault(supplierOrgId, 0L);

        return new BuyerSupplierDetailResponse(
                supplier.getId(), supplier.getName(), supplier.getTaxCode(), supplier.getAddress(),
                supplier.getContactPerson(), supplier.getEmail(), supplier.getPhone(),
                supplier.getCategories(), supplier.getProductsServices(), supplier.getCapabilities(),
                supplier.isDemoData(), computeAverageRating(rawReviews), rawReviews.size(),
                myPoCount, certificates, reviews, supplier.getCreatedAt()
        );
    }

    private Organization requireSupplierOrg(Long orgId) {
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> AppException.notFound("ORG_NOT_FOUND", "Không tìm thấy doanh nghiệp."));
        if (org.getType() != OrganizationType.SUPPLIER) {
            throw AppException.forbidden("ACCESS_DENIED", "Tài khoản này không phải nhà cung cấp.");
        }
        return org;
    }

    private SupplierProfileResponse toOwnProfileResponse(Organization org) {
        List<AttachmentSummary> certificates = attachmentRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType.ORG_CERT, org.getId())
                .stream()
                .map(Attachment::toSummary)
                .toList();
        List<SupplierReview> reviews = reviewRepository.findBySupplierOrgIdOrderByCreatedAtDesc(org.getId());
        return new SupplierProfileResponse(
                org.getId(), org.getName(), org.getTaxCode(), org.getStatus(),
                org.getAddress(), org.getContactPerson(), org.getEmail(), org.getPhone(),
                org.getCategories(), org.getProductsServices(), org.getCapabilities(),
                certificates, computeAverageRating(reviews), reviews.size(),
                org.getCreatedAt(), org.getUpdatedAt()
        );
    }

    private Map<Long, Long> loadPoCountsForBuyer(Long buyerOrgId) {
        Map<Long, Long> counts = new HashMap<>();
        jdbcTemplate.query(
                "SELECT supplier_org_id, COUNT(*) AS cnt FROM purchase_orders WHERE buyer_org_id = ? GROUP BY supplier_org_id",
                rs -> {
                    counts.put(rs.getLong("supplier_org_id"), rs.getLong("cnt"));
                },
                buyerOrgId
        );
        return counts;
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
