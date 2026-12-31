package com.eproc.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterSupplierRequest(
        @NotBlank(message = "Vui lòng nhập tên doanh nghiệp.")
        @Size(max = 255)
        String companyName,

        @NotBlank(message = "Vui lòng nhập mã số thuế.")
        @Size(max = 50)
        String taxCode,

        @NotBlank(message = "Vui lòng nhập địa chỉ doanh nghiệp.")
        @Size(max = 500)
        String address,

        @NotBlank(message = "Vui lòng nhập tên người liên hệ.")
        @Size(max = 150)
        String contactPerson,

        @NotBlank(message = "Vui lòng nhập email công ty.")
        @Email(message = "Email công ty không hợp lệ.")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Vui lòng nhập số điện thoại.")
        @Size(max = 30)
        String phone,

        @NotBlank(message = "Vui lòng nhập mật khẩu.")
        @Size(min = 8, max = 100, message = "Mật khẩu phải từ 8 đến 100 ký tự.")
        String password,

        @NotBlank(message = "Vui lòng nhập nhóm hàng cung cấp.")
        String categories,

        String productsServices,

        String capabilities
) {
}
