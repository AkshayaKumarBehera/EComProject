package com.fashion.commerce.admin.web;

import com.fashion.commerce.user.api.StaffAuditQuery;
import com.fashion.commerce.user.api.StaffAuditQuery.AuditPage;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * Every recorded staff write, across every module — see {@link StaffAuditQuery}.
 * ADMIN-only: this is a view into what other operators did, not a self-service
 * screen, and no permission narrower than "everything" was ever seeded for it.
 */
@RestController
@RequestMapping("/admin/v1/audit")
class AuditAdminController {

    private final StaffAuditQuery audit;

    AuditAdminController(StaffAuditQuery audit) {
        this.audit = audit;
    }

    @GetMapping
    AuditPage search(@RequestParam(required = false) String entityType,
                     @RequestParam(required = false) String entityId,
                     @RequestParam(required = false) String action,
                     @RequestParam(required = false) String staffEmail,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                     @RequestParam(defaultValue = "0") int page,
                     @RequestParam(defaultValue = "50") int size) {
        return audit.search(entityType, entityId, action, staffEmail, from, to, page, size);
    }

    @GetMapping("/entity-types")
    List<String> entityTypes() {
        return audit.distinctEntityTypes();
    }

    @GetMapping("/actions")
    List<String> actions() {
        return audit.distinctActions();
    }
}
