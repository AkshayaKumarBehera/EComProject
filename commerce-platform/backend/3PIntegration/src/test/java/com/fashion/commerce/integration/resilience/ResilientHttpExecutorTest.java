package com.fashion.commerce.integration.resilience;

import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The resilience layer every outbound call passes through.
 *
 * <p>Driven through a supplier rather than real HTTP: the subject here is the
 * decoration — breaker, retry, bulkhead, fallback — and a supplier can produce
 * a connection reset or a fifth consecutive failure on demand, which a real
 * server cannot. The adapters' own behaviour against real HTTP answers is
 * covered separately in each module's tests.
 */
class ResilientHttpExecutorTest {

    private static final String INTEGRATION = "payment";

    /** Small windows so a breaker can be tripped in a handful of calls rather than twenty. */
    private ResilientHttpExecutor executor(ExternalApiResilienceProperties policy) {
        CircuitBreakerConfig breaker = CircuitBreakerConfig.custom()
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(4)
            .minimumNumberOfCalls(4)
            .failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofMillis(200))
            .permittedNumberOfCallsInHalfOpenState(2)
            // A 4xx is the provider answering correctly — a declined card is not
            // evidence the provider is unhealthy.
            .ignoreExceptions(HttpClientErrorException.class)
            .build();

