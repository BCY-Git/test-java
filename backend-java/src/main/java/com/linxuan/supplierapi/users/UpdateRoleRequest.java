package com.linxuan.supplierapi.users;

import jakarta.validation.constraints.Pattern;

public record UpdateRoleRequest(@Pattern(regexp = "admin|user") String role) {
}
