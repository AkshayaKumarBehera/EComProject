package com.fashion.commerceapimocks.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "mock.integrations.payment.enabled=false")
@AutoConfigureMockMvc
class DisabledIntegrationIT {

    @Autowired MockMvc mvc;

    @Test
    void disabled_integration_does_not_simulate_a_success() throws Exception {
        mvc.perform(post("/mock/razorpay/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":150000,\"currency\":\"INR\",\"receipt\":\"R-1\"}"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("MOCK_INTEGRATION_DISABLED"));
    }
}
