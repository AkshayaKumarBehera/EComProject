package com.fashion.commerce.user.config;

import com.fashion.commerce.user.domain.UserProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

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

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtDecoder jwtDecoder(UserProperties properties) {
        return NimbusJwtDecoder
            .withSecretKey(new SecretKeySpec(
                properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    }
}
