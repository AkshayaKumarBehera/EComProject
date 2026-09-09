package com.fashion.commerce.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.*;

/**
 * A plain unit test against a fake {@code Environment} rather than a real
 * Spring context: what matters here is the lookup contract (present, absent,
 * typed, with a fallback), not how Spring itself resolves property sources —
 * that layering is Spring's own, already-trusted behaviour.
 */
class EnvironmentDynamicConfigServiceTest {

    private final MockEnvironment env = new MockEnvironment();
    private final DynamicConfigService config = new EnvironmentDynamicConfigService(env);

    @Test
    void returns_a_present_value() {
        env.setProperty("commerce.environment.name", "staging");

        assertThat(config.get("commerce.environment.name")).contains("staging");
        assertThat(config.get("commerce.environment.name", "unknown")).isEqualTo("staging");
    }

    @Test
    void an_unknown_key_is_empty_and_falls_back() {
        assertThat(config.get("no.such.key")).isEmpty();
        assertThat(config.get("no.such.key", "default-value")).isEqualTo("default-value");
    }

    @Test
    void reads_typed_values_with_a_fallback() {
        env.setProperty("some.limit", "42");
        env.setProperty("some.flag", "true");

        assertThat(config.getInt("some.limit", -1)).isEqualTo(42);
        assertThat(config.getInt("no.such.limit", -1)).isEqualTo(-1);
        assertThat(config.getBoolean("some.flag", false)).isTrue();
        assertThat(config.getBoolean("no.such.flag", false)).isFalse();
    }
}
