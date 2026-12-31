package com.eproc.quotation;

import com.eproc.rfq.RfqInvitationStatus;
import com.eproc.rfq.RfqStatus;
import com.eproc.storage.AttachmentSummary;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SupplierRfqDetailResponse(
        Long rfqId,
        String code,
        String title,
        String itemName,
        String specifications,
        int quantity,
        String unit,
        String deliveryLocation,
        LocalDate deliveryDeadline,
        Instant quotationDeadline,
        String terms,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        BigDecimal targetBudget,
        boolean showBudgetToSupplier,
        RfqStatus rfqStatus,
        RfqInvitationStatus invitationStatus,
        boolean isDemoData,
        boolean canSubmitQuotation,
        String buyerOrgName,
        List<AttachmentSummary> rfqAttachments,
        SupplierQuotationResponse myQuotation,
        Instant invitedAt,
        Instant viewedAt
) {
}
