package com.fashion.commerce.it;

import com.fashion.commerce.store.api.PlatformCommerceDefaults;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The platform floor of the configuration chain is configurable, not compiled in.
 *
 * <p>{@code PlatformCommerceDefaults} carried in-code defaults and appeared
 * nowhere in {@code application.yml}, so a deployment could not change the
 * fallback currency, locale or return window without a rebuild — for the one
 * level of the chain whose whole purpose is to be a deployment decision.
 *
 * <p>This asserts the binding works, not the values: a US-first installation is
 * expected to set different ones, and pinning them here would make that a test
 * failure rather than a configuration choice.
 */
class PlatformDefaultsBindingIT extends AbstractIntegrationTest {

    @Autowired PlatformCommerceDefaults defaults;

    @Test
    @DisplayName("the platform defaults are bound from configuration")
    void defaults_are_bound() {
        assertThat(defaults.getCurrency()).isNotBlank();
        assertThat(defaults.getLanguage()).isNotBlank();
        assertThat(defaults.getCountry()).isNotBlank();
        // Zero would mean "no returns", which is a policy nobody would express by
        // leaving a property unset — so an unbound int reads as a real setting.
        assertThat(defaults.getReturnWindowDays()).isPositive();
    }
}
