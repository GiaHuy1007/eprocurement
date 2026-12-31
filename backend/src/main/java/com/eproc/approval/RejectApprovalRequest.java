package com.eproc.approval;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectApprovalRequest(
        @NotBlank(message = "Vui lòng nhập lý do từ chối phê duyệt.")
        @Size(max = 2000, message = "Lý do từ chối tối đa 2000 ký tự.")
        String decisionNote
) {
}
