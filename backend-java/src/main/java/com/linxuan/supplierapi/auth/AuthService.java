package com.linxuan.supplierapi.auth;

import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.UserPrincipal;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Service
public class AuthService extends Db {
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecretKey key;

    public AuthService(JdbcTemplate jdbc, @Value("${app.jwt-secret}") String jwtSecret) {
        super(jdbc);
        var normalized = jwtSecret.length() >= 32 ? jwtSecret : (jwtSecret + "00000000000000000000000000000000").substring(0, 32);
        this.key = Keys.hmacShaKeyFor(normalized.getBytes(StandardCharsets.UTF_8));
    }

    public BCryptPasswordEncoder passwordEncoder() {
        return passwordEncoder;
    }

    public Map<String, Object> login(String username, String password) {
        var user = findByUsername(normalizeUsername(username));
        if (user == null || !passwordEncoder.matches(password, user.passwordHash())) {
            throw ApiException.unauthorized("账号或密码错误");
        }
        if (!user.active()) throw ApiException.unauthorized("账号已停用");
        return Map.of(
                "access_token", sign(user.username()),
                "token_type", "bearer",
                "user", com.linxuan.supplierapi.common.Formatters.user(user)
        );
    }

    public Map<String, Object> changePassword(UserPrincipal user, String oldPassword, String newPassword) {
        var dbUser = findById(user.id());
        if (dbUser == null || !passwordEncoder.matches(oldPassword, dbUser.passwordHash())) {
            throw ApiException.badRequest("原密码错误");
        }
        jdbc.update("UPDATE \"User\" SET \"passwordHash\"=? WHERE \"id\"=?", passwordEncoder.encode(newPassword), user.id());
        return Map.of("message", "密码已更新");
    }

    public UserPrincipal userFromToken(String token) {
        try {
            var username = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject();
            var user = findByUsername(username);
            if (user == null || !user.active()) throw ApiException.unauthorized("未登录");
            return user;
        } catch (ApiException error) {
            throw error;
        } catch (Exception error) {
            throw ApiException.unauthorized("登录已失效");
        }
    }

    public UserPrincipal findById(Integer id) {
        return one("SELECT * FROM \"User\" WHERE \"id\"=?", id).map(this::mapUser).orElse(null);
    }

    public UserPrincipal findByUsername(String username) {
        return one("SELECT * FROM \"User\" WHERE \"username\"=?", normalizeUsername(username)).map(this::mapUser).orElse(null);
    }

    public String normalizeUsername(String username) {
        return username == null ? null : username.trim();
    }

    private String sign(String username) {
        return Jwts.builder()
                .subject(username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 1000L * 60 * 60 * 24 * 7))
                .signWith(key)
                .compact();
    }

    private UserPrincipal mapUser(Map<String, Object> row) {
        return new UserPrincipal(
                intValue(row.get("id")),
                (String) row.get("username"),
                (String) row.get("passwordHash"),
                (String) row.get("role"),
                (String) row.get("displayName"),
                (String) row.get("email"),
                com.linxuan.supplierapi.common.Formatters.bool(row.get("isActive")),
                String.valueOf(row.get("createdAt"))
        );
    }
}
