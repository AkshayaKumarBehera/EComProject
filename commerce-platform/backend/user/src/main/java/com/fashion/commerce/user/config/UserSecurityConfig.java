package com.fashion.commerce.user.config;

import com.fashion.commerce.user.domain.UserProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * The beans that know how credentials work, owned by the module that issues them.
 *
 * <p>Previously these lived in the application's {@code SecurityConfig}, which
 * meant {@code app} imported {@code identity.domain.UserProperties} — a
 * module reaching past another's published surface for a signing secret. The
 * token issuer and the token verifier now sit together, which is also where they
 * belong: if signing ever becomes asymmetric, both change here and nowhere else.
 */
@Configuration
@EnableConfigurationProperties(UserProperties.class)
public class UserSecurityConfig {

    /**
     * Environments where the checked-in signing key is refused outright. Anyone
     * with a copy of the repository can sign an ADMIN token with it, so a
     * deployment reachable by real users must never start on it.
     */
    private static final Set<String> PROTECTED_ENVIRONMENTS = Set.of("prod", "staging");

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtDecoder jwtDecoder(UserProperties properties, Environment environment) {
        requireRealSecretOutsideDevelopment(properties, environment);
        return NimbusJwtDecoder
            .withSecretKey(new SecretKeySpec(
                properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    }

    static void requireRealSecretOutsideDevelopment(UserProperties properties, Environment environment) {
        if (!properties.usesDevelopmentDefaultSecret()) return;

        // Checked both ways: the profile is how a deployment is normally
        // selected, and commerce.environment.name is what that profile's own
        // file sets, so either one alone is enough to identify it.
        String name = environment.getProperty("commerce.environment.name", "");
        boolean protectedEnvironment = PROTECTED_ENVIRONMENTS.contains(name)
            || environment.acceptsProfiles(Profiles.of(PROTECTED_ENVIRONMENTS.toArray(String[]::new)));
        if (protectedEnvironment) {
            throw new IllegalStateException(
                "commerce.user.jwt-secret is the checked-in development default. "
                + "Set COMMERCE_JWT_SECRET to a private value of at least 32 characters "
                + "before starting a production or staging deployment.");
        }
    }
}
