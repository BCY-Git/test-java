package com.linxuan.supplierapi.projects;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateProjectRequest(
        @NotBlank @Size(max = 256) String name,
        String overview,
        @NotNull @DecimalMin("0.01") BigDecimal budgetWan,
        @Pattern(regexp = "装备类涉密|信息系统集成类涉密|公开") String secretLevel,
        @NotBlank @Size(max = 64) String managerName,
        @NotBlank @Size(max = 128) String contact
) {
}
