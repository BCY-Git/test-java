package com.linxuan.supplierapi.suppliers;

import com.linxuan.supplierapi.common.RequireRoles;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/suppliers")
@RequireRoles({"admin", "super_admin"})
public class SuppliersController {
    private final SuppliersService suppliersService;

    public SuppliersController(SuppliersService suppliersService) {
        this.suppliersService = suppliersService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return suppliersService.list();
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody SupplierRequest request) {
        return suppliersService.create(request);
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody SupplierRequest request) {
        return suppliersService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        return suppliersService.delete(id);
    }
}
