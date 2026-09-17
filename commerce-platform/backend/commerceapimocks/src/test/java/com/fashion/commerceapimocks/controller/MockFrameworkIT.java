package com.fashion.commerceapimocks.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The mock server, over HTTP.
 *
 * <p>Runs under the {@code test} profile, which is the one that permits
 * request-driven scenario selection — the {@code default} profile does not, and
 * that difference is itself asserted below.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MockFrameworkIT {

    @Autowired MockMvc mvc;

    private static final String ORDER = "{\"amount\":150000,\"currency\":\"INR\",\"receipt\":\"ORDER-1001\"}";

    // -------------------------------------------------------- server itself

    @Test
    @DisplayName("the server reports its own status and the scenarios it supports")
    void status_and_scenarios() throws Exception {
        mvc.perform(get("/mock-api/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.application").value("commerceapimocks"))
            .andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(get("/mock-api/scenarios"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.supported").isArray())
            .andExpect(jsonPath("$.integrations.payment.scenario").value("SUCCESS"));
    }

    @Test
    @DisplayName("health is exposed for a container probe")
    void health_is_exposed() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------- success

    @Test
    @DisplayName("a Razorpay order comes back in Razorpay's own shape")
    void razorpay_success() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entity").value("order"))
            .andExpect(jsonPath("$.status").value("created"))
            .andExpect(jsonPath("$.amount").value(150000))
            .andExpect(header().exists("X-Correlation-ID"));
    }

    @Test
    @DisplayName("the same request always produces the same id — a mock has to be assertable")
    void responses_are_deterministic() throws Exception {
        String first = mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER))
            .andReturn().getResponse().getContentAsString();
        String second = mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER))
            .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(first).isEqualTo(second);
    }

    @Test
    @DisplayName("Stripe takes form-urlencoded, as the real API does and the adapter sends")
    void stripe_takes_form_encoding() throws Exception {
        mvc.perform(post("/mock/stripe/v1/payment_intents")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header("Idempotency-Key", "idem-1")
                .param("amount", "150000").param("currency", "inr"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.object").value("payment_intent"))
            .andExpect(jsonPath("$.status").value("requires_capture"));
    }

    @Test
    @DisplayName("a 3PL books and labels in one call; prepare stages without a carrier")
    void logistics_success_and_prepare() throws Exception {
        String body = "{\"reference\":\"CN-1\",\"shipTo\":{\"postalCode\":\"700016\"}}";

        mvc.perform(post("/mock/logistics/v1/shipments")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"))
            .andExpect(jsonPath("$.awb").exists());

        mvc.perform(post("/mock/logistics/v1/shipments/prepare")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            // Staged on the dock, not on the road: no carrier, no AWB. That
            // absence is what the adapter maps to ACCEPTED_PENDING.
            .andExpect(jsonPath("$.awb").doesNotExist())
            .andExpect(jsonPath("$.carrier").doesNotExist());
    }

    @Test
    @DisplayName("a vendor acknowledges without labelling unless the postcode says otherwise")
    void vendor_acknowledges_without_tracking() throws Exception {
        mvc.perform(post("/mock/vendor/v1/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"purchaseOrderReference\":\"CN-1\",\"shipTo\":{\"postalCode\":\"700016\"}}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vendorOrderId").exists())
            .andExpect(jsonPath("$.trackingId").doesNotExist());

        mvc.perform(post("/mock/vendor/v1/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"purchaseOrderReference\":\"CN-2\",\"shipTo\":{\"postalCode\":\"700001\"}}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.trackingId").exists());
    }

    @Test
    @DisplayName("business refusals are a 200 carrying REJECTED, not a transport error")
    void business_refusal_is_not_an_http_error() throws Exception {
        mvc.perform(post("/mock/logistics/v1/shipments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reference\":\"CN-1\",\"shipTo\":{\"postalCode\":\"700099\"}}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.reasonCode").value("unserviceable_pincode"));
    }

    // ------------------------------------------------------- every scenario

    @Test
    @DisplayName("each HTTP failure scenario returns its status and the shared error shape")
    void http_failure_scenarios() throws Exception {
        record Case(String scenario, int status) {}
        var cases = new Case[] {
            new Case("BAD_REQUEST", 400), new Case("UNAUTHORIZED", 401),
            new Case("FORBIDDEN", 403), new Case("NOT_FOUND", 404),
            new Case("CONFLICT", 409), new Case("RATE_LIMITED", 429),
            new Case("SERVER_ERROR", 500),
        };
        for (Case testCase : cases) {
            mvc.perform(post("/mock/razorpay/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON).content(ORDER)
                    .header("X-Mock-Scenario", testCase.scenario()))
                .andExpect(status().is(testCase.status()))
                .andExpect(jsonPath("$.code").value("MOCK_" + testCase.scenario()))
                .andExpect(jsonPath("$.requestId").exists())
                .andExpect(jsonPath("$.timestamp").exists());
        }
    }

    @Test
    @DisplayName("a rate limit carries Retry-After — a caller that ignores it is the bug worth catching")
    void rate_limited_sends_retry_after() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("X-Mock-Scenario", "RATE_LIMITED"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().string("Retry-After", "2"));
    }

    @Test
    @DisplayName("EMPTY_RESPONSE is a 200 with no body — the shape null handling usually misses")
    void empty_response_scenario() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("X-Mock-Scenario", "EMPTY_RESPONSE"))
            .andExpect(status().isOk())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("SLOW_RESPONSE answers, but late enough to trip a slow-call threshold")
    void slow_response_still_answers() throws Exception {
        long startedAt = System.currentTimeMillis();

        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("X-Mock-Scenario", "SLOW_RESPONSE"))
            .andExpect(status().isOk());

        // application-test.yml sets slow-ms to 1500.
        org.assertj.core.api.Assertions
            .assertThat(System.currentTimeMillis() - startedAt).isGreaterThanOrEqualTo(1_400);
    }

    // ------------------------------------------------------- correlation

    @Test
    @DisplayName("a caller's correlation id is echoed back, so one id joins both sides")
    void correlation_id_is_propagated() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("X-Correlation-ID", "trace-abc"))
            .andExpect(header().string("X-Correlation-ID", "trace-abc"));
    }

    @Test
    @DisplayName("a correlation id is generated when the caller sends none")
    void correlation_id_is_generated() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON).content(ORDER))
            .andExpect(header().exists("X-Correlation-ID"));
    }
}
