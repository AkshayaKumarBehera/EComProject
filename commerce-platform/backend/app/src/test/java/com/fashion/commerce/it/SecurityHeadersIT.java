package com.fashion.commerce.it;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * This origin serves JSON to two separate Angular deployments and nothing
 * else — see {@code SecurityConfig}'s own comment on why "load nothing" is
 * the correct Content-Security-Policy for the whole API rather than a
 * per-route concession.
 */
@AutoConfigureMockMvc
class SecurityHeadersIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    @DisplayName("every response carries a locked-down CSP and referrer policy")
    void locked_down_headers_on_every_response() throws Exception {
        mvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Security-Policy",
                "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    @DisplayName("HSTS is sent over HTTPS")
    void hsts_over_https() throws Exception {
        mvc.perform(get("/actuator/health").secure(true))
            .andExpect(header().string("Strict-Transport-Security",
                "max-age=31536000 ; includeSubDomains"));
    }
}
