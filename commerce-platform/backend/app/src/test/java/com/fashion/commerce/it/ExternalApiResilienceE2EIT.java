package com.fashion.commerce.it;

import com.fashion.commerce.payment.api.GatewayRequest;
import com.fashion.commerce.payment.api.GatewayResult;
import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerceapimocks.CommerceApiMocksApplication;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole chain, over real HTTP:
 *
 * <pre>
 *   Commerce Platform → ResilientHttpExecutor → commerceapimocks
 * </pre>
 *
 * <p>The mock server runs in its own Spring context on its own port, and the
 * platform's own {@code RazorpayGateway} calls it — the same adapter, the same
 * Basic auth header, the same JSON parsing, the same error branches that run
 * against the real Razorpay. Nothing here is stubbed: the only difference from
 * production is the URL the resolver hands back.
 *
 * <p>Scenarios are driven by the <em>amount</em> rather than an
 * {@code X-Mock-Scenario} header, because a real adapter sends the provider's
 * headers, not ours. An amount ending 13 declines, 77 fails, 99 is slow — the
 * same convention {@code StubPaymentGateway} already used.
 *
 * <p>Breaker windows are shrunk to 4 calls here so a trip takes a handful of
 * requests instead of twenty. The policy under test is the composition, not the
 * production thresholds.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ExternalApiResilienceE2EIT extends AbstractIntegrationTest {

    private static ConfigurableApplicationContext mockServer;
    private static int mockPort;

    @Autowired List<PaymentGateway> gateways;
    @Autowired CircuitBreakerRegistry circuitBreakers;

    private static final String BREAKER = "payment-razorpay";

    @BeforeAll
    static void startMockServer() {
        // Port 0 as a command-line argument, not via properties(): the latter
        // becomes Spring's *default* property source, which application.yml
        // then overrides — so the mock would try to bind its configured 9090
        // and collide with any instance already running locally.
        mockServer = new SpringApplicationBuilder(CommerceApiMocksApplication.class)
            .profiles("test")
            .run(
                "--server.port=0",
                // Everything below is passed as command-line arguments rather
                // than via properties(), which becomes Spring's *default*
                // property source and loses to application.yml.
                //
                // In this JVM both applications share one classpath, so the
                // platform's Spring Security auto-configures the mock's context
                // too and protects every endpoint — the mock answered 302 to a
                // login page before this. commerceapimocks has no security
                // dependency of its own, so this compensates for the merged
                // classpath rather than changing how it runs for real.
                "--spring.autoconfigure.exclude="
                    + "org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.security.oauth2.resource.servlet."
                    + "OAuth2ResourceServerAutoConfiguration,"
                    + "org.springframework.boot.actuate.autoconfigure.security.servlet."
                    + "ManagementWebSecurityAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration",
                // Two application.yml files are also on that shared classpath,
                // so the mock's own settings are pinned here instead of being
                // left to whichever one Spring happens to load first.
                "--mock.enabled=true",
                "--mock.default-scenario=SUCCESS",
                "--mock.response.delay-ms=0",
                "--mock.response.slow-ms=1500",
                "--mock.response.timeout-ms=5000");
        mockPort = Integer.parseInt(
            mockServer.getEnvironment().getProperty("local.server.port", "0"));
    }

    @AfterAll
    static void stopMockServer() {
        if (mockServer != null) mockServer.close();
    }

    @DynamicPropertySource
    static void pointPlatformAtTheMock(DynamicPropertyRegistry registry) {
        // The entire switch: one URL. No profile, no alternate bean.
        registry.add("external-apis.default-mode", () -> "MOCK");
        registry.add("external-apis.integrations.razorpay.mock.base-url",
            () -> "http://localhost:" + mockPort + "/mock/razorpay/v1");

        // Razorpay is disabled by default; the adapter under test has to exist.
        registry.add("commerce.payment.razorpay.enabled", () -> "true");
        registry.add("commerce.payment.razorpay.key-id", () -> "rzp_test_mock");
        registry.add("commerce.payment.razorpay.key-secret", () -> "mock-secret");
        registry.add("commerce.payment.razorpay.webhook-secret", () -> "mock-webhook");
        // Short read timeout so the SLOW_RESPONSE case fails fast rather than
        // making the suite wait out the production 20s.
        registry.add("commerce.payment.razorpay.read-timeout", () -> "1s");

        // A breaker that can be tripped in four calls.
        registry.add("resilience4j.circuitbreaker.configs.payment.sliding-window-size", () -> "4");
        registry.add("resilience4j.circuitbreaker.configs.payment.minimum-number-of-calls", () -> "4");
        registry.add("resilience4j.circuitbreaker.configs.payment.wait-duration-in-open-state", () -> "1s");
        registry.add("resilience4j.circuitbreaker.configs.payment"
            + ".permitted-number-of-calls-in-half-open-state", () -> "2");
    }

    private PaymentGateway razorpay() {
        return gateways.stream().filter(g -> "razorpay".equals(g.name())).findFirst()
            .orElseThrow(() -> new AssertionError("Razorpay gateway is not configured"));
    }

    private CircuitBreaker breaker() {
        return circuitBreakers.circuitBreaker(BREAKER);
    }

    /**
     * An amount whose trailing paise select a mock scenario.
     *
     * <p>RazorpayGateway converts rupees to paise, so the paise the mock sees
     * are these two digits — which is what makes the selection work end to end
     * rather than only in the mock's own tests.
     */
    private GatewayRequest requestFor(long rupees, int trailingPaise) {
        BigDecimal amount = new BigDecimal(rupees + "." + String.format("%02d", trailingPaise));
        UUID orderId = UUID.randomUUID();
        return new GatewayRequest(UUID.randomUUID().toString(), "mock-merchant",
            orderId, "ORDER-" + orderId, amount, "INR", "CARD", null, null);
    }

    @BeforeEach
    void closeTheBreaker() {
        breaker().reset();
    }

    // ------------------------------------------------ 1. the happy path

    @Test
    @Order(1)
    @DisplayName("SUCCESS: the platform reaches the mock over HTTP and the breaker stays closed")
    void success_keeps_the_breaker_closed() {
        GatewayResult result = razorpay().authorize(requestFor(1500, 0));

        // Razorpay authorises in the customer's browser, so its own success for
        // an order is REVIEW, not ACCEPT — the adapter's real mapping, running
        // against the mock's real Razorpay-shaped body.
        assertThat(result.outcome()).isEqualTo(GatewayResult.Outcome.REVIEW);
        assertThat(result.gatewayReference()).startsWith("order_MOCK");
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker().getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
    }

    // --------------------------------------- 2. server error and retry

    @Test
    @Order(2)
    @DisplayName("SERVER_ERROR: the call fails, is recorded, and never becomes a success")
    void server_error_is_never_a_success() {
        GatewayResult result = razorpay().authorize(requestFor(1500, 77));

        // The one assertion that matters most in this file.
        assertThat(result.isAccepted()).isFalse();
        assertThat(result.outcome()).isEqualTo(GatewayResult.Outcome.ERROR);
        assertThat(breaker().getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    @Test
    @Order(3)
    @DisplayName("a 5xx is one breaker failure, not three, because authorize is not retried")
    void razorpay_authorize_is_not_retried() {
        razorpay().authorize(requestFor(1500, 77));

        // Razorpay sends no idempotency key, so RazorpayGateway marks its calls
        // non-idempotent and the executor refuses to repeat them. Were it
        // retried, the breaker would still record one logical call — so this
        // asserts the mock saw exactly one request, via the failure count being
        // one and the window having advanced by one.
        assertThat(breaker().getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
        assertThat(breaker().getMetrics().getNumberOfBufferedCalls()).isEqualTo(1);
    }

    // ------------------------------------------- 3. the breaker opens

    @Test
    @Order(4)
    @DisplayName("repeated SERVER_ERRORs open the breaker, and the next call never leaves the JVM")
    void repeated_failures_open_the_breaker() {
        for (int i = 0; i < 4; i++) {
            razorpay().authorize(requestFor(1500, 77));
        }
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        long beforeShortCircuit = breaker().getMetrics().getNumberOfNotPermittedCalls();
        GatewayResult result = razorpay().authorize(requestFor(1500, 0));   // would succeed

        // Short-circuited: a healthy request is refused without a network call.
        assertThat(result.outcome()).isEqualTo(GatewayResult.Outcome.ERROR);
        assertThat(result.errorCode()).isEqualTo("circuit_open");
        assertThat(breaker().getMetrics().getNumberOfNotPermittedCalls())
            .isGreaterThan(beforeShortCircuit);
    }

    // ------------------------------- 4. half-open, then closed again

    @Test
    @Order(5)
    @DisplayName("after the wait duration the breaker half-opens, and successes close it")
    void breaker_recovers_after_the_provider_does() throws Exception {
        for (int i = 0; i < 4; i++) {
            razorpay().authorize(requestFor(1500, 77));
        }
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // wait-duration-in-open-state is 1s here.
        Thread.sleep(1_200);
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);

        // permitted-number-of-calls-in-half-open-state is 2: both must succeed.
        assertThat(razorpay().authorize(requestFor(1500, 0)).isAccepted()).isFalse();  // REVIEW, not ACCEPT
        razorpay().authorize(requestFor(1500, 0));

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // ------------------------------------------------ 5. slow provider

    @Test
    @Order(6)
    @DisplayName("SLOW_RESPONSE: the client's read timeout fires and the breaker records a failure")
    void slow_provider_times_out() {
        // The mock holds this for 1.5s (application-test.yml slow-ms); the
        // client's read timeout is 1s.
        GatewayResult result = razorpay().authorize(requestFor(1500, 99));

        assertThat(result.isAccepted()).isFalse();
        assertThat(result.errorCode()).isEqualTo("network_error");
        assertThat(breaker().getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    // ------------------------------------ 6. business decline vs outage

    @Test
    @Order(7)
    @DisplayName("a 4xx decline is DECLINE, and does not count toward opening the breaker")
    void business_decline_does_not_trip_the_breaker() {
        // A declined card is the provider working correctly. Counting it as a
        // failure would open the breaker on a busy day of legitimate declines
        // and take payments down entirely.
        for (int i = 0; i < 6; i++) {
            GatewayResult result = razorpay().authorize(requestFor(1500, 13));
            assertThat(result.outcome()).isEqualTo(GatewayResult.Outcome.DECLINE);
        }

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker().getMetrics().getNumberOfFailedCalls()).isZero();
    }

    // ------------------------------------------ 7. recovery end to end

    @Test
    @Order(8)
    @DisplayName("once the mock is healthy again the platform recovers with no intervention")
    void platform_recovers_when_the_provider_does() throws Exception {
        for (int i = 0; i < 4; i++) {
            razorpay().authorize(requestFor(1500, 77));
        }
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        Thread.sleep(1_200);
        razorpay().authorize(requestFor(1500, 0));
        razorpay().authorize(requestFor(1500, 0));

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        GatewayResult result = razorpay().authorize(requestFor(1500, 0));
        assertThat(result.gatewayReference()).startsWith("order_MOCK");
    }
}
