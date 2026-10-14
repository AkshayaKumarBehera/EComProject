package com.fashion.commerce.integration.captcha;

import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.ExternalApiResilienceProperties;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.user.api.CaptchaVerifier.Outcome;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * The captcha adapter against a mocked provider: what it asks, and what it
 * does with each kind of answer — including the ones a healthy provider never
 * gives, which are the ones that decide whether a captcha can be bypassed.
 */
class SiteVerifyCaptchaVerifierTest {

    private static final String URL = "https://captcha.example/siteverify";
    private static final String SECRET = "s3cret-value";

    private static final ExternalApiEndpointResolver ENDPOINTS = new ExternalApiEndpointResolver() {
        @Override public URI resolve(String integration) { return URI.create(URL); }
        @Override public boolean isMocked(String integration) { return false; }
    };

    /** Retry enabled, like production: the no-retry behaviour must come from the call, not the test. */
    private static ResilientHttpExecutor executor() {
        ExternalApiResilienceProperties policy = new ExternalApiResilienceProperties();
        policy.getDefaults().setRetryEnabled(true);
        return new ResilientHttpExecutor(CircuitBreakerRegistry.ofDefaults(), RetryRegistry.ofDefaults(),
            BulkheadRegistry.ofDefaults(), TimeLimiterRegistry.ofDefaults(), policy,
            Executors.newSingleThreadScheduledExecutor());
    }

    private record Fixture(SiteVerifyCaptchaVerifier verifier, MockRestServiceServer server) {}

    private static Fixture with(CaptchaProvider provider) {
        RestTemplate http = new RestTemplateBuilder().build();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        return new Fixture(new SiteVerifyCaptchaVerifier(http, executor(), ENDPOINTS, provider,
            "site-key-1", SECRET), server);
    }

