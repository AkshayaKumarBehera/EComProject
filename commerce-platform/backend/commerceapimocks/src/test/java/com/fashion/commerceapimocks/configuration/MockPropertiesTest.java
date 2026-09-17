package com.fashion.commerceapimocks.configuration;

import com.fashion.commerceapimocks.scenario.MockScenario;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MockPropertiesTest {

    @Test
    void integration_values_override_global_defaults_only_when_present() {
        MockProperties properties = new MockProperties();
        properties.setDefaultScenario(MockScenario.SERVER_ERROR);
        properties.getResponse().setDelayMs(40);
        properties.getResponse().setTimeoutMs(4_000);

        MockProperties.Integration payment = new MockProperties.Integration();
        payment.setEnabled(false);
        payment.setDelayMs(15L);
        properties.setIntegrations(Map.of("payment", payment));

        assertThat(properties.scenarioFor("payment")).isEqualTo(MockScenario.SERVER_ERROR);
        assertThat(properties.delayMsFor("payment")).isEqualTo(15);
        assertThat(properties.timeoutMsFor("payment")).isEqualTo(4_000);
        assertThat(properties.isIntegrationEnabled("payment")).isFalse();
        assertThat(properties.isIntegrationEnabled("vendor")).isTrue();
    }
}
