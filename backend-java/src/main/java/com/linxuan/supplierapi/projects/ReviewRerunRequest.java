package com.linxuan.supplierapi.projects;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReviewRerunRequest(
        @Pattern(regexp = "approved|rejected") String status,
        @Size(max = 500) String comment
) {
}
