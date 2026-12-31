package com.eproc.storage;

import java.time.Instant;

public record AttachmentSummary(
        Long id,
        AttachmentEntityType entityType,
        Long entityId,
        String originalFilename,
        String contentType,
        long sizeBytes,
        Instant createdAt
) {
}
