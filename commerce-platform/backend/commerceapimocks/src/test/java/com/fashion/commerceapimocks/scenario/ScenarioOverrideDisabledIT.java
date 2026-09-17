package com.fashion.commerceapimocks.scenario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Request-driven scenario selection must be off unless an environment opts in.
 *
 * <p>Runs with no profile, so {@code mock.allow-request-scenario-override}
 * keeps its default of {@code false}. This is the security boundary of the
 * whole server: with the header honoured, any caller can make a payment
 * provider return 500 on demand. A test that only ever ran under the
 * {@code test} profile would never notice the flag had stopped working.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ScenarioOverrideDisabledIT {

    @Autowired MockMvc mvc;

    @Test
    @DisplayName("the scenario header is ignored where override is disabled")
    void header_is_ignored_by_default() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":150000,\"currency\":\"INR\",\"receipt\":\"R-1\"}")
                .header("X-Mock-Scenario", "SERVER_ERROR"))
            // Configured SUCCESS wins: the header cannot force a failure here.
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("created"));
    }

    @Test
    @DisplayName("the status endpoint says plainly that override is off")
    void status_reports_override_disabled() throws Exception {
        mvc.perform(get("/mock-api/status"))
            .andExpect(jsonPath("$.requestScenarioOverrideAllowed").value(false));

        mvc.perform(get("/mock-api/scenarios"))
            .andExpect(jsonPath("$.overrideHeader").value("disabled in this environment"));
    }
}
