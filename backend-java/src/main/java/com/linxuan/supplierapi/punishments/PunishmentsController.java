package com.linxuan.supplierapi.punishments;

import com.linxuan.supplierapi.common.AuthContext;
import com.linxuan.supplierapi.common.RequireRoles;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/punishments")
@RequireRoles({"admin", "super_admin"})
public class PunishmentsController {
    private final PunishmentsService punishmentsService;

    public PunishmentsController(PunishmentsService punishmentsService) {
        this.punishmentsService = punishmentsService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return punishmentsService.list();
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody PunishmentRequest request) {
        return punishmentsService.create(AuthContext.current(), request);
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody PunishmentRequest request) {
        return punishmentsService.update(id, request);
    }

    @PatchMapping("/{id}/lift")
    @RequireRoles("super_admin")
    public Map<String, Object> lift(@PathVariable Integer id) {
        return punishmentsService.lift(AuthContext.current(), id);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        return punishmentsService.delete(id);
    }
}
