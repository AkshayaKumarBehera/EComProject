package com.fashion.commerceapimocks.scenario;

import org.springframework.http.HttpStatus;

/**
 * What a mock endpoint should do on this request.
 *
 * <p>The failure scenarios are the reason this server exists. A mock that only
 * returns success proves the happy path already covered by unit tests; what
 * cannot otherwise be reached is a provider that is slow, flapping, rate
 * limiting, or answering 500 — which is where integration code actually breaks.
 */
public enum MockScenario {

    SUCCESS(null),

    BAD_REQUEST(HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    CONFLICT(HttpStatus.CONFLICT),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * Holds the request open past any sane client timeout, so the caller's own
     * socket timeout or TimeLimiter fires. Distinct from {@link #SLOW_RESPONSE},
     * which is slow but does answer.
     */
    TIMEOUT(null),

    /** Answers, but late enough to trip a slow-call threshold. */
    SLOW_RESPONSE(null),

    /** 200 with no body — the shape a caller's null handling is usually missing. */
    EMPTY_RESPONSE(null);

    private final HttpStatus status;

    MockScenario(HttpStatus status) { this.status = status; }

    /** The HTTP status this scenario answers with, or null when it is not an HTTP error. */
    public HttpStatus status() { return status; }

    public boolean isHttpError() { return status != null; }

    /** A stable machine code for the error body, e.g. {@code MOCK_SERVER_ERROR}. */
    public String code() { return "MOCK_" + name(); }
}
