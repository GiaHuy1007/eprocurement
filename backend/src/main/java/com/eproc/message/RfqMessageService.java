package com.eproc.message;

import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.common.AppException;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.rfq.Rfq;
import com.eproc.rfq.RfqInvitation;
import com.eproc.rfq.RfqInvitationRepository;
import com.eproc.rfq.RfqRepository;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RfqMessageService {

    private final RfqMessageRepository messageRepository;
    private final RfqRepository rfqRepository;
    private final RfqInvitationRepository invitationRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    public RfqMessageService(RfqMessageRepository messageRepository,
                             RfqRepository rfqRepository,
                             RfqInvitationRepository invitationRepository,
                             OrganizationRepository organizationRepository,
                             UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.rfqRepository = rfqRepository;
        this.invitationRepository = invitationRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
    }

    public List<BuyerMessageThreadSummaryResponse> listBuyerThreads(UserPrincipal principal, Long rfqId) {
        requireOwnRfq(principal.orgId(), rfqId);
        List<RfqInvitation> invitations = invitationRepository.findByRfqIdOrderByInvitedAtAsc(rfqId);
        if (invitations.isEmpty()) {
            return List.of();
        }

        Set<Long> supplierIds = invitations.stream()
                .map(RfqInvitation::getSupplierOrgId)
                .collect(Collectors.toSet());
        Map<Long, Organization> suppliersById = organizationRepository.findAllById(supplierIds).stream()
                .collect(Collectors.toMap(Organization::getId, o -> o));
        Map<Long, List<RfqMessage>> messagesBySupplier = messageRepository.findByRfqIdOrderByCreatedAtAsc(rfqId)
                .stream()
                .collect(Collectors.groupingBy(RfqMessage::getSupplierOrgId));

        return invitations.stream()
                .map(inv -> {
                    Organization sup = suppliersById.get(inv.getSupplierOrgId());
                    List<RfqMessage> thread = messagesBySupplier.getOrDefault(inv.getSupplierOrgId(), List.of());
                    RfqMessage last = thread.isEmpty() ? null : thread.get(thread.size() - 1);
                    return new BuyerMessageThreadSummaryResponse(
                            inv.getSupplierOrgId(),
                            sup == null ? "—" : sup.getName(),
                            sup == null ? "" : sup.getTaxCode(),
                            thread.size(),
                            last == null ? null : truncatePreview(last.getContent()),
                            last == null ? null : last.getCreatedAt()
                    );
                })
                .toList();
    }

    public List<RfqMessageResponse> listBuyerMessages(UserPrincipal principal, Long rfqId, Long supplierOrgId) {
        requireOwnRfq(principal.orgId(), rfqId);
        if (!invitationRepository.existsByRfqIdAndSupplierOrgId(rfqId, supplierOrgId)) {
            throw AppException.badRequest("SUPPLIER_NOT_INVITED",
                    "Nhà cung cấp này không nằm trong danh sách mời của RFQ.");
        }
        List<RfqMessage> messages = messageRepository
                .findByRfqIdAndSupplierOrgIdOrderByCreatedAtAsc(rfqId, supplierOrgId);
        return toMessageResponses(principal, messages);
    }

    @Transactional
    public RfqMessageResponse sendBuyerMessage(UserPrincipal principal, Long rfqId, BuyerSendMessageRequest req) {
        Rfq rfq = requireOwnRfq(principal.orgId(), rfqId);
        if (rfq.getStatus() == RfqStatus.DRAFT
                || rfq.getStatus() == RfqStatus.CANCELLED
                || rfq.getStatus() == RfqStatus.CLOSED) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Không thể gửi tin nhắn làm rõ khi RFQ đang ở trạng thái DRAFT, CLOSED hoặc CANCELLED.");
        }
        if (!invitationRepository.existsByRfqIdAndSupplierOrgId(rfqId, req.supplierOrgId())) {
            throw AppException.badRequest("SUPPLIER_NOT_INVITED",
                    "Nhà cung cấp này không nằm trong danh sách mời của RFQ.");
        }
        RfqMessage saved = messageRepository.save(new RfqMessage(
                rfqId, req.supplierOrgId(), principal.userId(), req.content().trim()));
        return toMessageResponses(principal, List.of(saved)).get(0);
    }

    public List<RfqMessageResponse> listSupplierMessages(UserPrincipal principal, Long rfqId) {
        requireSupplierInvitedAndVisible(principal.orgId(), rfqId);
        // Always scope strictly by principal.orgId() so suppliers can never inspect competitor threads.
        List<RfqMessage> messages = messageRepository
                .findByRfqIdAndSupplierOrgIdOrderByCreatedAtAsc(rfqId, principal.orgId());
        return toMessageResponses(principal, messages);
    }

    @Transactional
    public RfqMessageResponse sendSupplierMessage(UserPrincipal principal, Long rfqId,
                                                  SupplierSendMessageRequest req) {
        Rfq rfq = requireSupplierInvitedAndVisible(principal.orgId(), rfqId);
        if (rfq.getStatus() == RfqStatus.CANCELLED || rfq.getStatus() == RfqStatus.CLOSED) {
            throw AppException.badRequest("RFQ_INVALID_STATE",
                    "Không thể gửi tin nhắn làm rõ khi RFQ đã đóng hoặc đã hủy.");
        }
        RfqMessage saved = messageRepository.save(new RfqMessage(
                rfqId, principal.orgId(), principal.userId(), req.content().trim()));
        return toMessageResponses(principal, List.of(saved)).get(0);
    }

    private Rfq requireOwnRfq(Long buyerOrgId, Long rfqId) {
        Rfq rfq = rfqRepository.findById(rfqId)
                .orElseThrow(() -> AppException.notFound("RFQ_NOT_FOUND", "Không tìm thấy RFQ."));
        if (!rfq.getBuyerOrgId().equals(buyerOrgId)) {
            throw AppException.forbidden("ACCESS_DENIED",
                    "Bạn không có quyền truy cập tin nhắn RFQ của doanh nghiệp khác.");
        }
        return rfq;
    }

    private Rfq requireSupplierInvitedAndVisible(Long supplierOrgId, Long rfqId) {
        if (!invitationRepository.existsByRfqIdAndSupplierOrgId(rfqId, supplierOrgId)) {
            throw AppException.forbidden("RFQ_NOT_INVITED",
                    "Doanh nghiệp của bạn không được mời tham gia RFQ này.");
        }
        return rfqRepository.findById(rfqId)
                .filter(rfq -> rfq.getStatus() != RfqStatus.DRAFT)
                .orElseThrow(() -> AppException.forbidden("RFQ_NOT_INVITED",
                        "Doanh nghiệp của bạn không được mời tham gia RFQ này."));
    }

    private List<RfqMessageResponse> toMessageResponses(UserPrincipal principal, List<RfqMessage> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        Set<Long> senderIds = messages.stream().map(RfqMessage::getSenderUserId).collect(Collectors.toSet());
        Map<Long, User> usersById = userRepository.findAllById(senderIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        Set<Long> orgIds = usersById.values().stream()
                .map(User::getOrganizationId)
                .collect(Collectors.toSet());
        Map<Long, String> orgNamesById = orgIds.isEmpty()
                ? Map.of()
                : organizationRepository.findAllById(orgIds).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));

        return messages.stream()
                .map(m -> {
                    User sender = usersById.get(m.getSenderUserId());
                    String orgName = sender == null
                            ? "—"
                            : orgNamesById.getOrDefault(sender.getOrganizationId(), "—");
                    return new RfqMessageResponse(
                            m.getId(),
                            m.getRfqId(),
                            m.getSupplierOrgId(),
                            m.getSenderUserId(),
                            sender == null ? "—" : sender.getFullName(),
                            orgName,
                            sender == null ? "" : sender.getRole().name(),
                            m.getSenderUserId().equals(principal.userId()),
                            m.getContent(),
                            m.getCreatedAt()
                    );
                })
                .toList();
    }

    private String truncatePreview(String content) {
        if (content == null) {
            return null;
        }
        String singleLine = content.replaceAll("\\s+", " ").trim();
        return singleLine.length() > 80 ? singleLine.substring(0, 77) + "..." : singleLine;
    }
}
