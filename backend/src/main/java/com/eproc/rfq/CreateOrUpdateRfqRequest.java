package com.eproc.rfq;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record CreateOrUpdateRfqRequest(
        @NotBlank(message = "Vui lòng nhập tiêu đề yêu cầu.")
        @Size(max = 255)
        String title,

        @NotBlank(message = "Vui lòng nhập tên hàng hóa / dịch vụ.")
        @Size(max = 255)
        String itemName,

        String specifications,

        @NotNull(message = "Vui lòng nhập số lượng.")
        @Min(value = 1, message = "Số lượng phải lớn hơn 0.")
        Integer quantity,

        @NotBlank(message = "Vui lòng nhập đơn vị tính.")
        @Size(max = 50)
        String unit,

        @NotBlank(message = "Vui lòng nhập địa điểm giao hàng.")
        @Size(max = 500)
        String deliveryLocation,

        LocalDate deliveryDeadline,

        @NotNull(message = "Vui lòng chọn thời hạn nhận báo giá.")
        Instant quotationDeadline,

        String terms,

        @DecimalMin(value = "0.00", message = "Ngân sách nội bộ không được âm.")
        BigDecimal targetBudget,

        Boolean showBudgetToSupplier
) {
}
