package com.linxuan.supplierapi.punishments;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PunishmentRequest(
        @NotNull Integer supplierId,
        @NotBlank String startDate,
        @NotBlank String endDate,
        String reason
) {
}
