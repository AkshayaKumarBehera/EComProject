package com.fashion.commerce.shared.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * A coarse, whole-API defence against one client flooding a single instance
 * — not the fine-grained, per-identifier throttling {@code LoginThrottle}
 * and {@code OtpIssuer} already do for the specific flows that need it.
 * Three hundred requests a minute is generous enough that a real SPA's
 * normal burst of calls on page load never comes close, while still making
 * a scripted scrape or a flood cheap to stop.
 */
@ConfigurationProperties(prefix = "commerce.rate-limit")
public record RateLimitProperties(int maxRequests, Duration window) {

    public RateLimitProperties {
        if (maxRequests <= 0) maxRequests = 300;
        if (window == null)   window = Duration.ofMinutes(1);
    }
}
