package com.linxuan.supplierapi.config;

import com.linxuan.supplierapi.auth.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SeedDataRunner implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final AuthService authService;
    private final String initAdminPassword;

    public SeedDataRunner(JdbcTemplate jdbc, AuthService authService, @Value("${app.init-admin-password}") String initAdminPassword) {
        this.jdbc = jdbc;
        this.authService = authService;
        this.initAdminPassword = initAdminPassword;
    }

    @Override
    public void run(String... args) {
        ensureSupplierActiveProjectCountColumn();

        upsertUser("admin", initAdminPassword, "super_admin", "超级管理员", "admin@example.com");
        upsertUser("dept_admin", "123456", "admin", "机关处管理员", "dept-admin@example.com");
        upsertUser("unit1", "123456", "user", "课程责任单位一", "unit1@example.com");

        jdbc.update("INSERT OR IGNORE INTO \"SystemConfig\"(\"key\",\"value\") VALUES('global_pointer','0')");
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM \"Supplier\" WHERE \"isDeleted\"=0", Integer.class);
        if (count != null && count == 0) {
            jdbc.update("INSERT INTO \"Supplier\"(\"name\",\"rank\",\"qualEquipment\",\"qualSystem\",\"activeProjectCount\",\"contactName\",\"contactPhone\",\"email\") VALUES(?,?,?,?,?,?,?,?)",
                    "A供应商", 1, true, true, 0, "张三", "13800000001", "supplier-a@example.com");
            jdbc.update("INSERT INTO \"Supplier\"(\"name\",\"rank\",\"qualEquipment\",\"qualSystem\",\"activeProjectCount\",\"contactName\",\"contactPhone\") VALUES(?,?,?,?,?,?,?)",
                    "B供应商", 2, true, true, 0, "李四", "13800000002");
            jdbc.update("INSERT INTO \"Supplier\"(\"name\",\"rank\",\"qualEquipment\",\"qualSystem\",\"activeProjectCount\",\"contactName\",\"contactPhone\") VALUES(?,?,?,?,?,?,?)",
                    "C供应商", 3, false, true, 0, "王五", "13800000003");
        }
    }

    private void ensureSupplierActiveProjectCountColumn() {
        var columns = jdbc.queryForList("PRAGMA table_info(\"Supplier\")").stream()
                .map(row -> String.valueOf(row.get("name")))
                .toList();
        if (!columns.contains("activeProjectCount")) {
            jdbc.update("ALTER TABLE \"Supplier\" ADD COLUMN \"activeProjectCount\" INTEGER NOT NULL DEFAULT 0");
        }
    }

    private void upsertUser(String username, String password, String role, String displayName, String email) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM \"User\" WHERE \"username\"=?", Integer.class, username);
        var passwordHash = authService.passwordEncoder().encode(password);
        if (count != null && count > 0) {
            jdbc.update("UPDATE \"User\" SET \"role\"=?, \"displayName\"=?, \"email\"=?, \"isActive\"=1 WHERE \"username\"=?",
                    role, displayName, email, username);
        } else {
            jdbc.update("INSERT INTO \"User\"(\"username\",\"passwordHash\",\"role\",\"displayName\",\"email\",\"isActive\") VALUES(?,?,?,?,?,1)",
                    username, passwordHash, role, displayName, email);
        }
    }
}
