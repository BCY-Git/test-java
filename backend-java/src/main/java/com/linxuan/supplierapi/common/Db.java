package com.linxuan.supplierapi.common;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class Db {
    protected final JdbcTemplate jdbc;

    public Db(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    protected Optional<Map<String, Object>> one(String sql, Object... args) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    protected int intValue(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    protected Long longValue(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
