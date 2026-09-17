package com.fashion.commerceapimocks.service;

import com.fashion.commerceapimocks.scenario.MockRequestContext;
import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

/**
 * Builds the per-request context, carrying the caller's correlation id through
 * so one id joins both sides of the call. Generated when the caller sends none.
 */
public final class MockCorrelation {

    public static final String HEADER = "X-Correlation-ID";
    public static final String SCENARIO_HEADER = "X-Mock-Scenario";

    private MockCorrelation() {}

    public static MockRequestContext contextFor(String integration, String operation,
                                                HttpServletRequest request) {
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        return new MockRequestContext(integration, operation, correlationId,
            request.getHeader(SCENARIO_HEADER));
    }
}
