package com.linxuan.supplierapi.suppliers;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SupplierRequest(
        @NotBlank String name,
        @NotNull @Min(1) Integer rank,
        @NotNull Boolean qualEquipment,
        @NotNull Boolean qualSystem,
        @NotNull @Min(0) Integer activeProjectCount,
        String contactName,
        String contactPhone,
        String email
) {
}
