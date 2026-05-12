package com.linxuan.supplierapi.notifications;

import com.linxuan.supplierapi.common.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/notifications")
public class NotificationsController {
    private final NotificationsService notificationsService;

    public NotificationsController(NotificationsService notificationsService) {
        this.notificationsService = notificationsService;
    }

    @GetMapping
    public Map<String, Object> list() {
        return notificationsService.list(AuthContext.current());
    }

    @PutMapping("/read-all")
    public Map<String, Object> readAll() {
        return notificationsService.readAll(AuthContext.current());
    }

    @PutMapping("/{id}/read")
    public Map<String, Object> read(@PathVariable Integer id) {
        return notificationsService.read(AuthContext.current(), id);
    }
}
