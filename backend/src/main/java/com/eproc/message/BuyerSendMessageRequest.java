package com.eproc.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BuyerSendMessageRequest(
        @NotNull(message = "Vui lòng chọn nhà cung cấp.")
        Long supplierOrgId,

        @NotBlank(message = "Vui lòng nhập nội dung tin nhắn.")
        @Size(max = 2000, message = "Tin nhắn tối đa 2000 ký tự.")
        String content
) {
}
