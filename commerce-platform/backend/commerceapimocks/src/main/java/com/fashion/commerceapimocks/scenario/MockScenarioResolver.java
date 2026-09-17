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
        return resolve(context, null);
    }

    /**
     * @param inputHint a scenario derived from the request itself — an amount
     *   ending .13, a postcode ending 99. This is how a caller that cannot send
     *   an {@code X-Mock-Scenario} header drives a failure, which is every real
     *   adapter: {@code RazorpayGateway} sends Razorpay's headers, not ours.
     *
     *   <p>Ranked <em>below</em> both the header and an explicitly pinned
     *   configuration, because an explicit instruction should always beat a
     *   derived one — otherwise pinning an integration to SERVER_ERROR would be
     *   silently undone by a request that happens to look healthy.
     */
    public MockScenario resolve(MockRequestContext context, MockScenario inputHint) {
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
        MockScenario configured = properties.scenarioFor(context.integration());
        if (configured != MockScenario.SUCCESS) {
            return configured;   // an operator pinned this; a derived hint must not override it
        }
        return inputHint == null ? configured : inputHint;
    }
}
