package com.eproc.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierSendMessageRequest(
        @NotBlank(message = "Vui lòng nhập nội dung tin nhắn.")
        @Size(max = 2000, message = "Tin nhắn tối đa 2000 ký tự.")
        String content
) {
}
