package com.linxuan.supplierapi.suppliers;

import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.Formatters;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SuppliersService extends Db {
    public SuppliersService(JdbcTemplate jdbc) {
        super(jdbc);
    }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList("SELECT * FROM \"Supplier\" WHERE \"isDeleted\"=0 ORDER BY \"rank\" ASC")
                .stream().map(row -> read(row, isPunished(intValue(row.get("id"))))).toList();
    }

    @Transactional
    public Map<String, Object> create(SupplierRequest request) {
        assertUnique(request.name(), request.rank(), null);
        var deleted = one("""
                SELECT * FROM "Supplier"
                WHERE "isDeleted"=1 AND ("name"=? OR "rank"=?)
                ORDER BY CASE
                    WHEN "name"=? AND "rank"=? THEN 0
                    WHEN "name"=? THEN 1
                    ELSE 2
                END
                LIMIT 1
                """, request.name(), request.rank(), request.name(), request.rank(), request.name());
        if (deleted.isPresent()) {
            var id = intValue(deleted.get().get("id"));
            cleanupDeletedConflicts(id, request.name(), request.rank());
            jdbc.update("""
                            UPDATE "Supplier" SET "name"=?, "rank"=?, "qualEquipment"=?, "qualSystem"=?,
                            "activeProjectCount"=?, "contactName"=?, "contactPhone"=?, "email"=?, "isDeleted"=0 WHERE "id"=?
                            """,
                    request.name(), request.rank(), request.qualEquipment(), request.qualSystem(),
                    request.activeProjectCount(), request.contactName(), request.contactPhone(), request.email(), id);
            return get(id);
        }
        jdbc.update("""
                        INSERT INTO "Supplier"("name","rank","qualEquipment","qualSystem","activeProjectCount","contactName","contactPhone","email")
                        VALUES(?,?,?,?,?,?,?,?)
                        """,
                request.name(), request.rank(), request.qualEquipment(), request.qualSystem(),
                request.activeProjectCount(), request.contactName(), request.contactPhone(), request.email());
        var id = jdbc.queryForObject("SELECT last_insert_rowid()", Integer.class);
        return get(id);
    }

    @Transactional
    public Map<String, Object> update(Integer id, SupplierRequest request) {
        ensureExists(id);
        assertUnique(request.name(), request.rank(), id);
        cleanupDeletedConflicts(id, request.name(), request.rank());
        jdbc.update("""
                        UPDATE "Supplier" SET "name"=?, "rank"=?, "qualEquipment"=?, "qualSystem"=?,
                        "activeProjectCount"=?, "contactName"=?, "contactPhone"=?, "email"=? WHERE "id"=?
                        """,
                request.name(), request.rank(), request.qualEquipment(), request.qualSystem(),
                request.activeProjectCount(), request.contactName(), request.contactPhone(), request.email(), id);
        return get(id);
    }

    public Map<String, Object> delete(Integer id) {
        ensureExists(id);
        jdbc.update("UPDATE \"Supplier\" SET \"isDeleted\"=1 WHERE \"id\"=?", id);
        return Map.of("message", "供应商已删除");
    }

    public boolean isPunished(Integer supplierId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM "Punishment"
                WHERE "supplierId"=? AND "startDate"<=? AND "endDate">=?
                """, Integer.class, supplierId, Formatters.today(), Formatters.today());
        return count != null && count > 0;
    }

    public Map<String, Object> get(Integer id) {
        var row = one("SELECT * FROM \"Supplier\" WHERE \"id\"=? AND \"isDeleted\"=0", id)
                .orElseThrow(() -> ApiException.notFound("供应商不存在"));
        return read(row, isPunished(id));
    }

    public boolean hasQualification(Map<String, Object> supplier, String level) {
        if ("公开".equals(level)) return true;
        if ("装备类涉密".equals(level)) return Formatters.bool(supplier.get("qualEquipment"));
        if ("信息系统集成类涉密".equals(level)) return Formatters.bool(supplier.get("qualSystem"));
        return false;
    }

    private void ensureExists(Integer id) {
        if (one("SELECT \"id\" FROM \"Supplier\" WHERE \"id\"=? AND \"isDeleted\"=0", id).isEmpty()) {
            throw ApiException.notFound("供应商不存在");
        }
    }

    private void assertUnique(String name, Integer rank, Integer excludeId) {
        var nameArgs = excludeId == null ? new Object[]{name} : new Object[]{name, excludeId};
        var nameSql = excludeId == null
                ? "SELECT \"id\" FROM \"Supplier\" WHERE \"name\"=? AND \"isDeleted\"=0"
                : "SELECT \"id\" FROM \"Supplier\" WHERE \"name\"=? AND \"isDeleted\"=0 AND \"id\"<>?";
        if (one(nameSql, nameArgs).isPresent()) throw ApiException.badRequest("供应商名称已存在");

        var rankArgs = excludeId == null ? new Object[]{rank} : new Object[]{rank, excludeId};
        var rankSql = excludeId == null
                ? "SELECT \"id\" FROM \"Supplier\" WHERE \"rank\"=? AND \"isDeleted\"=0"
                : "SELECT \"id\" FROM \"Supplier\" WHERE \"rank\"=? AND \"isDeleted\"=0 AND \"id\"<>?";
        if (one(rankSql, rankArgs).isPresent()) throw ApiException.badRequest("中标排名已存在");
    }

    private void cleanupDeletedConflicts(Integer keepId, String name, Integer rank) {
        jdbc.update("""
                DELETE FROM "Supplier"
                WHERE "isDeleted"=1 AND "id"<>? AND ("name"=? OR "rank"=?)
                """, keepId, name, rank);
    }

    public Map<String, Object> read(Map<String, Object> row, boolean punished) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(row.get("id")));
        map.put("name", row.get("name"));
        map.put("rank", intValue(row.get("rank")));
        map.put("qual_equipment", Formatters.bool(row.get("qualEquipment")));
        map.put("qual_system", Formatters.bool(row.get("qualSystem")));
        map.put("active_project_count", intValue(row.get("activeProjectCount")));
        map.put("load_status", intValue(row.get("activeProjectCount")) > 5 ? "本次可能暂停" : "正常");
        map.put("contact_name", row.get("contactName"));
        map.put("contact_phone", row.get("contactPhone"));
        map.put("email", row.get("email"));
        map.put("is_deleted", Formatters.bool(row.get("isDeleted")));
        map.put("is_punished", punished);
        map.put("created_at", row.get("createdAt"));
        return map;
    }
}
