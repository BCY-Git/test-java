package com.linxuan.supplierapi.users;

import jakarta.validation.constraints.NotNull;

public record UpdateActiveRequest(@NotNull Boolean isActive) {
}