        RetryConfig retry = RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(10))
            .retryExceptions(ResourceAccessException.class, HttpServerErrorException.class)
            .build();

        return new ResilientHttpExecutor(
            CircuitBreakerRegistry.of(Map.of(INTEGRATION, breaker)),
            RetryRegistry.of(Map.of(INTEGRATION, retry)),
            BulkheadRegistry.of(Map.of(INTEGRATION,
                BulkheadConfig.custom().maxConcurrentCalls(2).maxWaitDuration(Duration.ZERO).build())),
            TimeLimiterRegistry.of(Map.of(INTEGRATION,
                TimeLimiterConfig.custom().timeoutDuration(Duration.ofMillis(150)).build())),
            policy,
            Executors.newScheduledThreadPool(4));
    }

    private ExternalApiResilienceProperties policy(boolean retryEnabled, boolean idempotentOnly) {
        var policy = new ExternalApiResilienceProperties();
        policy.getDefaults().setRetryEnabled(retryEnabled);
        policy.getDefaults().setRetryIdempotentOnly(idempotentOnly);
        return policy;
    }

    private static OutboundCall idempotent() {
        return OutboundCall.idempotent(INTEGRATION, "provider-a", "authorize");
    }

    private static ResourceAccessException transportFailure() {
        return new ResourceAccessException("connection reset");
    }

    // ------------------------------------------------------------ 1. success

    @Test
    @DisplayName("a successful call returns its result and never reaches the fallback")
    void successful_call() {
        var executor = executor(policy(true, true));

        String result = executor.execute(idempotent(), () -> "ok", failure -> "FALLBACK");

        assertThat(result).isEqualTo("ok");
    }

    // ------------------------------------------------------------ 2. failure

    @Test
    @DisplayName("a failing call answers with the fallback, and the fallback sees the cause")
    void failure_falls_back() {
        var executor = executor(policy(false, true));

        String result = executor.execute(idempotent(),
            () -> { throw transportFailure(); },
            failure -> "FALLBACK:" + failure.getClass().getSimpleName());

        assertThat(result).isEqualTo("FALLBACK:ResourceAccessException");
    }

    // -------------------------------------------------------------- 3. retry

    @Test
    @DisplayName("an idempotent call retries a transport failure up to the configured attempts")
    void idempotent_call_retries() {
        var executor = executor(policy(true, true));
        AtomicInteger attempts = new AtomicInteger();

        executor.execute(idempotent(),
            () -> { attempts.incrementAndGet(); throw transportFailure(); },
            failure -> "FALLBACK");

        assertThat(attempts).hasValue(3);
    }

    @Test
    @DisplayName("a retried call that recovers returns the success, not the fallback")
    void retry_recovers() {
        var executor = executor(policy(true, true));
        AtomicInteger attempts = new AtomicInteger();

        String result = executor.execute(idempotent(),
            () -> {
                if (attempts.incrementAndGet() < 3) throw transportFailure();
                return "ok";
            },
            failure -> "FALLBACK");

        assertThat(result).isEqualTo("ok");
        assertThat(attempts).hasValue(3);
    }

    // ----------------------------------------------- 4. non-idempotent calls

    @Test
    @DisplayName("a non-idempotent call is never retried — a timed-out capture may have taken the money")
    void non_idempotent_call_is_not_retried() {
        var executor = executor(policy(true, true));
        AtomicInteger attempts = new AtomicInteger();

        executor.execute(OutboundCall.nonIdempotent(INTEGRATION, "provider-a", "capture"),
            () -> { attempts.incrementAndGet(); throw transportFailure(); },
            failure -> "FALLBACK");

        assertThat(attempts).hasValue(1);
    }

    @Test
    @DisplayName("an integration may opt out of idempotent-only, and then non-idempotent calls do retry")
    void non_idempotent_retries_when_integration_opts_out() {
        var executor = executor(policy(true, false));
        AtomicInteger attempts = new AtomicInteger();

        executor.execute(OutboundCall.nonIdempotent(INTEGRATION, "provider-a", "notify"),
            () -> { attempts.incrementAndGet(); throw transportFailure(); },
            failure -> "FALLBACK");

        assertThat(attempts).hasValue(3);
    }

    @Test
    @DisplayName("a 4xx is never retried — a declined card retried three times is three declines")
    void business_rejection_is_not_retried() {
        var executor = executor(policy(true, true));
        AtomicInteger attempts = new AtomicInteger();

        executor.execute(idempotent(),
            () -> {
                attempts.incrementAndGet();
                throw HttpClientErrorException.create(
                    org.springframework.http.HttpStatus.PAYMENT_REQUIRED,
                    "declined", org.springframework.http.HttpHeaders.EMPTY, new byte[0], null);
            },
            failure -> "DECLINED");

        assertThat(attempts).hasValue(1);
    }

    // ----------------------------------------------------- 5-7. the breaker

    @Test
    @DisplayName("repeated failures open the breaker, and further calls never reach the provider")
    void breaker_opens_and_short_circuits() {
        var policy = policy(false, true);   // retry off, so one call is one failure
        var executor = executor(policy);
        AtomicInteger reached = new AtomicInteger();

        for (int i = 0; i < 4; i++) {
            executor.execute(idempotent(),
                () -> { reached.incrementAndGet(); throw transportFailure(); },
                failure -> "FALLBACK");
        }
        assertThat(reached).hasValue(4);

        String result = executor.execute(idempotent(),
            () -> { reached.incrementAndGet(); return "ok"; },
            failure -> "FALLBACK:" + failure.getClass().getSimpleName());

        // Short-circuited: the supplier was not invoked a fifth time.
        assertThat(reached).hasValue(4);
        assertThat(result).isEqualTo("FALLBACK:CallNotPermittedException");
    }

    @Test
    @DisplayName("after the wait duration the breaker half-opens, and a success closes it")
    void breaker_half_opens_then_closes() throws Exception {
        var executor = executor(policy(false, true));
        for (int i = 0; i < 4; i++) {
            executor.execute(idempotent(), () -> { throw transportFailure(); }, f -> "FALLBACK");
        }

        // Wait past waitDurationInOpenState (200ms) so it admits trial calls.
        Thread.sleep(300);

        // permittedNumberOfCallsInHalfOpenState is 2: both must succeed to close.
        assertThat(executor.execute(idempotent(), () -> "ok", f -> "FALLBACK")).isEqualTo("ok");
        assertThat(executor.execute(idempotent(), () -> "ok", f -> "FALLBACK")).isEqualTo("ok");

        // Closed again: a normal call goes straight through.
        assertThat(executor.execute(idempotent(), () -> "ok", f -> "FALLBACK")).isEqualTo("ok");
    }

    // ------------------------------------------------- 8. breaker isolation

    @Test
    @DisplayName("one failing provider does not open another's breaker — the case a shared breaker breaks")
    void breakers_are_isolated_per_remote_system() {
        var executor = executor(policy(false, true));
        OutboundCall failing = OutboundCall.idempotent(INTEGRATION, "provider-a", "authorize");
        OutboundCall healthy = OutboundCall.idempotent(INTEGRATION, "provider-b", "authorize");

        for (int i = 0; i < 4; i++) {
            executor.execute(failing, () -> { throw transportFailure(); }, f -> "FALLBACK");
        }

        // provider-a is open...
        assertThat(executor.execute(failing, () -> "ok", f -> "OPEN")).isEqualTo("OPEN");
        // ...and provider-b, a different remote system, is untouched.
        assertThat(executor.execute(healthy, () -> "ok", f -> "OPEN")).isEqualTo("ok");
    }

    // -------------------------------------------------------- 9. timeout

    @Test
    @DisplayName("with a time limiter enabled, a slow call is abandoned at the limit")
    void time_limiter_bounds_a_slow_call() {
        var policy = policy(false, true);
        policy.getDefaults().setTimeLimiterEnabled(true);
        var executor = executor(policy);

        String result = executor.execute(idempotent(),
            () -> {
                try { Thread.sleep(2_000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                return "too-late";
            },
            failure -> "TIMEOUT");

        assertThat(result).isEqualTo("TIMEOUT");
    }

    @Test
    @DisplayName("with no time limiter, the call is bounded by the client's own socket timeout instead")
    void time_limiter_is_opt_in() {
        var executor = executor(policy(false, true));   // time limiter off by default

        String result = executor.execute(idempotent(), () -> "ok", failure -> "TIMEOUT");

        assertThat(result).isEqualTo("ok");
    }

    // -------------------------------------------------------- 10. bulkhead

    @Test
    @DisplayName("the bulkhead caps concurrent calls to one provider so it cannot exhaust the pool")
    void bulkhead_rejects_beyond_its_limit() throws Exception {
        var executor = executor(policy(false, true));
        CountDownLatch admitted = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(4);
        AtomicInteger rejected = new AtomicInteger();

        try {
            // maxConcurrentCalls is 2: occupy both.
            for (int i = 0; i < 2; i++) {
                pool.submit(() -> executor.execute(idempotent(), () -> {
                    admitted.countDown();
                    try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return "held";
                }, f -> "REJECTED"));
            }
            assertThat(admitted.await(5, TimeUnit.SECONDS)).isTrue();

            // A third concurrent call is refused rather than queued.
            String result = executor.execute(idempotent(), () -> "ok",
                f -> { rejected.incrementAndGet(); return "REJECTED"; });

            assertThat(result).isEqualTo("REJECTED");
            assertThat(rejected).hasValue(1);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    // ------------------------------------------- 11. never a fake success

    @Test
    @DisplayName("the layer never invents a success — an unreachable provider always reaches the fallback")
    void failure_is_never_converted_to_success() {
        var executor = executor(policy(true, true));

        for (int i = 0; i < 10; i++) {
            String result = executor.execute(idempotent(),
                () -> { throw transportFailure(); },
                failure -> "NOT_SUCCESS");
            assertThat(result).isEqualTo("NOT_SUCCESS");
        }
    }

    // ------------------------------------------------------ 12. metrics

    @Test
    @DisplayName("breaker state and call counts are observable, which is what alerting hangs off")
    void metrics_are_recorded() {
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(Map.of(INTEGRATION,
            CircuitBreakerConfig.custom().slidingWindowSize(4).minimumNumberOfCalls(4)
                .failureRateThreshold(50).build()));
        var executor = new ResilientHttpExecutor(registry, RetryRegistry.ofDefaults(),
            BulkheadRegistry.ofDefaults(), TimeLimiterRegistry.ofDefaults(),
            policy(false, true), Executors.newScheduledThreadPool(1));

        executor.execute(idempotent(), () -> "ok", f -> "FALLBACK");
        executor.execute(idempotent(), () -> { throw transportFailure(); }, f -> "FALLBACK");

        CircuitBreaker breaker = registry.circuitBreaker("payment-provider-a");
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
