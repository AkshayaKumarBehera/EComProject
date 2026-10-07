package com.fashion.commerce.it;

import com.fashion.commerce.user.api.CaptchaVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The captcha at registration, through the real filter chain.
 *
 * <p>A stand-in verifier plays the provider (token {@code good} passes,
 * {@code bad} fails, {@code down} is an outage), so these assert the platform's
 * own rule: required exactly when the store's flag is on, checked before an OTP
 * is sent, and closed whenever the check cannot be made.
 */
@AutoConfigureMockMvc
class RegistrationCaptchaIT extends AbstractIntegrationTest {

    @TestConfiguration
    static class StandInProvider {
        @Bean
        CaptchaVerifier captchaVerifier() {
            return new CaptchaVerifier() {
                @Override public String provider() { return "turnstile"; }
                @Override public String siteKey() { return "test-site-key"; }
                @Override public Outcome verify(String token) {
                    return switch (token) {
                        case "good" -> Outcome.PASSED;
                        case "down" -> Outcome.UNAVAILABLE;
                        default -> Outcome.FAILED;
                    };
                }
            };
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CAP-STORE");
    }

    private void captchaRequired(boolean on) {
        jdbc.update("UPDATE store SET captcha_check_enabled = ? WHERE id = ?", on, storeId);
    }

    private MockHttpServletRequestBuilder inStore(MockHttpServletRequestBuilder request) {
        return request.header("X-Store", "CAP-STORE").contentType(MediaType.APPLICATION_JSON);
    }

    private int otpsSent() {
        return jdbc.queryForObject(
            "SELECT count(*) FROM outbox_event WHERE event_type = 'OtpRequested'", Integer.class);
    }

    private static String otpRequest(String token) {
        return token == null ? "{\"phone\":\"9800000010\"}"
            : "{\"phone\":\"9800000010\",\"captchaToken\":\"%s\"}".formatted(token);
    }

    @Test
    @DisplayName("with the store's flag off, registration needs no captcha and the widget is not offered")
    void off_by_default() throws Exception {
        captchaRequired(false);

        mvc.perform(inStore(get("/auth/captcha")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.required").value(false));
        mvc.perform(inStore(post("/auth/register/otp")).content(otpRequest(null)))
            .andExpect(status().isAccepted());
    }

    @Test
    @DisplayName("with the flag on, the storefront is told the provider and the public site key")
    void widget_is_described() throws Exception {
        captchaRequired(true);

        mvc.perform(inStore(get("/auth/captcha")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.required").value(true))
            .andExpect(jsonPath("$.provider").value("turnstile"))
            .andExpect(jsonPath("$.siteKey").value("test-site-key"));
    }

    @Test
    @DisplayName("with the flag on, a solved challenge sends the OTP")
    void solved_challenge() throws Exception {
        captchaRequired(true);
        int before = otpsSent();

        mvc.perform(inStore(post("/auth/register/otp")).content(otpRequest("good")))
            .andExpect(status().isAccepted());
        org.assertj.core.api.Assertions.assertThat(otpsSent()).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("with the flag on, no token or a wrong one is a 400 and no OTP is sent")
    void missing_or_wrong_token() throws Exception {
        captchaRequired(true);
        int before = otpsSent();

        mvc.perform(inStore(post("/auth/register/otp")).content(otpRequest(null)))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("captcha.required"));
        mvc.perform(inStore(post("/auth/register/otp")).content(otpRequest("bad")))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("captcha.failed"));

        org.assertj.core.api.Assertions.assertThat(otpsSent())
            .as("the SMS is what an automated run costs, so none went out").isEqualTo(before);
    }

    @Test
    @DisplayName("with the flag on, a provider outage is a 503 and no OTP is sent")
    void outage_fails_closed() throws Exception {
        captchaRequired(true);
        int before = otpsSent();

        mvc.perform(inStore(post("/auth/register/otp")).content(otpRequest("down")))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("captcha.unavailable"));
        org.assertj.core.api.Assertions.assertThat(otpsSent()).isEqualTo(before);
    }

    @Test
    @DisplayName("a request that names no store cannot skip the check by omitting it")
    void no_store_no_bypass() throws Exception {
        captchaRequired(true);

        mvc.perform(post("/auth/register/otp").contentType(MediaType.APPLICATION_JSON)
                .content(otpRequest(null)))
            .andExpect(status().isBadRequest());
    }
}
