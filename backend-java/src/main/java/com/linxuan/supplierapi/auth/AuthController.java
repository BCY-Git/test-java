package com.linxuan.supplierapi.auth;

import com.linxuan.supplierapi.common.AuthContext;
import com.linxuan.supplierapi.common.Formatters;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username(), request.password());
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        return Formatters.user(AuthContext.current());
    }

    @PutMapping("/password")
    public Map<String, Object> password(@Valid @RequestBody PasswordRequest request) {
        return authService.changePassword(AuthContext.current(), request.oldPassword(), request.newPassword());
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record PasswordRequest(@NotBlank String oldPassword, @NotBlank @Size(min = 6) String newPassword) {
    }
}
