package com.eproc.rfq;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record InviteSuppliersRequest(
        @NotEmpty(message = "Vui lòng chọn ít nhất 1 nhà cung cấp.")
        List<@NotNull(message = "Mã nhà cung cấp không hợp lệ.") Long> supplierOrgIds
) {
}
