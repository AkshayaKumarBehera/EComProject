package com.fashion.commerceapimocks.scenario;

import com.fashion.commerceapimocks.configuration.MockProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Decides which scenario a request gets.
 *
 * <p>Order, first match wins:
 *
 * <ol>
 *   <li>the {@code X-Mock-Scenario} header — explicit, and what an automated
 *       test uses, but only where {@code mock.allow-request-scenario-override}
 *       permits it</li>
 *   <li>the integration's configured scenario</li>
 *   <li>the global default</li>
 * </ol>
 *
 * <p>An unknown header value is ignored rather than rejected: a caller
 * fat-fingering a scenario name should get the configured behaviour and a
 * warning, not a failed request that looks like the mocked provider is broken.
 */
@Component
public class MockScenarioResolver {

    private static final Logger log = LoggerFactory.getLogger(MockScenarioResolver.class);

    private final MockProperties properties;

    public MockScenarioResolver(MockProperties properties) { this.properties = properties; }

    public MockScenario resolve(MockRequestContext context) {
        String requested = context.requestedScenario();
        if (requested != null && !requested.isBlank()) {
            if (!properties.isAllowRequestScenarioOverride()) {
                // Deliberately loud: somebody is trying to drive scenarios in an
                // environment configured not to allow it.
                log.warn("Ignoring X-Mock-Scenario={} for integration={}: request-driven scenario "
                        + "selection is disabled here", requested, context.integration());
            } else {
                try {
                    return MockScenario.valueOf(requested.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    log.warn("Unknown X-Mock-Scenario={} for integration={}; using configured scenario",
                        requested, context.integration());
                }
            }
        }
        return properties.scenarioFor(context.integration());
    }
}
