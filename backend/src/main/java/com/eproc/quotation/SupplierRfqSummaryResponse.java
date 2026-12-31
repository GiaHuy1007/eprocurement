package com.eproc.quotation;

import com.eproc.rfq.RfqInvitationStatus;
import com.eproc.rfq.RfqStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SupplierRfqSummaryResponse(
        Long rfqId,
        String code,
        String title,
        String itemName,
        int quantity,
        String unit,
        String deliveryLocation,
        LocalDate deliveryDeadline,
        Instant quotationDeadline,
        RfqStatus rfqStatus,
        RfqInvitationStatus invitationStatus,
        QuotationStatus quotationStatus,
        BigDecimal myTotalPrice,
        boolean isDemoData,
        Instant invitedAt,
        Instant viewedAt
) {
}
