package com.fashion.commerce.admin.web;

import com.fashion.commerce.shared.config.DynamicConfigService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Proves {@code DynamicConfigService} end to end rather than leaving it as an
 * isolated, unit-tested class nobody calls: {@code commerce.environment.name}
 * is a plain string key with no dedicated settings class, defined once per
 * {@code application-<profile>.yml}, read here by name, and shown as a badge
 * in the backoffice shell — exactly the round trip an environment-specific
 * property file exists for. No role requirement, same reasoning as the
 * dashboard: knowing which environment you are in is not a privilege.
 */
@RestController
class EnvironmentAdminController {

    private final DynamicConfigService config;

    EnvironmentAdminController(DynamicConfigService config) {
        this.config = config;
    }

    record EnvironmentInfo(String name) {}

    @GetMapping("/admin/v1/environment")
    EnvironmentInfo environment() {
        return new EnvironmentInfo(config.get("commerce.environment.name", "local"));
    }
}
