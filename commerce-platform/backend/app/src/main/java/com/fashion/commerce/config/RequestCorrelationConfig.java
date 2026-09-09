package com.fashion.commerce.config;

import com.fashion.commerce.shared.logging.RequestCorrelationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Registered as a plain servlet filter, before {@code RateLimitFilter} —
 * even a request this instance refuses outright should still carry an id in
 * its response and in whatever this instance logs about refusing it.
 */
@Configuration
class RequestCorrelationConfig {

    @Bean
    FilterRegistrationBean<RequestCorrelationFilter> requestCorrelationFilter() {
        FilterRegistrationBean<RequestCorrelationFilter> registration =
            new FilterRegistrationBean<>(new RequestCorrelationFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
