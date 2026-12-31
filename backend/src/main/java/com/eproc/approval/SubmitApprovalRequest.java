package com.eproc.approval;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitApprovalRequest(
        @NotNull(message = "Vui lòng chọn báo giá cần trình duyệt.")
        Long quotationId,

        @Size(max = 2000, message = "Lý do đề xuất tối đa 2000 ký tự.")
        String justification
) {
}
