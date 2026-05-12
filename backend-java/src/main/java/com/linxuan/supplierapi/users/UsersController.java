package com.linxuan.supplierapi.users;

import com.linxuan.supplierapi.common.AuthContext;
import com.linxuan.supplierapi.common.RequireRoles;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
@RequireRoles("super_admin")
public class UsersController {
    private final UsersService usersService;

    public UsersController(UsersService usersService) {
        this.usersService = usersService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return usersService.list();
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody CreateUserRequest request) {
        return usersService.create(request);
    }

    @PutMapping("/{id}/role")
    public Map<String, Object> updateRole(@PathVariable Integer id, @Valid @RequestBody UpdateRoleRequest request) {
        return usersService.updateRole(AuthContext.current(), id, request);
    }

    @PatchMapping("/{id}/active")
    public Map<String, Object> updateActive(@PathVariable Integer id, @Valid @RequestBody UpdateActiveRequest request) {
        return usersService.updateActive(AuthContext.current(), id, request);
    }
}
