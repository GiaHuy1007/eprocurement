package com.eproc.message;

import java.time.Instant;

public record RfqMessageResponse(
        Long id,
        Long rfqId,
        Long supplierOrgId,
        Long senderUserId,
        String senderName,
        String senderOrgName,
        String senderRole,
        boolean ownMessage,
        String content,
        Instant createdAt
) {
}
