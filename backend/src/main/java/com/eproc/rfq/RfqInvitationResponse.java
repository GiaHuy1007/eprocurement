package com.eproc.rfq;

import java.time.Instant;

public record RfqInvitationResponse(
        Long id,
        Long supplierOrgId,
        String supplierName,
        String taxCode,
        String categories,
        RfqInvitationStatus status,
        Instant invitedAt,
        Instant viewedAt
) {
}
