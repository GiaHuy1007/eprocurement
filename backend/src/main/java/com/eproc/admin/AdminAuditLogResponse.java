package com.eproc.admin;

import java.time.Instant;

public record AdminAuditLogResponse(
        Long id,
        Long actorUserId,
        String actorEmail,
        Long actorOrgId,
        String actorOrgName,
        String actorRole,
        String action,
        String targetType,
        Long targetId,
        String metadataJson,
        String ipAddress,
        Instant createdAt
) {
}
