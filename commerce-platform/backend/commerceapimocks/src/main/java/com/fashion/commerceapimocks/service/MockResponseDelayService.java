package com.fashion.commerceapimocks.service;

import com.fashion.commerceapimocks.configuration.MockProperties;
import com.fashion.commerceapimocks.scenario.MockScenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Makes a mocked provider slow on purpose.
 *
 * <p>Three different delays, because they test different things: a configured
 * baseline delay (realistic latency), {@code SLOW_RESPONSE} (slow enough to
 * trip a slow-call threshold, but it answers) and {@code TIMEOUT} (longer than
 * any client timeout, so the caller gives up first).
 */
@Service
public class MockResponseDelayService {

    private static final Logger log = LoggerFactory.getLogger(MockResponseDelayService.class);

    private final MockProperties properties;

    public MockResponseDelayService(MockProperties properties) { this.properties = properties; }

    public void applyDelay(String integration, MockScenario scenario) {
        long millis = switch (scenario) {
            case TIMEOUT -> properties.getResponse().getTimeoutMs();
            case SLOW_RESPONSE -> properties.getResponse().getSlowMs();
            default -> properties.delayMsFor(integration);
        };
        if (millis <= 0) return;

        log.debug("Delaying {} response by {}ms for scenario {}", integration, millis, scenario);
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            // The caller hung up — which for a TIMEOUT scenario is exactly the
            // outcome under test. Restore the flag and stop waiting.
            Thread.currentThread().interrupt();
        }
    }
}
