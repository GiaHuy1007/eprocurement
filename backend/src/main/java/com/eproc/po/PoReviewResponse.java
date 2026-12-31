package com.eproc.po;

import java.time.Instant;

public record PoReviewResponse(
        Long id,
        short rating,
        String comment,
        Instant createdAt
) {
}
