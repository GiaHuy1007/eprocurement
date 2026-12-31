package com.eproc.dashboard;

public record StatusCountPoint(
        String status,
        String label,
        long count
) {
}
