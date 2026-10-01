package com.fashion.commerce.user.config;

import com.fashion.commerce.user.domain.UserProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.*;

/**
 * The checked-in signing key lets anyone forge an ADMIN token, so a deployment
 * that identifies itself as production or staging must refuse to start on it —
 * while a developer's clone, which never sets one, must still start.
 */
class UserSecurityConfigTest {

    private static final String REAL_SECRET = "a-private-secret-that-is-long-enough-123";

    @Test
    void refuses_the_default_secret_under_the_prod_profile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatIllegalStateException()
            .isThrownBy(() -> UserSecurityConfig.requireRealSecretOutsideDevelopment(
                properties(UserProperties.DEV_DEFAULT_JWT_SECRET), env))
            .withMessageContaining("COMMERCE_JWT_SECRET");
    }

    @Test
    void refuses_the_default_secret_when_the_environment_name_is_staging() {
        MockEnvironment env = new MockEnvironment().withProperty("commerce.environment.name", "staging");

        assertThatIllegalStateException()
            .isThrownBy(() -> UserSecurityConfig.requireRealSecretOutsideDevelopment(
                properties(UserProperties.DEV_DEFAULT_JWT_SECRET), env));
    }

    @Test
    void allows_the_default_secret_locally_and_in_dev() {
        MockEnvironment local = new MockEnvironment();
        MockEnvironment dev = new MockEnvironment().withProperty("commerce.environment.name", "dev");
        dev.setActiveProfiles("dev");

        assertThatNoException().isThrownBy(() -> UserSecurityConfig.requireRealSecretOutsideDevelopment(
            properties(UserProperties.DEV_DEFAULT_JWT_SECRET), local));
        assertThatNoException().isThrownBy(() -> UserSecurityConfig.requireRealSecretOutsideDevelopment(
            properties(UserProperties.DEV_DEFAULT_JWT_SECRET), dev));
    }

    @Test
    void allows_a_real_secret_in_production() {
        MockEnvironment env = new MockEnvironment().withProperty("commerce.environment.name", "prod");
        env.setActiveProfiles("prod");

        assertThatNoException().isThrownBy(() -> UserSecurityConfig.requireRealSecretOutsideDevelopment(
            properties(REAL_SECRET), env));
    }

    private static UserProperties properties(String secret) {
        return new UserProperties(null, 0, null, 0, null, null, null, 0, null, secret, null);
    }
}
