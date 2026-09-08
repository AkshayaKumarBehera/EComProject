package com.fashion.commerce.it;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The coarse, whole-API cap ahead of everything else — see
 * {@code RateLimitFilter}'s own class comment for why it is a fixed window,
 * in-memory and per-instance rather than a distributed, exact one.
 */
@AutoConfigureMockMvc
class RateLimitFilterIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    @DisplayName("a client is throttled once it crosses the configured cap, and a different client is not")
    void throttles_a_single_client_past_its_cap() throws Exception {
        // The real, configured default (300/minute) rather than a lowered
        // test-only value: this test's own client key is unique, so it starts
        // at zero regardless of what every other test does against its own
        // default, header-less key on the shared context.
        String attacker = "203.0.113.9";
        for (int i = 0; i < 300; i++) {
            mvc.perform(get("/storefront/v1/stores").header("X-Forwarded-For", attacker))
                .andReturn();
        }

        var throttled = mvc.perform(get("/storefront/v1/stores").header("X-Forwarded-For", attacker))
            .andReturn();
        assertThat(throttled.getResponse().getStatus()).isEqualTo(429);
        assertThat(throttled.getResponse().getContentType()).isEqualTo("application/problem+json");
        assertThat(throttled.getResponse().getContentAsString()).contains("rate_limited");

        var otherClient = mvc.perform(get("/storefront/v1/stores").header("X-Forwarded-For", "198.51.100.4"))
            .andReturn();
        assertThat(otherClient.getResponse().getStatus()).isNotEqualTo(429);
    }

    @Test
    @DisplayName("a health check is never throttled")
    void health_check_is_exempt() throws Exception {
        String prober = "203.0.113.20";
        for (int i = 0; i < 20; i++) {
            mvc.perform(get("/actuator/health").header("X-Forwarded-For", prober))
                .andReturn();
        }
        var stillOk = mvc.perform(get("/actuator/health").header("X-Forwarded-For", prober)).andReturn();
        assertThat(stillOk.getResponse().getStatus()).isEqualTo(200);
    }
}
