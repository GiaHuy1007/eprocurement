package com.eproc.admin;

import jakarta.validation.constraints.Size;

public record SuspendOrganizationRequest(
        @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason
) {
}
