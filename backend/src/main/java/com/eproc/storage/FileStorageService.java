package com.eproc.storage;

import com.eproc.audit.AuditAction;
import com.eproc.audit.AuditLogService;
import com.eproc.common.AppException;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.OrganizationType;
import com.eproc.po.PurchaseOrderRepository;
import com.eproc.quotation.Quotation;
import com.eproc.quotation.QuotationRepository;
import com.eproc.quotation.QuotationStatus;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqInvitationRepository;
import com.eproc.rfq.RfqRepository;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> CERT_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");
    private static final Set<String> DOC_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg", ".xlsx");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/octet-stream"
    );

    private final Path uploadRoot;
    private final AttachmentRepository attachmentRepository;
    private final OrganizationRepository organizationRepository;
    private final RfqRepository rfqRepository;
    private final RfqInvitationRepository rfqInvitationRepository;
    private final QuotationRepository quotationRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final AuditLogService auditLogService;

    public FileStorageService(@Value("${app.storage.upload-dir:./uploads}") String uploadDir,
                              AttachmentRepository attachmentRepository,
                              OrganizationRepository organizationRepository,
                              RfqRepository rfqRepository,
                              RfqInvitationRepository rfqInvitationRepository,
                              QuotationRepository quotationRepository,
                              PurchaseOrderRepository purchaseOrderRepository,
                              AuditLogService auditLogService) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.attachmentRepository = attachmentRepository;
        this.organizationRepository = organizationRepository;
        this.rfqRepository = rfqRepository;
        this.rfqInvitationRepository = rfqInvitationRepository;
        this.quotationRepository = quotationRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.auditLogService = auditLogService;
    }

    public AttachmentSummary upload(UserPrincipal principal, AttachmentEntityType entityType,
                                    Long entityId, MultipartFile file) {
        if (entityId == null || entityType == null) {
            throw AppException.badRequest("INVALID_UPLOAD_PARAMS", "Thiếu thông tin loại tài liệu hoặc mã đối tượng.");
        }
        authorizeUpload(principal, entityType, entityId);

        if (file == null || file.isEmpty()) {
            throw AppException.badRequest("EMPTY_FILE", "Vui lòng chọn tệp để tải lên.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw AppException.badRequest("FILE_TOO_LARGE", "Dung lượng tệp vượt quá giới hạn cho phép (tối đa 5MB).");
        }

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String extension = extractExtension(originalFilename);
        Set<String> allowedExtensions = entityType == AttachmentEntityType.ORG_CERT ? CERT_EXTENSIONS : DOC_EXTENSIONS;
        if (!allowedExtensions.contains(extension)) {
            throw AppException.badRequest("INVALID_FILE_TYPE",
                    entityType == AttachmentEntityType.ORG_CERT
                            ? "Hồ sơ chứng nhận chỉ chấp nhận định dạng PDF, PNG hoặc JPG."
                            : "Định dạng tệp không được hỗ trợ.");
        }

        String contentType = file.getContentType() == null
                ? "application/octet-stream"
                : file.getContentType().toLowerCase(Locale.ROOT).trim();
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw AppException.badRequest("INVALID_FILE_TYPE", "Loại nội dung tệp (MIME) không hợp lệ.");
        }

        String storageKey = UUID.randomUUID() + extension;
        Path target = resolveSafePath(storageKey);
        try {
            Files.createDirectories(uploadRoot);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể lưu tệp đính kèm.", ex);
        }

        Attachment saved = attachmentRepository.save(new Attachment(
                principal.orgId(), entityType, entityId, originalFilename,
                storageKey, contentType, file.getSize(), principal.userId()
        ));
        return saved.toSummary();
    }

    public DownloadedFile loadForDownload(UserPrincipal principal, Long fileId) {
        Attachment attachment = attachmentRepository.findById(fileId)
                .orElseThrow(() -> AppException.notFound("FILE_NOT_FOUND", "Không tìm thấy tệp đính kèm."));
        authorizeDownload(principal, attachment);

        Path target = resolveSafePath(attachment.getStorageKey());
        Resource resource;
        try {
            resource = new UrlResource(target.toUri());
        } catch (MalformedURLException ex) {
            throw AppException.notFound("FILE_NOT_FOUND", "Không tìm thấy tệp đính kèm.");
        }
        if (!resource.exists() || !resource.isReadable()) {
            throw AppException.notFound("FILE_NOT_FOUND", "Tệp đính kèm không còn tồn tại trên hệ thống.");
        }

        auditLogService.log(AuditAction.DOCUMENT_DOWNLOADED, attachment.getEntityType().name(), attachment.getId(), Map.of(
                "attachmentId", attachment.getId(),
                "entityType", attachment.getEntityType().name(),
                "originalFilename", attachment.getOriginalFilename()
        ));
        return new DownloadedFile(attachment, resource);
    }

    private void authorizeUpload(UserPrincipal principal, AttachmentEntityType entityType, Long entityId) {
        if (!principal.isApprovedOrganization()) {
            if (entityType == AttachmentEntityType.ORG_CERT
                    && principal.isSupplier()
                    && entityId.equals(principal.orgId())) {
                return;
            }
            throw AppException.forbidden("ORG_NOT_VERIFIED",
                    "Doanh nghiệp chưa được xác minh; chỉ được tải lên hồ sơ chứng nhận của chính mình.");
        }
        if (entityType == AttachmentEntityType.ORG_CERT
                && !principal.isAdmin()
                && !entityId.equals(principal.orgId())) {
            throw AppException.forbidden("ACCESS_DENIED", "Bạn không có quyền tải tài liệu cho doanh nghiệp khác.");
        }
        if (entityType == AttachmentEntityType.RFQ_DOC
                && (!principal.isBuyer()
                || rfqRepository.findByIdAndBuyerOrgId(entityId, principal.orgId()).isEmpty())) {
            throw AppException.forbidden("ACCESS_DENIED", "Bạn không có quyền đính kèm tài liệu vào RFQ này.");
        }
        if (entityType == AttachmentEntityType.QUOTATION_DOC) {
            if (!principal.isSupplier()) {
                throw AppException.forbidden("ACCESS_DENIED", "Bạn không có quyền đính kèm tài liệu vào báo giá này.");
            }
            // Check ownership first so non-owners always receive 403 without leaking status or deadline.
            Quotation quotation = quotationRepository.findByIdAndSupplierOrgId(entityId, principal.orgId())
                    .orElseThrow(() -> AppException.forbidden("ACCESS_DENIED",
                            "Bạn không có quyền đính kèm tài liệu vào báo giá này."));
            if (quotation.getStatus() != QuotationStatus.SUBMITTED) {
                throw AppException.badRequest("QUOTATION_LOCKED",
                        "Báo giá đang được xem xét hoặc đã chốt kết quả, không thể tải thêm tệp.");
            }
            Rfq rfq = rfqRepository.findById(quotation.getRfqId())
                    .orElseThrow(() -> AppException.forbidden("ACCESS_DENIED",
                            "Bạn không có quyền đính kèm tài liệu vào báo giá này."));
            if (rfq.getStatus() != RfqStatus.OPEN) {
                throw AppException.badRequest("RFQ_NOT_OPEN", "RFQ này không còn mở nhận báo giá.");
            }
            if (!Instant.now().isBefore(rfq.getQuotationDeadline())) {
                throw AppException.badRequest("RFQ_DEADLINE_PASSED",
                        "Đã hết thời hạn nộp báo giá cho RFQ này.");
            }
        }
        if (entityType == AttachmentEntityType.PO_DOC
                && (!principal.isBuyer()
                || purchaseOrderRepository.findByIdAndBuyerOrgId(entityId, principal.orgId()).isEmpty())) {
            throw AppException.forbidden("ACCESS_DENIED", "Bạn không có quyền đính kèm tài liệu vào PO này.");
        }
    }

    private void authorizeDownload(UserPrincipal principal, Attachment attachment) {
        if (principal.isAdmin()) {
            return;
        }
        boolean isOwnOrg = attachment.getOwnerOrgId().equals(principal.orgId());
        if (!principal.isApprovedOrganization()) {
            if (attachment.getEntityType() == AttachmentEntityType.ORG_CERT && isOwnOrg) {
                return;
            }
            throw AppException.forbidden("ORG_NOT_VERIFIED",
                    "Doanh nghiệp chưa được xác minh; không thể tải tài liệu này.");
        }
        if (isOwnOrg) {
            return;
        }
        // Approved Buyers may inspect ORG_CERT of approved Suppliers; Phase 2 extends RFQ/quote docs.
        if (principal.isBuyer()
                && attachment.getEntityType() == AttachmentEntityType.ORG_CERT
                && organizationRepository.existsByIdAndTypeAndStatus(
                        attachment.getOwnerOrgId(), OrganizationType.SUPPLIER, OrganizationStatus.APPROVED)) {
            return;
        }
        if (principal.isSupplier()
                && attachment.getEntityType() == AttachmentEntityType.RFQ_DOC
                && rfqInvitationRepository.existsByRfqIdAndSupplierOrgId(
                        attachment.getEntityId(), principal.orgId())
                && rfqRepository.findById(attachment.getEntityId())
                        .filter(r -> r.getStatus() != RfqStatus.DRAFT)
                        .isPresent()) {
            return;
        }
        if (principal.isBuyer()
                && attachment.getEntityType() == AttachmentEntityType.QUOTATION_DOC
                && quotationRepository.findById(attachment.getEntityId())
                        .flatMap(q -> rfqRepository.findByIdAndBuyerOrgId(q.getRfqId(), principal.orgId()))
                        .isPresent()) {
            return;
        }
        if (principal.isSupplier()
                && attachment.getEntityType() == AttachmentEntityType.PO_DOC
                && purchaseOrderRepository.findByIdAndSupplierOrgId(
                        attachment.getEntityId(), principal.orgId()).isPresent()) {
            return;
        }
        throw AppException.forbidden("ACCESS_DENIED", "Bạn không có quyền tải tệp của doanh nghiệp khác.");
    }

    private Path resolveSafePath(String storageKey) {
        Path resolved = uploadRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(uploadRoot)) {
            throw AppException.badRequest("INVALID_FILE_PATH", "Đường dẫn tệp không hợp lệ.");
        }
        return resolved;
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "file";
        }
        String base = Paths.get(raw.replace('\\', '/')).getFileName().toString();
        String cleaned = base.replaceAll("[\\r\\n\"]", "_").trim();
        if (cleaned.isEmpty()) {
            return "file";
        }
        return cleaned.length() > 255 ? cleaned.substring(0, 255) : cleaned;
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot).toLowerCase(Locale.ROOT) : "";
    }

    public record DownloadedFile(Attachment attachment, Resource resource) {
    }
}
