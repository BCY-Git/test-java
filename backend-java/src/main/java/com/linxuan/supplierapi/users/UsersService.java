package com.linxuan.supplierapi.users;

import com.linxuan.supplierapi.auth.AuthService;
import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.Formatters;
import com.linxuan.supplierapi.common.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class UsersService extends Db {
    private final AuthService authService;

    public UsersService(JdbcTemplate jdbc, AuthService authService) {
        super(jdbc);
        this.authService = authService;
    }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList("SELECT * FROM \"User\" ORDER BY \"createdAt\" DESC")
                .stream().map(row -> Formatters.user(authService.findById(intValue(row.get("id"))))).toList();
    }

    public Map<String, Object> create(CreateUserRequest request) {
        var username = authService.normalizeUsername(request.username());
        if (username == null || username.isBlank()) throw ApiException.badRequest("账号不能为空");
        if (authService.findByUsername(username) != null) throw ApiException.badRequest("账号已存在");
        jdbc.update("""
                        INSERT INTO "User"("username","passwordHash","role","displayName","email","isActive")
                        VALUES(?,?,?,?,?,?)
                        """,
                username, authService.passwordEncoder().encode(request.password()), request.role(),
                request.displayName(), request.email(), request.isActive() == null || request.isActive());
        return Formatters.user(authService.findByUsername(username));
    }

    public Map<String, Object> updateRole(UserPrincipal currentUser, Integer id, UpdateRoleRequest request) {
        var user = authService.findById(id);
        if (user == null) throw ApiException.notFound("用户不存在");
        if ("super_admin".equals(user.role())) throw ApiException.badRequest("不可修改超级管理员角色");
        if ("super_admin".equals(request.role())) throw ApiException.badRequest("超级管理员系统唯一，不可通过页面新增或升级");
        jdbc.update("UPDATE \"User\" SET \"role\"=? WHERE \"id\"=?", request.role(), id);
        return Formatters.user(authService.findById(id));
    }

    public Map<String, Object> updateActive(UserPrincipal currentUser, Integer id, UpdateActiveRequest request) {
        if (currentUser.id().equals(id) && !request.isActive()) throw ApiException.badRequest("不可停用当前登录账号");
        var user = authService.findById(id);
        if (user == null) throw ApiException.notFound("用户不存在");
        if ("super_admin".equals(user.role())) throw ApiException.badRequest("不可停用超级管理员账号");
        jdbc.update("UPDATE \"User\" SET \"isActive\"=? WHERE \"id\"=?", request.isActive(), id);
        return Formatters.user(authService.findById(id));
    }
}
