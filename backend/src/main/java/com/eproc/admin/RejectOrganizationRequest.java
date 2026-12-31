package com.eproc.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectOrganizationRequest(
        @NotBlank(message = "Vui lòng nhập lý do từ chối.")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason
) {
}
