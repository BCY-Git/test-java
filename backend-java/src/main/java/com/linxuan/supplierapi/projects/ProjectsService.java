package com.linxuan.supplierapi.projects;

import com.linxuan.supplierapi.common.ApiException;
import com.linxuan.supplierapi.common.Db;
import com.linxuan.supplierapi.common.Formatters;
import com.linxuan.supplierapi.common.UserPrincipal;
import com.linxuan.supplierapi.notifications.NotificationsService;
import com.linxuan.supplierapi.punishments.PunishmentsService;
import com.linxuan.supplierapi.suppliers.SuppliersService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ProjectsService extends Db {
    private static final String POINTER_KEY = "global_pointer";
    private static final Set<String> ALLOWED_EXT = Set.of(".pdf");

    private final SuppliersService suppliersService;
    private final PunishmentsService punishmentsService;
    private final NotificationsService notificationsService;
    private final Path uploadDir;

    public ProjectsService(
            JdbcTemplate jdbc,
            SuppliersService suppliersService,
            PunishmentsService punishmentsService,
            NotificationsService notificationsService,
            @Value("${app.upload-dir}") String uploadDir
    ) {
        super(jdbc);
        this.suppliersService = suppliersService;
        this.punishmentsService = punishmentsService;
        this.notificationsService = notificationsService;
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional
    public Map<String, Object> create(UserPrincipal user, CreateProjectRequest request) {
        if (!List.of("user", "admin", "super_admin").contains(user.role())) throw ApiException.forbidden("当前角色不可提交项目");
        jdbc.update("""
                        INSERT INTO "Project"("name","overview","budgetWan","secretLevel","managerName","contact","createdBy","status","createdAt")
                        VALUES(?,?,?,?,?,?,?,?,?)
                        """,
                request.name(), request.overview(), request.budgetWan(), request.secretLevel(), request.managerName(),
                request.contact(), user.id(), "pending", Formatters.now());
        var projectId = jdbc.queryForObject("SELECT last_insert_rowid()", Integer.class);
        var project = rawProject(projectId);
        var lottery = runLottery(project, 1, List.of());
        var resultNotice = buildResultNotice(project, lottery.winner(), lottery.record());
        var emailStatus = sendResultEmails(String.valueOf(project.get("contact")), lottery.winner(), resultNotice);
        jdbc.update("UPDATE \"Project\" SET \"status\"=?, \"resultNotice\"=?, \"emailStatus\"=? WHERE \"id\"=?",
                lottery.winner() == null ? "no_supplier" : "completed", resultNotice, emailStatus, projectId);
        notificationsService.create(user.id(), "供应商抽取结果",
                lottery.winner() == null
                        ? "项目“" + request.name() + "”已完成校验，当前无符合条件的供应商。"
                        : "项目“" + request.name() + "”已完成轮候抽取，中选供应商为 " + lottery.winner().get("name") + "。",
                projectId);
        return readProject(projectId);
    }

    public List<Map<String, Object>> list(String keyword, String secretLevel, String status) {
        var sql = new StringBuilder("SELECT * FROM \"Project\" WHERE 1=1");
        var args = new ArrayList<Object>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND \"name\" LIKE ?");
            args.add("%" + keyword + "%");
        }
        if (secretLevel != null && !secretLevel.isBlank()) {
            sql.append(" AND \"secretLevel\"=?");
            args.add(secretLevel);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND \"status\"=?");
            args.add(status);
        }
        sql.append(" ORDER BY \"createdAt\" DESC");
        return jdbc.queryForList(sql.toString(), args.toArray()).stream()
                .map(row -> readProject(intValue(row.get("id")))).toList();
    }

    public List<Map<String, Object>> mine(UserPrincipal user) {
        return jdbc.queryForList("SELECT \"id\" FROM \"Project\" WHERE \"createdBy\"=? ORDER BY \"createdAt\" DESC", user.id())
                .stream().map(row -> readProject(intValue(row.get("id")))).toList();
    }

    public Map<String, Object> get(UserPrincipal user, Integer id) {
        var project = rawProject(id);
        if ("user".equals(user.role()) && !Objects.equals(intValue(project.get("createdBy")), user.id())) {
            throw ApiException.forbidden("无权查看该项目");
        }
        return readProject(id);
    }

    @Transactional
    public Map<String, Object> submitRerunRequest(UserPrincipal user, Integer projectId, MultipartFile[] files, String reason) {
        if (!"user".equals(user.role())) throw ApiException.forbidden("仅课程责任单位可提交二次抽取申请");
        if (files == null || files.length == 0) throw ApiException.badRequest("请上传项目验收材料");
        var project = rawProject(projectId);
        if (!Objects.equals(intValue(project.get("createdBy")), user.id())) throw ApiException.forbidden("无权操作该项目");
        if (lotteryRecords(projectId).isEmpty()) throw ApiException.badRequest("项目尚未完成抽取，不能申请二次抽取");

        Integer activeCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM "ProjectRerunRequest"
                WHERE "projectId"=? AND "requesterId"=? AND "status" IN ('pending','approved','uploaded')
                """, Integer.class, projectId, user.id());
        if (activeCount != null && activeCount > 0) throw ApiException.badRequest("该项目已有可用于二次抽取的项目验收材料");

        jdbc.update("INSERT INTO \"ProjectRerunRequest\"(\"projectId\",\"requesterId\",\"status\",\"reason\",\"createdAt\") VALUES(?,?,?,?,?)",
                projectId, user.id(), "uploaded", reason, Formatters.now());
        var requestId = jdbc.queryForObject("SELECT last_insert_rowid()", Integer.class);
        saveAttachments(requestId, files);
        notificationsService.create(user.id(), "项目验收材料已上传",
                "项目“" + project.get("name") + "”已上传项目验收材料，可按规定发起二次抽取。", projectId);
        return readRerunRequest(requestId);
    }

    public List<Map<String, Object>> listRerunRequests() {
        return jdbc.queryForList("SELECT \"id\" FROM \"ProjectRerunRequest\" ORDER BY \"createdAt\" DESC")
                .stream().map(row -> readRerunRequest(intValue(row.get("id")))).toList();
    }

    @Transactional
    public Map<String, Object> reviewRerunRequest(UserPrincipal user, Integer id, ReviewRerunRequest request) {
        if (!"super_admin".equals(user.role())) throw ApiException.forbidden("仅超级管理员可审核");
        var current = rawRerunRequest(id);
        if (!"pending".equals(current.get("status"))) throw ApiException.badRequest("该申请已审核，不能重复处理");
        jdbc.update("""
                        UPDATE "ProjectRerunRequest" SET "status"=?, "reviewComment"=?, "reviewerId"=?, "reviewedAt"=?
                        WHERE "id"=?
                        """, request.status(), request.comment(), user.id(), Formatters.now(), id);
        var project = rawProject(intValue(current.get("projectId")));
        notificationsService.create(intValue(current.get("requesterId")),
                "approved".equals(request.status()) ? "二次抽取申请已通过" : "二次抽取申请未通过",
                "approved".equals(request.status())
                        ? "项目“" + project.get("name") + "”的二次抽取申请已通过审核，可在我的项目中发起二次抽取。"
                        : "项目“" + project.get("name") + "”的二次抽取申请未通过审核。" + (request.comment() == null ? "" : "意见：" + request.comment()),
                intValue(project.get("id")));
        return readRerunRequest(id);
    }

    @Transactional
    public Map<String, Object> rerun(UserPrincipal user, Integer projectId) {
        if (!"user".equals(user.role())) throw ApiException.forbidden("仅课程责任单位可发起二次抽取");
        var project = rawProject(projectId);
        if (!Objects.equals(intValue(project.get("createdBy")), user.id())) throw ApiException.forbidden("无权操作该项目");
        var records = lotteryRecords(projectId);
        if (records.isEmpty()) throw ApiException.badRequest("项目尚未完成首次抽取");
        var request = one("""
                SELECT * FROM "ProjectRerunRequest"
                WHERE "projectId"=? AND "requesterId"=? AND "status" IN ('uploaded','approved') AND "usedAt" IS NULL
                ORDER BY "createdAt" DESC
                """, projectId, user.id()).orElseThrow(() -> ApiException.badRequest("请先上传 PDF 格式的项目验收材料"));
        var excluded = records.stream().map(row -> row.get("winnerSupplierId"))
                .filter(Objects::nonNull).map(item -> ((Number) item).intValue()).toList();
        var roundNo = records.stream().mapToInt(row -> intValue(row.get("roundNo"))).max().orElse(1) + 1;
        var lottery = runLottery(project, roundNo, excluded);
        var resultNotice = buildResultNotice(project, lottery.winner(), lottery.record());
        jdbc.update("UPDATE \"Project\" SET \"status\"=?, \"resultNotice\"=?, \"emailStatus\"=? WHERE \"id\"=?",
                lottery.winner() == null ? "no_supplier" : "completed",
                resultNotice,
                sendResultEmails(String.valueOf(project.get("contact")), lottery.winner(), resultNotice),
                projectId);
        jdbc.update("UPDATE \"ProjectRerunRequest\" SET \"status\"='used', \"usedAt\"=? WHERE \"id\"=?", Formatters.now(), request.get("id"));
        notificationsService.create(user.id(), "二次抽取结果",
                lottery.winner() == null
                        ? "项目“" + project.get("name") + "”已完成二次抽取，当前无符合条件的供应商。"
                        : "项目“" + project.get("name") + "”已完成二次抽取，中选供应商为 " + lottery.winner().get("name") + "。",
                projectId);
        return readProject(projectId);
    }

    public ResponseEntity<Resource> attachment(UserPrincipal user, Integer requestId, Integer fileId) {
        var request = rawRerunRequest(requestId);
        var project = rawProject(intValue(request.get("projectId")));
        if (!List.of("admin", "super_admin").contains(user.role()) && !Objects.equals(intValue(project.get("createdBy")), user.id())) {
            throw ApiException.forbidden("无权下载该材料");
        }
        var file = one("SELECT * FROM \"ProjectRerunRequestFile\" WHERE \"id\"=? AND \"requestId\"=?", fileId, requestId)
                .orElseThrow(() -> ApiException.notFound("材料不存在"));
        var path = Path.of(String.valueOf(file.get("filePath"))).toAbsolutePath().normalize();
        var resource = new FileSystemResource(path);
        if (!resource.exists()) throw ApiException.notFound("材料文件不存在");
        var filename = URLEncoder.encode(String.valueOf(file.get("originalName")), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename*=UTF-8''" + filename)
                .body(resource);
    }

    public List<Map<String, Object>> records() {
        return jdbc.queryForList("""
                SELECT lr.*, p."name" AS projectName, s."name" AS supplierName FROM "LotteryRecord" lr
                LEFT JOIN "Project" p ON p."id"=lr."projectId"
                LEFT JOIN "Supplier" s ON s."id"=lr."winnerSupplierId"
                ORDER BY lr."lotteryTime" DESC
                """).stream().map(this::readLotteryRecord).toList();
    }

    private LotteryResult runLottery(Map<String, Object> project, int roundNo, List<Integer> excludedSupplierIds) {
        var suppliers = jdbc.queryForList("SELECT * FROM \"Supplier\" WHERE \"isDeleted\"=0 ORDER BY \"rank\" ASC");
        var eligibleBeforeLoad = suppliers.stream()
                .filter(supplier -> !excludedSupplierIds.contains(intValue(supplier.get("id"))))
                .filter(supplier -> !punishmentsService.activeForSupplier(intValue(supplier.get("id"))))
                .filter(supplier -> suppliersService.hasQualification(supplier, String.valueOf(project.get("secretLevel"))))
                .toList();
        var maxActiveProjectCount = eligibleBeforeLoad.stream()
                .mapToInt(supplier -> intValue(supplier.get("activeProjectCount")))
                .max()
                .orElse(0);
        var eligible = maxActiveProjectCount > 5
                ? eligibleBeforeLoad.stream()
                .filter(supplier -> intValue(supplier.get("activeProjectCount")) < maxActiveProjectCount)
                .toList()
                : eligibleBeforeLoad;
        jdbc.update("INSERT OR IGNORE INTO \"SystemConfig\"(\"key\",\"value\") VALUES(?,?)", POINTER_KEY, "0");
        var pointerBefore = Integer.parseInt(String.valueOf(one("SELECT \"value\" FROM \"SystemConfig\" WHERE \"key\"=?", POINTER_KEY).orElseThrow().get("value")));
        if (eligible.isEmpty()) {
            jdbc.update("UPDATE \"SystemConfig\" SET \"value\"='0' WHERE \"key\"=?", POINTER_KEY);
            var record = createLotteryRecord(intValue(project.get("id")), null, null, pointerBefore, 0, roundNo);
            return new LotteryResult(record, null);
        }
        var winner = eligible.stream().filter(item -> intValue(item.get("rank")) > pointerBefore).findFirst().orElse(eligible.get(0));
        var rank = intValue(winner.get("rank"));
        jdbc.update("UPDATE \"SystemConfig\" SET \"value\"=? WHERE \"key\"=?", String.valueOf(rank), POINTER_KEY);
        var record = createLotteryRecord(intValue(project.get("id")), intValue(winner.get("id")), rank, pointerBefore, rank, roundNo);
        return new LotteryResult(record, winner);
    }

    private Map<String, Object> createLotteryRecord(Integer projectId, Integer supplierId, Integer winnerRank, Integer pointerBefore, Integer pointerAfter, Integer roundNo) {
        jdbc.update("""
                        INSERT INTO "LotteryRecord"("projectId","winnerSupplierId","winnerRank","pointerBefore","pointerAfter","roundNo","lotteryTime")
                        VALUES(?,?,?,?,?,?,?)
                        """, projectId, supplierId, winnerRank, pointerBefore, pointerAfter, roundNo, Formatters.now());
        var id = jdbc.queryForObject("SELECT last_insert_rowid()", Integer.class);
        return one("SELECT * FROM \"LotteryRecord\" WHERE \"id\"=?", id).orElseThrow();
    }

    private void saveAttachments(Integer requestId, MultipartFile[] files) {
        try {
            Files.createDirectories(uploadDir);
            for (MultipartFile file : files) {
                var original = Objects.requireNonNullElse(file.getOriginalFilename(), "file");
                var ext = extension(original);
                if (!ALLOWED_EXT.contains(ext)) throw ApiException.badRequest("仅支持上传 PDF 格式的项目验收材料");
                if (file.getSize() > 20L * 1024 * 1024) throw ApiException.badRequest("单个文件不能超过20MB");
                var stored = System.currentTimeMillis() + "-" + Math.abs(new Random().nextInt()) + ext;
                var target = uploadDir.resolve(stored).normalize();
                file.transferTo(target);
                jdbc.update("""
                                INSERT INTO "ProjectRerunRequestFile"("requestId","originalName","storedName","mimeType","size","filePath","createdAt")
                                VALUES(?,?,?,?,?,?,?)
                                """, requestId, original, stored, file.getContentType(), file.getSize(), target.toString(), Formatters.now());
            }
        } catch (IOException error) {
            throw ApiException.badRequest("文件保存失败");
        }
    }

    private String extension(String filename) {
        var index = filename.lastIndexOf('.');
        return index >= 0 ? filename.substring(index).toLowerCase(Locale.ROOT) : "";
    }

    private Map<String, Object> rawProject(Integer id) {
        return one("SELECT * FROM \"Project\" WHERE \"id\"=?", id).orElseThrow(() -> ApiException.notFound("项目不存在"));
    }

    private Map<String, Object> rawRerunRequest(Integer id) {
        return one("SELECT * FROM \"ProjectRerunRequest\" WHERE \"id\"=?", id).orElseThrow(() -> ApiException.notFound("二次抽取申请不存在"));
    }

    private List<Map<String, Object>> lotteryRecords(Integer projectId) {
        return jdbc.queryForList("""
                SELECT lr.*, p."name" AS projectName, s."name" AS supplierName FROM "LotteryRecord" lr
                LEFT JOIN "Project" p ON p."id"=lr."projectId"
                LEFT JOIN "Supplier" s ON s."id"=lr."winnerSupplierId"
                WHERE lr."projectId"=? ORDER BY lr."lotteryTime" DESC
                """, projectId);
    }

    private Map<String, Object> readProject(Integer id) {
        var project = rawProject(id);
        var creator = one("SELECT * FROM \"User\" WHERE \"id\"=?", project.get("createdBy")).orElse(Map.of());
        var records = lotteryRecords(id).stream().map(this::readLotteryRecord).toList();
        var requests = jdbc.queryForList("SELECT \"id\" FROM \"ProjectRerunRequest\" WHERE \"projectId\"=? ORDER BY \"createdAt\" DESC", id)
                .stream().map(row -> readRerunRequest(intValue(row.get("id")))).toList();
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(project.get("id")));
        map.put("name", project.get("name"));
        map.put("overview", project.get("overview"));
        map.put("budget_wan", Formatters.decimal(project.get("budgetWan")));
        map.put("secret_level", project.get("secretLevel"));
        map.put("manager_name", project.get("managerName"));
        map.put("contact", project.get("contact"));
        map.put("created_by", intValue(project.get("createdBy")));
        map.put("creator_name", creator.get("displayName") != null ? creator.get("displayName") : creator.get("username"));
        map.put("status", project.get("status"));
        map.put("result_notice", project.get("resultNotice"));
        map.put("email_status", project.get("emailStatus"));
        map.put("created_at", project.get("createdAt"));
        map.put("latest_record", records.isEmpty() ? null : records.get(0));
        map.put("lottery_records", records);
        map.put("lottery_count", records.size());
        map.put("latest_rerun_request", requests.isEmpty() ? null : requests.get(0));
        return map;
    }

    private Map<String, Object> readLotteryRecord(Map<String, Object> row) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(row.get("id")));
        map.put("project_id", intValue(row.get("projectId")));
        map.put("project_name", row.get("projectName"));
        map.put("winner_supplier_id", row.get("winnerSupplierId"));
        map.put("winner_supplier_name", row.get("supplierName"));
        map.put("winner_rank", row.get("winnerRank"));
        map.put("pointer_before", intValue(row.get("pointerBefore")));
        map.put("pointer_after", intValue(row.get("pointerAfter")));
        map.put("round_no", intValue(row.get("roundNo")));
        map.put("lottery_time", row.get("lotteryTime"));
        return map;
    }

    private Map<String, Object> readRerunRequest(Integer id) {
        var item = rawRerunRequest(id);
        var project = rawProject(intValue(item.get("projectId")));
        var requester = one("SELECT * FROM \"User\" WHERE \"id\"=?", item.get("requesterId")).orElse(Map.of());
        var reviewer = item.get("reviewerId") == null ? Map.<String, Object>of() : one("SELECT * FROM \"User\" WHERE \"id\"=?", item.get("reviewerId")).orElse(Map.of());
        var files = jdbc.queryForList("SELECT * FROM \"ProjectRerunRequestFile\" WHERE \"requestId\"=? ORDER BY \"createdAt\" ASC", id)
                .stream().map(file -> {
                    var map = new LinkedHashMap<String, Object>();
                    map.put("id", intValue(file.get("id")));
                    map.put("original_name", file.get("originalName"));
                    map.put("mime_type", file.get("mimeType"));
                    map.put("size", file.get("size"));
                    map.put("created_at", file.get("createdAt"));
                    return map;
                }).toList();
        var map = new LinkedHashMap<String, Object>();
        map.put("id", intValue(item.get("id")));
        map.put("project_id", intValue(item.get("projectId")));
        map.put("project_name", project.get("name"));
        map.put("requester_id", intValue(item.get("requesterId")));
        map.put("requester_name", requester.get("displayName") != null ? requester.get("displayName") : requester.get("username"));
        map.put("status", item.get("status"));
        map.put("reason", item.get("reason"));
        map.put("review_comment", item.get("reviewComment"));
        map.put("reviewer_id", item.get("reviewerId"));
        map.put("reviewer_name", reviewer.get("displayName") != null ? reviewer.get("displayName") : reviewer.get("username"));
        map.put("reviewed_at", item.get("reviewedAt"));
        map.put("used_at", item.get("usedAt"));
        map.put("created_at", item.get("createdAt"));
        map.put("attachments", files);
        return map;
    }

    private String buildResultNotice(Map<String, Object> project, Map<String, Object> winner, Map<String, Object> record) {
        var result = winner == null ? "推荐供应商：无符合条件的供应商" : "推荐供应商：" + winner.get("name");
        return String.join("\n",
                "供应商抽取结果通知书",
                "项目名称：" + project.get("name"),
                "项目概况：" + Objects.toString(project.get("overview"), "无"),
                "预算金额：" + Formatters.decimal(project.get("budgetWan")).setScale(2, RoundingMode.HALF_UP) + " 万元",
                "涉密要求：" + project.get("secretLevel"),
                "项目负责人：" + project.get("managerName"),
                "联系方式：" + project.get("contact"),
                result,
                "抽取时间：" + record.get("lotteryTime")
        );
    }

    private String sendResultEmails(String contact, Map<String, Object> winner, String resultNotice) {
        return "smtp_not_configured";
    }

    private record LotteryResult(Map<String, Object> record, Map<String, Object> winner) {
    }
}
