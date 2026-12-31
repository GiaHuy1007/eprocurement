package com.eproc.po;

import jakarta.validation.constraints.NotNull;

public record UpdatePoStatusRequest(
        @NotNull(message = "Vui lòng chọn trạng thái đơn hàng.")
        PoStatus status
) {
}
