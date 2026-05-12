package com.linxuan.supplierapi.common;

public record UserPrincipal(
        Integer id,
        String username,
        String passwordHash,
        String role,
        String displayName,
        String email,
        boolean active,
        String createdAt
) {
}
