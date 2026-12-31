package com.eproc.approval;

import jakarta.validation.constraints.Size;

public record ApproveApprovalRequest(
        @Size(max = 2000, message = "Ghi chú quyết định tối đa 2000 ký tự.")
        String decisionNote
) {
}
