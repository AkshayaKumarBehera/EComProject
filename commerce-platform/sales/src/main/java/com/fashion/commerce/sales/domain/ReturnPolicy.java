package com.fashion.commerce.sales.domain;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Per-store return rules, read where they are configured rather than assumed. */
@Component
class ReturnPolicy {

    private final JdbcTemplate jdbc;

    ReturnPolicy(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /**
     * Days after delivery during which a return may be raised.
     *
     * <p>Per store because a marketplace listing and an own-brand storefront
     * rarely offer the same window, and because the window is a commercial
     * promise that changes without a deployment.
     */
    int windowDays(UUID storeId) {
        Integer days = jdbc.queryForObject(
            "SELECT return_window_days FROM store WHERE id = ?", Integer.class, storeId);
        return days == null ? 0 : days;
    }
}
