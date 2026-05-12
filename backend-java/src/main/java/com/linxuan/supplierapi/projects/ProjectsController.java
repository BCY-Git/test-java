package com.linxuan.supplierapi.projects;

import com.linxuan.supplierapi.common.AuthContext;
import com.linxuan.supplierapi.common.RequireRoles;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class ProjectsController {
    private final ProjectsService projectsService;

    public ProjectsController(ProjectsService projectsService) {
        this.projectsService = projectsService;
    }

    @PostMapping("/projects")
    public Map<String, Object> create(@Valid @RequestBody CreateProjectRequest request) {
        return projectsService.create(AuthContext.current(), request);
    }

    @GetMapping("/projects")
    @RequireRoles({"admin", "super_admin"})
    public List<Map<String, Object>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, name = "secret_level") String secretLevel,
            @RequestParam(required = false) String status
    ) {
        return projectsService.list(keyword, secretLevel, status);
    }

    @GetMapping("/projects/mine")
    public List<Map<String, Object>> mine() {
        return projectsService.mine(AuthContext.current());
    }

    @GetMapping("/projects/{id}")
    public Map<String, Object> get(@PathVariable Integer id) {
        return projectsService.get(AuthContext.current(), id);
    }

    @PostMapping("/projects/{id}/rerun-requests")
    @RequireRoles("user")
    public Map<String, Object> submitRerunRequest(
            @PathVariable Integer id,
            @RequestPart("files") MultipartFile[] files,
            @RequestParam(required = false) String reason
    ) {
        return projectsService.submitRerunRequest(AuthContext.current(), id, files, reason);
    }

    @PostMapping("/projects/{id}/rerun")
    @RequireRoles("user")
    public Map<String, Object> rerun(@PathVariable Integer id) {
        return projectsService.rerun(AuthContext.current(), id);
    }

    @GetMapping("/rerun-requests")
    @RequireRoles("super_admin")
    public List<Map<String, Object>> rerunRequests() {
        return projectsService.listRerunRequests();
    }

    @PostMapping("/rerun-requests/{id}/review")
    @RequireRoles("super_admin")
    public Map<String, Object> review(@PathVariable Integer id, @Valid @RequestBody ReviewRerunRequest request) {
        return projectsService.reviewRerunRequest(AuthContext.current(), id, request);
    }

    @GetMapping("/rerun-requests/{id}/files/{fileId}")
    public ResponseEntity<Resource> file(@PathVariable Integer id, @PathVariable Integer fileId) {
        return projectsService.attachment(AuthContext.current(), id, fileId);
    }

    @GetMapping("/lottery-records")
    @RequireRoles({"admin", "super_admin"})
    public List<Map<String, Object>> records() {
        return projectsService.records();
    }
}
