package com.linxuan.supplierapi.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Formatters {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Formatters() {
    }

    public static String now() {
        return LocalDateTime.now().format(DATE_TIME);
    }

    public static String today() {
        return LocalDate.now().toString();
    }

    public static Map<String, Object> user(UserPrincipal item) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", item.id());
        map.put("username", item.username());
        map.put("role", item.role());
        map.put("display_name", item.displayName());
        map.put("email", item.email());
        map.put("is_active", item.active());
        map.put("created_at", item.createdAt());
        return map;
    }

    public static BigDecimal decimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal decimal) return decimal;
        return new BigDecimal(value.toString());
    }

    public static boolean bool(Object value) {
        if (value instanceof Boolean bool) return bool;
        if (value instanceof Number number) return number.intValue() != 0;
        return Boolean.parseBoolean(String.valueOf(value));
    }
}