    @Test
    @DisplayName("a solved challenge passes, and the provider is asked with the secret and the token")
    void passes() {
        Fixture f = with(CaptchaProvider.TURNSTILE);
        f.server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().string(org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.containsString("secret=" + SECRET),
                org.hamcrest.Matchers.containsString("response=the-token"))))
            .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));

        assertThat(f.verifier.verify("the-token")).isEqualTo(Outcome.PASSED);
        f.server.verify();
    }

    @Test
    @DisplayName("a wrong or expired token is FAILED, so the shopper can try again")
    void failed_token() {
        Fixture f = with(CaptchaProvider.RECAPTCHA);
        f.server.expect(requestTo(URL)).andRespond(withSuccess(
            "{\"success\":false,\"error-codes\":[\"invalid-input-response\"]}", MediaType.APPLICATION_JSON));

        assertThat(f.verifier.verify("stale")).isEqualTo(Outcome.FAILED);
    }

    @Test
    @DisplayName("a refused secret is UNAVAILABLE, not FAILED: it is our fault, not the shopper's")
    void our_credentials_refused() {
        Fixture f = with(CaptchaProvider.HCAPTCHA);
        f.server.expect(requestTo(URL)).andRespond(withSuccess(
            "{\"success\":false,\"error-codes\":[\"invalid-input-secret\"]}", MediaType.APPLICATION_JSON));

        // FAILED would tell every real customer they are a bot until someone noticed.
        assertThat(f.verifier.verify("any-token")).isEqualTo(Outcome.UNAVAILABLE);
    }

    @Test
    @DisplayName("a provider outage is UNAVAILABLE — never passed")
    void outage_never_passes() {
        Fixture f = with(CaptchaProvider.TURNSTILE);
        f.server.expect(requestTo(URL)).andRespond(withServerError());

        assertThat(f.verifier.verify("the-token")).isEqualTo(Outcome.UNAVAILABLE);
    }

    @Test
    @DisplayName("an empty or unreadable answer is UNAVAILABLE — never passed")
    void junk_answer_never_passes() {
        Fixture empty = with(CaptchaProvider.TURNSTILE);
        empty.server.expect(requestTo(URL)).andRespond(withSuccess("", MediaType.APPLICATION_JSON));
        assertThat(empty.verifier.verify("t")).isEqualTo(Outcome.UNAVAILABLE);

        Fixture html = with(CaptchaProvider.TURNSTILE);
        html.server.expect(requestTo(URL)).andRespond(withSuccess("<html>gateway</html>", MediaType.TEXT_HTML));
        assertThat(html.verifier.verify("t")).isEqualTo(Outcome.UNAVAILABLE);
    }

    @Test
    @DisplayName("a response with no success field is not a pass")
    void missing_success_is_not_a_pass() {
        Fixture f = with(CaptchaProvider.TURNSTILE);
        f.server.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(f.verifier.verify("t")).isEqualTo(Outcome.FAILED);
    }

    @Test
    @DisplayName("a blank token is FAILED without calling the provider at all")
    void blank_token_makes_no_call() {
        Fixture f = with(CaptchaProvider.TURNSTILE);   // no expectation: any request fails the test

        assertThat(f.verifier.verify(null)).isEqualTo(Outcome.FAILED);
        assertThat(f.verifier.verify("   ")).isEqualTo(Outcome.FAILED);
        f.server.verify();
    }

    @Test
    @DisplayName("a failing call is made once: a single-use token must not be retried")
    void never_retried() {
        Fixture f = with(CaptchaProvider.TURNSTILE);
        f.server.expect(ExpectedCount.once(), requestTo(URL)).andRespond(withServerError());

        assertThat(f.verifier.verify("the-token")).isEqualTo(Outcome.UNAVAILABLE);
        f.server.verify();   // a second request would have failed the expectation above
    }

    @Test
    @DisplayName("hCaptcha is also sent the site key; the others are not")
    void site_key_only_for_hcaptcha() {
        Fixture h = with(CaptchaProvider.HCAPTCHA);
        h.server.expect(requestTo(URL)).andExpect(content().string(
                org.hamcrest.Matchers.containsString("sitekey=site-key-1")))
            .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));
        assertThat(h.verifier.verify("t")).isEqualTo(Outcome.PASSED);
        h.server.verify();

        Fixture t = with(CaptchaProvider.TURNSTILE);
        t.server.expect(requestTo(URL)).andExpect(content().string(
                org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sitekey"))))
            .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));
        assertThat(t.verifier.verify("t")).isEqualTo(Outcome.PASSED);
        t.server.verify();
    }

    @Test
    @DisplayName("each provider has its own integration entry, and the widget is told its name")
    void providers() {
        assertThat(CaptchaProvider.TURNSTILE.integration()).isEqualTo("captcha-turnstile");
        assertThat(CaptchaProvider.from("ReCaptcha")).isEqualTo(CaptchaProvider.RECAPTCHA);
        assertThat(with(CaptchaProvider.HCAPTCHA).verifier.provider()).isEqualTo("hcaptcha");
        assertThat(with(CaptchaProvider.HCAPTCHA).verifier.siteKey()).isEqualTo("site-key-1");
        assertThatThrownBy(() -> CaptchaProvider.from("friendlycaptcha"))
            .hasMessageContaining("none, recaptcha, hcaptcha or turnstile");
    }

    @Test
    @DisplayName("a provider named without keys stops startup, naming the settings")
    void half_configured_is_refused() {
        CaptchaConfiguration config = new CaptchaConfiguration();
        assertThatThrownBy(() -> config.captchaVerifier(new RestTemplateBuilder(), executor(), ENDPOINTS,
                "turnstile", "", "", Duration.ofSeconds(1), Duration.ofSeconds(1)))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("COMMERCE_CAPTCHA_SITE_KEY");
        assertThatThrownBy(() -> config.captchaVerifier(new RestTemplateBuilder(), executor(), ENDPOINTS,
                "solvemedia", "k", "s", Duration.ofSeconds(1), Duration.ofSeconds(1)))
            .hasMessageContaining("none, recaptcha, hcaptcha or turnstile");
        assertThat(config.captchaVerifier(new RestTemplateBuilder(), executor(), ENDPOINTS,
                "turnstile", "k", "s", Duration.ofSeconds(1), Duration.ofSeconds(1)).provider())
            .isEqualTo("turnstile");
    }
}
