package com.eproc.po;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreatePoRequest(
        @Size(max = 500, message = "Địa điểm giao hàng tối đa 500 ký tự.")
        String deliveryLocation,

        LocalDate expectedDeliveryDate,

        @Size(max = 255, message = "Điều khoản thanh toán tối đa 255 ký tự.")
        String paymentTerms
) {
}
