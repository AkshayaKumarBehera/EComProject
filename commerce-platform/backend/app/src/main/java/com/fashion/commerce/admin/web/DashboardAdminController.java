package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * No role-specific security rule on purpose: every field here is already
 * visible to some role or another through its own screen, and no single one
 * of the five roles would be excluded anyway, so this falls through to
 * SecurityConfig's general {@code /admin/**} "any signed-in staff" rule.
 */
@RestController
class DashboardAdminController {

    private final DashboardService dashboard;

    DashboardAdminController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/admin/v1/dashboard")
    DashboardService.DashboardSummary summary() {
        return dashboard.summary();
    }
}
