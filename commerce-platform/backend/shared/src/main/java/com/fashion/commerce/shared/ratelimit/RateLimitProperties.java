package com.fashion.commerce.shared.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * A coarse, whole-API defence against one client flooding a single instance
 * — not the fine-grained, per-identifier throttling {@code LoginThrottle}
 * and {@code OtpIssuer} already do for the specific flows that need it.
 * Three hundred requests a minute is generous enough that a real SPA's
 * normal burst of calls on page load never comes close, while still making
 * a scripted scrape or a flood cheap to stop.
 *
 * <p>{@code trustedProxies} lists the addresses (single IPs or CIDR ranges) of
 * the load balancers and proxies in front of this app. Only a request arriving
 * from one of them has its {@code X-Forwarded-For} read; the default is
 * loopback and the private ranges a load balancer normally sits in.
 */
@ConfigurationProperties(prefix = "commerce.rate-limit")
public record RateLimitProperties(int maxRequests, Duration window, List<String> trustedProxies) {

    public RateLimitProperties {
        if (maxRequests <= 0) maxRequests = 300;
        if (window == null)   window = Duration.ofMinutes(1);
        if (trustedProxies == null || trustedProxies.isEmpty()) {
            trustedProxies = List.of("127.0.0.0/8", "::1", "10.0.0.0/8", "172.16.0.0/12",
                "192.168.0.0/16", "fc00::/7");
        }
    }
}
