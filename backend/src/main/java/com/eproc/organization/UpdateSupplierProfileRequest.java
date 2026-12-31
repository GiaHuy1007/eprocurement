package com.eproc.organization;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateSupplierProfileRequest(
        @NotBlank(message = "Vui lòng nhập địa chỉ doanh nghiệp.")
        @Size(max = 500)
        String address,

        @NotBlank(message = "Vui lòng nhập người liên hệ.")
        @Size(max = 150)
        String contactPerson,

        @NotBlank(message = "Vui lòng nhập số điện thoại.")
        @Size(max = 30)
        String phone,

        @NotBlank(message = "Vui lòng nhập nhóm hàng cung cấp.")
        String categories,

        String productsServices,

        String capabilities
) {
}
