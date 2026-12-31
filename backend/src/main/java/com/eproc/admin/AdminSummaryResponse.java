package com.eproc.admin;

public record AdminSummaryResponse(
        long pendingOrganizations,
        long approvedOrganizations,
        long rejectedOrganizations,
        long suspendedOrganizations,
        long activeUsers,
        long lockedUsers
) {
}
