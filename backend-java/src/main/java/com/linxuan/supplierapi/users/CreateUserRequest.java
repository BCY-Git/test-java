package com.linxuan.supplierapi.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank String username,
        @NotBlank @Size(min = 6) String password,
        @Pattern(regexp = "admin|user") String role,
        String displayName,
        String email,
        Boolean isActive
) {
}
