package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.CustomerOperationsService;
import com.fashion.commerce.admin.CustomerOperationsService.CustomerDetail;
import com.fashion.commerce.user.api.CustomerAdminService;
import com.fashion.commerce.user.api.CustomerAdminService.CustomerAdminPage;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Looking a shopper up and acting on their account — see {@link CustomerAdminService}'s own note on scope. */
@RestController
@RequestMapping("/admin/v1/customers")
class CustomerAdminController {

    private final CustomerAdminService customers;
    private final CustomerOperationsService operations;

    CustomerAdminController(CustomerAdminService customers, CustomerOperationsService operations) {
        this.customers = customers;
        this.operations = operations;
    }

    @GetMapping
    CustomerAdminPage list(@RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size,
                          @RequestParam(required = false) String q) {
        return customers.listAll(page, size, q);
    }

    @GetMapping("/{id}")
    CustomerDetail one(@PathVariable UUID id) {
        return operations.detail(id);
    }

    @PostMapping("/{id}/disable")
    void disable(@PathVariable UUID id) {
        operations.disable(id);
    }

    @PostMapping("/{id}/enable")
    void enable(@PathVariable UUID id) {
        operations.enable(id);
    }

    /** PII-scrub, not a delete — ADMIN-only, see {@code SecurityConfig}. */
    @PostMapping("/{id}/close")
    void close(@PathVariable UUID id) {
        operations.close(id);
    }
}
