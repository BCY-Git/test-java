package com.linxuan.supplierapi.punishments;

import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.Formatters;
import com.linxuan.supplierapi.common.UserPrincipal;
import com.linxuan.supplierapi.notifications.NotificationsService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PunishmentsService extends Db {
    private final NotificationsService notificationsService;

    public PunishmentsService(JdbcTemplate jdbc, NotificationsService notificationsService) {
        super(jdbc);
        this.notificationsService = notificationsService;
    }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList("""
                SELECT p.*, s."name" AS supplierName FROM "Punishment" p
                LEFT JOIN "Supplier" s ON s."id"=p."supplierId"
                ORDER BY p."createdAt" DESC
                """).stream().map(this::read).toList();
    }

    @Transactional
    public Map<String, Object> create(UserPrincipal user, PunishmentRequest request) {
        validate(request);
        var supplier = supplier(request.supplierId());
        jdbc.update("""
                        INSERT INTO "Punishment"("supplierId","startDate","endDate","reason","createdBy","createdAt")
                        VALUES(?,?,?,?,?,?)
                        """,
                request.supplierId(), request.startDate(), request.endDate(), request.reason(), user.id(), Formatters.now());
        var id = jdbc.queryForObject("SELECT last_insert_rowid()", Integer.class);
        notificationsService.notifyRoles(List.of("user", "admin"), "供应商处罚通知", buildPunishNotice(supplier, request), null);
        return get(id);
    }

    public Map<String, Object> update(Integer id, PunishmentRequest request) {
        ensureExists(id);
        validate(request);
        supplier(request.supplierId());
        jdbc.update("UPDATE \"Punishment\" SET \"supplierId\"=?, \"startDate\"=?, \"endDate\"=?, \"reason\"=? WHERE \"id\"=?",
                request.supplierId(), request.startDate(), request.endDate(), request.reason(), id);
        return get(id);
    }

    @Transactional
    public Map<String, Object> lift(UserPrincipal user, Integer id) {
        var current = getRaw(id);
        if (!"active".equals(status(current))) throw ApiException.badRequest("只能解除进行中的处罚");
        var today = Formatters.today();
        var endDate = LocalDate.parse(today).minusDays(1).toString();
        var reason = current.get("reason") == null || String.valueOf(current.get("reason")).isBlank()
                ? "解除说明：由" + user.username() + "解除处罚"
                : current.get("reason") + "\n解除说明：由" + user.username() + "解除处罚";
        jdbc.update("UPDATE \"Punishment\" SET \"endDate\"=?, \"reason\"=? WHERE \"id\"=?", endDate, reason, id);
        notificationsService.notifyRoles(List.of("user", "admin"), "供应商解除处罚通知", buildLiftNotice(getRaw(id), today), null);
        return get(id);
    }

    public Map<String, Object> delete(Integer id) {
        ensureExists(id);
        jdbc.update("DELETE FROM \"Punishment\" WHERE \"id\"=?", id);
        return Map.of("message", "处罚记录已删除");
    }

    public boolean activeForSupplier(Integer supplierId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM "Punishment" WHERE "supplierId"=? AND "startDate"<=? AND "endDate">=?
                """, Integer.class, supplierId, Formatters.today(), Formatters.today());
        return count != null && count > 0;
    }

    private void validate(PunishmentRequest request) {
        if (LocalDate.parse(request.endDate()).isBefore(LocalDate.parse(request.startDate()))) {
            throw ApiException.badRequest("处罚结束日期不能早于开始日期");
        }
    }

    private Map<String, Object> supplier(Integer id) {
        return one("SELECT * FROM \"Supplier\" WHERE \"id\"=? AND \"isDeleted\"=0", id)
                .orElseThrow(() -> ApiException.notFound("供应商不存在"));
    }

    private void ensureExists(Integer id) {
        if (one("SELECT \"id\" FROM \"Punishment\" WHERE \"id\"=?", id).isEmpty()) {
            throw ApiException.notFound("处罚记录不存在");
        }
    }

    private Map<String, Object> get(Integer id) {
        return read(getRaw(id));
    }

    private Map<String, Object> getRaw(Integer id) {
        return one("""
                SELECT p.*, s."name" AS supplierName FROM "Punishment" p
                LEFT JOIN "Supplier" s ON s."id"=p."supplierId"
                WHERE p."id"=?
                """, id).orElseThrow(() -> ApiException.notFound("处罚记录不存在"));
    }

    private Map<String, Object> read(Map<String, Object> row) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(row.get("id")));
        map.put("supplier_id", intValue(row.get("supplierId")));
        map.put("supplier_name", row.get("supplierName"));
        map.put("start_date", row.get("startDate"));
        map.put("end_date", row.get("endDate"));
        map.put("reason", row.get("reason"));
        map.put("status", status(row));
        map.put("created_by", row.get("createdBy"));
        map.put("created_at", row.get("createdAt"));
        return map;
    }

    private String status(Map<String, Object> row) {
        var today = Formatters.today();
        return String.valueOf(row.get("startDate")).compareTo(today) <= 0 && String.valueOf(row.get("endDate")).compareTo(today) >= 0
                ? "active" : "ended";
    }

    private String buildPunishNotice(Map<String, Object> supplier, PunishmentRequest request) {
        var reason = request.reason() == null || request.reason().isBlank() ? "处罚原因：未填写" : "处罚原因：" + request.reason();
        return "供应商“" + supplier.get("name") + "”已被管理员记录处罚。\n"
                + "处罚期：" + request.startDate() + " 至 " + request.endDate() + "。\n"
                + "处罚期内该供应商将自动排除出项目抽取范围。\n" + reason;
    }

    private String buildLiftNotice(Map<String, Object> punishment, String liftedAt) {
        return "供应商“" + punishment.get("supplierName") + "”已由超级管理员解除处罚。\n"
                + "解除日期：" + liftedAt + "。\n"
                + "解除后该供应商可按资质条件参与后续项目抽取。";
    }
}
