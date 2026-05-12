package com.linxuan.supplierapi.notifications;

import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.Formatters;
import com.linxuan.supplierapi.common.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationsService extends Db {
    public NotificationsService(JdbcTemplate jdbc) {
        super(jdbc);
    }

    public Map<String, Object> list(UserPrincipal user) {
        var items = jdbc.queryForList("SELECT * FROM \"Notification\" WHERE \"userId\"=? ORDER BY \"createdAt\" DESC", user.id())
                .stream().map(this::read).toList();
        long unread = items.stream().filter(item -> !Boolean.TRUE.equals(item.get("is_read"))).count();
        return Map.of("unread_count", unread, "items", items);
    }

    public Map<String, Object> read(UserPrincipal user, Integer id) {
        if (one("SELECT \"id\" FROM \"Notification\" WHERE \"id\"=? AND \"userId\"=?", id, user.id()).isEmpty()) {
            throw ApiException.notFound("通知不存在");
        }
        jdbc.update("UPDATE \"Notification\" SET \"isRead\"=1 WHERE \"id\"=?", id);
        return Map.of("message", "已读");
    }

    public Map<String, Object> readAll(UserPrincipal user) {
        jdbc.update("UPDATE \"Notification\" SET \"isRead\"=1 WHERE \"userId\"=?", user.id());
        return Map.of("message", "全部已读");
    }

    public void notifyRoles(List<String> roles, String title, String content, Integer projectId) {
        var placeholders = String.join(",", roles.stream().map(role -> "?").toList());
        var args = new java.util.ArrayList<Object>(roles);
        args.add(true);
        var users = jdbc.queryForList("SELECT \"id\" FROM \"User\" WHERE \"role\" IN (" + placeholders + ") AND \"isActive\"=?", args.toArray());
        for (var user : users) {
            create(intValue(user.get("id")), title, content, projectId);
        }
    }

    public void create(Integer userId, String title, String content, Integer projectId) {
        jdbc.update("INSERT INTO \"Notification\"(\"userId\",\"title\",\"content\",\"projectId\",\"createdAt\") VALUES(?,?,?,?,?)",
                userId, title, content, projectId, Formatters.now());
    }

    private Map<String, Object> read(Map<String, Object> row) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(row.get("id")));
        map.put("title", row.get("title"));
        map.put("content", row.get("content"));
        map.put("is_read", Formatters.bool(row.get("isRead")));
        map.put("project_id", row.get("projectId"));
        map.put("created_at", row.get("createdAt"));
        return map;
    }
}
