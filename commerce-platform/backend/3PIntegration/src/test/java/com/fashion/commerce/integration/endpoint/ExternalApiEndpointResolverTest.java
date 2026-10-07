package com.fashion.commerce.integration.endpoint;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Switching between a real provider and the mock server is configuration, not
 * code. These assert exactly that: the same resolver, given different
 * properties, sends the same integration somewhere else — and no business class
 * is involved in the decision.
 */
class ExternalApiEndpointResolverTest {

    private static ExternalApiProperties properties(ExternalApiMode defaultMode) {
        var properties = new ExternalApiProperties();
        properties.setDefaultMode(defaultMode);

        var razorpay = new ExternalApiProperties.Integration();
        razorpay.getReal().setBaseUrl("https://api.razorpay.com/v1");
        razorpay.getMock().setBaseUrl("http://localhost:9090/mock/razorpay/v1");
        properties.getIntegrations().put("razorpay", razorpay);

        var stripe = new ExternalApiProperties.Integration();
        stripe.getReal().setBaseUrl("https://api.stripe.com/v1");
        stripe.getMock().setBaseUrl("http://localhost:9090/mock/stripe/v1");
        properties.getIntegrations().put("stripe", stripe);

        return properties;
    }

    private static ExternalApiEndpointResolver resolver(ExternalApiProperties properties,
                                                        String... activeProfiles) {
        var environment = new MockEnvironment();
        environment.setActiveProfiles(activeProfiles);
        return new DefaultExternalApiEndpointResolver(properties, environment);
    }

    @Test
    @DisplayName("REAL mode resolves to the provider")
    void real_mode_resolves_to_provider() {
        var resolver = resolver(properties(ExternalApiMode.REAL));

        assertThat(resolver.resolveBaseUrl("razorpay")).isEqualTo("https://api.razorpay.com/v1");
        assertThat(resolver.isMocked("razorpay")).isFalse();
    }

    @Test
    @DisplayName("flipping the global default sends every integration to the mock — no code change")
    void global_default_switches_everything() {
        var resolver = resolver(properties(ExternalApiMode.MOCK));

        assertThat(resolver.resolveBaseUrl("razorpay")).isEqualTo("http://localhost:9090/mock/razorpay/v1");
        assertThat(resolver.resolveBaseUrl("stripe")).isEqualTo("http://localhost:9090/mock/stripe/v1");
    }

    @Test
    @DisplayName("an integration can be pinned back to REAL while everything else is mocked")
    void per_integration_override_beats_the_default() {
        var properties = properties(ExternalApiMode.MOCK);
        properties.integration("stripe").setMode(ExternalApiMode.REAL);
        var resolver = resolver(properties);

        // The common case: validate one provider for real without also pointing
        // the other at a live gateway.
        assertThat(resolver.resolveBaseUrl("stripe")).isEqualTo("https://api.stripe.com/v1");
        assertThat(resolver.resolveBaseUrl("razorpay")).isEqualTo("http://localhost:9090/mock/razorpay/v1");
        assertThat(resolver.isMocked("stripe")).isFalse();
        assertThat(resolver.isMocked("razorpay")).isTrue();
    }

    @Test
    @DisplayName("a missing base URL fails loudly rather than resolving to null/orders")
    void missing_base_url_is_refused() {
        var properties = properties(ExternalApiMode.REAL);
        properties.integration("razorpay").getReal().setBaseUrl(null);
        var resolver = resolver(properties);

        assertThatThrownBy(() -> resolver.resolve("razorpay"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("No REAL base URL configured");
    }

    @Test
    @DisplayName("an unknown integration is refused, not silently defaulted")
    void unknown_integration_is_refused() {
        var resolver = resolver(properties(ExternalApiMode.REAL));

        assertThatThrownBy(() -> resolver.resolve("tax"))
            .isInstanceOf(IllegalStateException.class);
    }

    // ------------------------------------------------------ production safety

    @Test
    @DisplayName("a production profile refuses to start with a global MOCK default")
    void production_refuses_global_mock() {
        assertThatThrownBy(() -> resolver(properties(ExternalApiMode.MOCK), "prod"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("default-mode is MOCK");
    }

    @Test
    @DisplayName("a production profile refuses to start with even one integration mocked")
    void production_refuses_a_single_mocked_integration() {
        var properties = properties(ExternalApiMode.REAL);
        properties.integration("razorpay").setMode(ExternalApiMode.MOCK);

        assertThatThrownBy(() -> resolver(properties, "production"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("razorpay");
    }

    @Test
    @DisplayName("a non-production profile may point anywhere it likes")
    void non_production_allows_mock() {
        var resolver = resolver(properties(ExternalApiMode.MOCK), "local");

        assertThat(resolver.isMocked("razorpay")).isTrue();
    }
}
