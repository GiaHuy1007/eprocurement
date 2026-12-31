package com.eproc.organization;

import java.time.Instant;

public record SupplierReviewResponse(
        Long id,
        int rating,
        String comment,
        String reviewerLabel,
        boolean ownReview,
        Instant createdAt
) {
}
