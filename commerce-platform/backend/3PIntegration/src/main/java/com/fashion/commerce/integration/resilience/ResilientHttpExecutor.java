package com.fashion.commerce.integration.resilience;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The one place an outbound call to somebody else's server is wrapped.
 *
 * <p>Every external call in the platform goes through here. Nothing calls a
 * provider directly: a call that bypasses this has no breaker, no retry policy,
 * no metrics and no structured log line, and the first anyone knows of it is
 * when that provider degrades in production.
 *
 * <p>Composition, outermost first:
 *
 * <pre>
 *   CircuitBreaker ( Retry ( Bulkhead ( TimeLimiter? ( call ) ) ) )
 * </pre>
 *
 * <p>The breaker is outermost so that once it is open a call is rejected before
 * any retry budget is spent, and so that retried attempts count as one logical
 * call rather than three failures. The bulkhead sits inside the retry so a
 * retry cannot itself be rejected for concurrency after the first attempt was
 * admitted.
 *
 * <p>Failures are never converted into fake success. The fallback a caller
 * supplies must express the business outcome of "this provider did not answer"
 * — an error result, a queued message — and callers here return
 * {@code GatewayResult.error} or {@code DispatchResult.error}, both of which
 * mean "not accepted".
 */
@Component
public class ResilientHttpExecutor {

    private static final Logger log = LoggerFactory.getLogger(ResilientHttpExecutor.class);

    private final CircuitBreakerRegistry circuitBreakers;
    private final RetryRegistry retries;
    private final BulkheadRegistry bulkheads;
    private final TimeLimiterRegistry timeLimiters;
    private final ExternalApiResilienceProperties policy;
    private final ScheduledExecutorService timeLimiterScheduler;
    /** So a missing configuration is reported once, not on every call. */
    private final java.util.Set<String> warnedIntegrations = ConcurrentHashMap.newKeySet();

    /**
     * Public so a module's own tests can build one over real registries and
     * exercise the wrapping, rather than asserting against a mock of the thing
     * whose behaviour is the point.
     */
    public ResilientHttpExecutor(CircuitBreakerRegistry circuitBreakers, RetryRegistry retries,
                          BulkheadRegistry bulkheads, TimeLimiterRegistry timeLimiters,
                          ExternalApiResilienceProperties policy,
                          ScheduledExecutorService outboundTimeLimiterScheduler) {
        this.circuitBreakers = circuitBreakers;
        this.retries = retries;
        this.bulkheads = bulkheads;
        this.timeLimiters = timeLimiters;
        this.policy = policy;
        this.timeLimiterScheduler = outboundTimeLimiterScheduler;
    }

    /**
     * Runs {@code action} under this call's resilience policy, answering with
     * {@code fallback} when the provider fails or the breaker is open.
     *
     * @param fallback receives the failure. Must express a business outcome,
     *                 never a fabricated success.
     */
    public <T> T execute(OutboundCall call, Supplier<T> action, Function<Throwable, T> fallback) {
        CircuitBreaker breaker = circuitBreakers.getConfiguration(call.integration())
            .map(config -> circuitBreakers.circuitBreaker(call.instanceName(), config))
            .orElseGet(() -> unconfigured(call, circuitBreakers.circuitBreaker(call.instanceName())));
        Bulkhead bulkhead = bulkheads.getConfiguration(call.integration())
            .map(config -> bulkheads.bulkhead(call.instanceName(), config))
            .orElseGet(() -> bulkheads.bulkhead(call.instanceName()));
        long startedAt = System.nanoTime();

        Supplier<T> guarded = Bulkhead.decorateSupplier(bulkhead, withTimeLimit(call, action));

        if (policy.retryAllowed(call)) {
            Retry retry = retries.getConfiguration(call.integration())
                .map(config -> retries.retry(call.instanceName(), config))
                .orElseGet(() -> retries.retry(call.instanceName()));
            guarded = Retry.decorateSupplier(retry, guarded);
        }

        Supplier<T> protectedCall = CircuitBreaker.decorateSupplier(breaker, guarded);

        try {
            T result = protectedCall.get();
            logOutcome(call, breaker, startedAt, "SUCCESS", null);
            return result;
        } catch (CallNotPermittedException e) {
            // The breaker is open: this never reached the network at all.
            logOutcome(call, breaker, startedAt, "CIRCUIT_OPEN", e);
            return fallback.apply(e);
        } catch (Exception e) {
            logOutcome(call, breaker, startedAt, "FAILURE", e);
            return fallback.apply(e);
        }
    }

    /**
     * Falls back to the registry's default policy when an integration has no
     * configuration block of its own, and says so once.
     *
     * <p>Deliberately not a hard failure. A missing config is a deployment
     * mistake, but discovering it by throwing would surface at call time — on a
     * customer's checkout, against a provider that was working. A default
     * breaker still protects the call; the warning is what gets it fixed.
     */
    private <T> T unconfigured(OutboundCall call, T fallbackInstance) {
        if (warnedIntegrations.add(call.integration())) {
            log.warn("No resilience configuration named '{}' — falling back to registry defaults "
                    + "for outbound calls to {}. Add resilience4j.*.configs.{} to configure it.",
                call.integration(), call.instanceName(), call.integration());
        }
        return fallbackInstance;
    }

    /**
     * Wraps the call in a TimeLimiter when the integration asks for one.
     *
     * <p>Off by default. For a blocking client the socket read timeout already
     * bounds the call, and a TimeLimiter can only add a bound by handing the
     * work to another thread — where, on timeout, the abandoned attempt keeps
     * running until that same socket timeout fires. That is a real cost, so it
     * is opt-in rather than applied to everything on principle.
     */
    private <T> Supplier<T> withTimeLimit(OutboundCall call, Supplier<T> action) {
        if (!policy.forIntegration(call.integration()).isTimeLimiterEnabled()) {
            return action;
        }
        TimeLimiter limiter = timeLimiters.getConfiguration(call.integration())
            .map(config -> timeLimiters.timeLimiter(call.instanceName(), config))
            .orElseGet(() -> timeLimiters.timeLimiter(call.instanceName()));
        return () -> {
            try {
                return limiter.executeFutureSupplier(
                    () -> CompletableFuture.supplyAsync(action, timeLimiterScheduler));
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    /**
     * One structured line per outbound call.
     *
     * <p>Carries the correlation id already in the MDC (see
     * {@code RequestCorrelationFilter}) so an outbound failure can be joined to
     * the inbound request that caused it.
     *
     * <p>Deliberately logs no request or response body, no headers and no
     * provider reference: those carry card details, tokens and credentials. The
     * exception's type and message are enough to say what failed, and a
     * provider's own error code reaches the caller through the result object
     * rather than the log.
     */
    private void logOutcome(OutboundCall call, CircuitBreaker breaker, long startedAt,
                            String result, Exception failure) {
        long millis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
        String state = breaker.getState().name();
        if (failure == null) {
            log.info("outbound integration={} instance={} operation={} result={} durationMs={} "
                    + "circuitBreaker={} correlationId={}",
                call.integration(), call.instanceName(), call.operation(), result, millis, state,
                correlationId());
        } else {
            log.warn("outbound integration={} instance={} operation={} result={} durationMs={} "
                    + "circuitBreaker={} correlationId={} failure={}",
                call.integration(), call.instanceName(), call.operation(), result, millis, state,
                correlationId(), failure.getClass().getSimpleName());
        }
    }

    private static String correlationId() {
        String id = MDC.get("requestId");
        return id == null ? "none" : id;
    }
}
