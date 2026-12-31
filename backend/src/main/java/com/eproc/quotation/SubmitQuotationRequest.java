package com.eproc.quotation;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SubmitQuotationRequest(
        @NotNull(message = "Vui lòng nhập đơn giá.")
        @DecimalMin(value = "0.01", message = "Đơn giá phải lớn hơn 0.")
        @Digits(integer = 16, fraction = 2, message = "Đơn giá không hợp lệ (tối đa 2 số thập phân).")
        BigDecimal unitPrice,

        @NotNull(message = "Vui lòng nhập số lượng.")
        @Min(value = 1, message = "Số lượng phải lớn hơn 0.")
        Integer quantity,

        @NotNull(message = "Vui lòng nhập thời gian giao hàng (ngày).")
        @Min(value = 1, message = "Thời gian giao hàng phải ít nhất 1 ngày.")
        Integer deliveryDays,

        @NotBlank(message = "Vui lòng nhập điều khoản thanh toán.")
        @Size(max = 255, message = "Điều khoản thanh toán tối đa 255 ký tự.")
        String paymentTerms,

        @NotNull(message = "Vui lòng chọn ngày hiệu lực báo giá.")
        LocalDate validUntil,

        @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự.")
        String notes
) {
}
