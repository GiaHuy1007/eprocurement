package com.eproc.po;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitSupplierReviewRequest(
        @NotNull(message = "Vui lòng chọn số sao đánh giá.")
        @Min(value = 1, message = "Điểm đánh giá từ 1 đến 5.")
        @Max(value = 5, message = "Điểm đánh giá từ 1 đến 5.")
        Integer rating,

        @Size(max = 2000, message = "Nhận xét tối đa 2000 ký tự.")
        String comment
) {
}
