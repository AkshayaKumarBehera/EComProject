package com.fashion.commerceapimocks.service;

import com.fashion.commerceapimocks.model.MockErrorResponse;
import com.fashion.commerceapimocks.scenario.MockRequestContext;
import com.fashion.commerceapimocks.scenario.MockScenario;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/** Turns a failure scenario into the HTTP response a real provider would send. */
@Service
public class MockFailureService {

    public ResponseEntity<Object> toResponse(MockScenario scenario, MockRequestContext context) {
        if (!scenario.isHttpError()) {
            throw new IllegalArgumentException(scenario + " is not an HTTP error scenario");
        }
        HttpHeaders headers = new HttpHeaders();
        if (scenario == MockScenario.RATE_LIMITED) {
            // A real rate limiter says when to come back, and a caller that
            // retries a 429 without honouring this is the bug worth catching.
            headers.set(HttpHeaders.RETRY_AFTER, "2");
        }
        return ResponseEntity.status(scenario.status())
            .headers(headers)
            .body(MockErrorResponse.of(scenario.status().value(), scenario.code(),
                describe(scenario), context.correlationId()));
    }

    private String describe(MockScenario scenario) {
        return switch (scenario) {
            case RATE_LIMITED -> "Simulated rate limit from the external service";
            case UNAUTHORIZED -> "Simulated authentication failure at the external service";
            case FORBIDDEN -> "Simulated authorisation failure at the external service";
            case NOT_FOUND -> "Simulated missing resource at the external service";
            case CONFLICT -> "Simulated conflicting state at the external service";
            case BAD_REQUEST -> "Simulated rejection of the request by the external service";
            default -> "Simulated external service failure";
        };
    }
}
