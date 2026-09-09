package com.fashion.commerce.config;

import com.fashion.commerce.shared.ratelimit.RateLimitFilter;
import com.fashion.commerce.shared.ratelimit.RateLimitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Registered as a plain servlet filter, not through {@code SecurityConfig}'s
 * chain — {@link RateLimitFilter}'s whole point is to run before Spring
 * Security does any work at all, so it cannot be a step inside that chain.
 *
 * <p>Ordered directly after {@code RequestCorrelationConfig}'s filter, not at
 * the same {@code HIGHEST_PRECEDENCE} — two filters sharing one order value
 * have no guaranteed relative order, and a throttled request still needs its
 * correlation id attached before this one can reject it.
 */
@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
class RateLimitConfig {

    @Bean
    FilterRegistrationBean<RateLimitFilter> rateLimitFilter(RateLimitProperties properties) {
        FilterRegistrationBean<RateLimitFilter> registration =
            new FilterRegistrationBean<>(new RateLimitFilter(properties));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
