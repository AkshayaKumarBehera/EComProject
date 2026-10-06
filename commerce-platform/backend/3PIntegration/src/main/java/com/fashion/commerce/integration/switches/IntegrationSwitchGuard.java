package com.fashion.commerce.integration.switches;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Refuses contradictory switch settings at startup, and says what is on.
 *
 * <p>A switch that contradicts another is a deployment mistake, and a
 * deployment mistake should stop the boot rather than surface on a customer's
 * first upload or search. The constructor checks; the ready event reports.
 *
 * <p>The report prints on/off and nothing else: no endpoint, no credential, no
 * secret-bearing value. Whether an integration points at a mock is announced
 * (loudly) by the endpoint resolver, and a production profile refuses mocks
 * there.
 */
@Component
class IntegrationSwitchGuard {

    private static final Logger log = LoggerFactory.getLogger(IntegrationSwitchGuard.class);

    private final Environment environment;

    IntegrationSwitchGuard(Environment environment) {
        this.environment = environment;
        requireConsistent(environment);
    }

    /** Package-private so the rules are testable without starting an application. */
    static void requireConsistent(Environment environment) {
        String storage = environment.getProperty("media.storage.provider", "local")
            .trim().toLowerCase(Locale.ROOT);
        if (storage.equals("s3") && !Integration.S3_STORAGE.isOn(environment)) {
            throw new IllegalStateException(
                "media.storage.provider=s3 but the S3 integration is switched off ("
                    + Integration.S3_STORAGE.key() + "=false). Switch it on, or use local "
                    + "storage. See 3p-integration.yml.");
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    void report() {
        StringBuilder out = new StringBuilder("Third-party integrations:");
        for (Integration integration : Integration.values()) {
            out.append(String.format("%n  %-28s %-3s  %s", integration.label(),
                integration.isOn(environment) ? "ON" : "OFF", integration.key()));
        }
        log.info("{}", out);
    }
}
