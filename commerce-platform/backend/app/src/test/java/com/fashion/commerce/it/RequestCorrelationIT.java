package com.fashion.commerce.it;

import com.fashion.commerce.shared.logging.RequestCorrelationFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@AutoConfigureMockMvc
class RequestCorrelationIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    @DisplayName("every response carries a request id, generated or echoed back")
    void every_response_carries_a_request_id() throws Exception {
        var generated = mvc.perform(get("/actuator/health")).andReturn();
        assertThat(generated.getResponse().getHeader(RequestCorrelationFilter.HEADER)).isNotBlank();

        var echoed = mvc.perform(get("/actuator/health")
                .header(RequestCorrelationFilter.HEADER, "ops-probe-1"))
            .andReturn();
        assertThat(echoed.getResponse().getHeader(RequestCorrelationFilter.HEADER)).isEqualTo("ops-probe-1");
    }

    @Test
    @DisplayName("a request even the rate limiter would refuse still gets a request id")
    void even_a_429_carries_a_request_id() throws Exception {
        String key = "203.0.113.55";
        for (int i = 0; i < 300; i++) {
            mvc.perform(get("/storefront/v1/nowhere").header("X-Forwarded-For", key)).andReturn();
        }
        var throttled = mvc.perform(get("/storefront/v1/nowhere").header("X-Forwarded-For", key)).andReturn();

        assertThat(throttled.getResponse().getStatus()).isEqualTo(429);
        assertThat(throttled.getResponse().getHeader(RequestCorrelationFilter.HEADER)).isNotBlank();
    }
}
