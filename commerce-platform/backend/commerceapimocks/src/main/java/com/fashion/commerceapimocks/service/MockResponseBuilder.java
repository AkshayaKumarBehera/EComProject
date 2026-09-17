package com.fashion.commerceapimocks.service;

import com.fashion.commerceapimocks.configuration.MockProperties;
import com.fashion.commerceapimocks.scenario.MockRequestContext;
import com.fashion.commerceapimocks.scenario.MockScenario;
import com.fashion.commerceapimocks.scenario.MockScenarioResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;
import java.util.Map;

/**
 * The one path every mock endpoint takes.
 *
 * <p>This is what keeps a new integration cheap: a controller resolves nothing,
 * decides nothing and simulates nothing — it supplies the success body and
 * calls {@link #respond}. Scenario selection, delay, failure shaping,
 * correlation and logging all happen here, once, so the fiftieth mock behaves
 * exactly like the first.
 *
 * <pre>
 *   Controller → MockResponseBuilder → MockScenarioResolver
 *                                    → MockResponseDelayService
 *                                    → MockFailureService
 *                                    → data provider (only on SUCCESS)
 * </pre>
 */
@Service
public class MockResponseBuilder {

    private static final Logger log = LoggerFactory.getLogger(MockResponseBuilder.class);

    private final MockScenarioResolver resolver;
    private final MockResponseDelayService delays;
    private final MockFailureService failures;
    private final MockProperties properties;

    public MockResponseBuilder(MockScenarioResolver resolver, MockResponseDelayService delays,
                               MockFailureService failures, MockProperties properties) {
        this.resolver = resolver;
        this.delays = delays;
        this.failures = failures;
        this.properties = properties;
    }

    /**
     * @param success produces the provider-shaped success body. Invoked only
     *                when the scenario is SUCCESS, so a data provider never runs
     *                for a request that was always going to fail — which keeps
     *                a deterministic id from being consumed by a 500.
     */
    public ResponseEntity<Object> respond(MockRequestContext context, Supplier<Object> success) {
        return respond(context, null, success);
    }

    /**
     * @param inputHint a scenario derived from the request — see
     *   {@code MockScenarioResolver.resolve(MockRequestContext, MockScenario)}.
     *   This is the only way an adapter that cannot send our header drives a
     *   failure, and so the only way an end-to-end resilience test works.
     */
    public ResponseEntity<Object> respond(MockRequestContext context, MockScenario inputHint,
                                          Supplier<Object> success) {
        if (!properties.isEnabled() || !properties.isIntegrationEnabled(context.integration())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(MockCorrelation.HEADER, context.correlationId())
                .body(Map.of("code", "MOCK_INTEGRATION_DISABLED",
                    "message", "Mock integration is disabled", "requestId", context.correlationId()));
        }
        MockScenario scenario = resolver.resolve(context, inputHint);
        long startedAt = System.nanoTime();

        delays.applyDelay(context.integration(), scenario);

        ResponseEntity<Object> response = switch (scenario) {
            case SUCCESS, SLOW_RESPONSE, TIMEOUT -> ok(context, success.get());
            case EMPTY_RESPONSE -> ok(context, null);
            default -> withCorrelation(failures.toResponse(scenario, context), context);
        };

        log.info("mock integration={} operation={} scenario={} status={} durationMs={} correlationId={}",
            context.integration(), context.operation(), scenario, response.getStatusCode().value(),
            (System.nanoTime() - startedAt) / 1_000_000, context.correlationId());
        return response;
    }

    private ResponseEntity<Object> ok(MockRequestContext context, Object body) {
        return ResponseEntity.ok()
            .header(MockCorrelation.HEADER, context.correlationId())
            .body(body);
    }

    private ResponseEntity<Object> withCorrelation(ResponseEntity<Object> response,
                                                   MockRequestContext context) {
        HttpHeaders headers = new HttpHeaders();
        headers.addAll(response.getHeaders());
        headers.set(MockCorrelation.HEADER, context.correlationId());
        return new ResponseEntity<>(response.getBody(), headers, response.getStatusCode());
    }
}
