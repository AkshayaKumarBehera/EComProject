package com.fashion.commerce.shared.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A fixed-window request cap per client, ahead of everything else — Spring
 * Security included, since a flood is worth stopping before any auth work is
 * done on it. Registered outside the security filter chain for exactly that
 * reason (see {@code RateLimitConfig}).
 *
 * <p>In-memory and per-instance, not shared across a fleet: this is a single
 * deployable today (see {@code CommerceApplication}'s own comment on that),
 * and a coordinated limit would need a shared store this system does not run.
 * Under a load balancer, the effective cap is {@code maxRequests} times the
 * instance count — a known, accepted property of this design, not an
 * oversight, and the fix if it ever matters is Redis, not a rewrite of this
 * class.
 *
 * <p>A fixed window (not a sliding one) admits up to twice the nominal rate
 * across a window boundary. That imprecision is the standard, accepted
 * trade for a counter this cheap to check on every single request; a sliding
 * log is exact but pays for it in memory and CPU per request, which is the
 * wrong trade for a filter meant to protect the instance under load.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final class Window {
        volatile long startMillis;
        final AtomicInteger count = new AtomicInteger();
    }

    private final RateLimitProperties properties;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    private static final java.util.regex.Pattern IP_LITERAL =
        java.util.regex.Pattern.compile("[0-9.]+|[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*");

    private final List<IpAddressMatcher> trustedProxies;

    public RateLimitFilter(RateLimitProperties properties) {
        this.properties = properties;
        this.trustedProxies = properties.trustedProxies().stream().map(IpAddressMatcher::new).toList();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // A load balancer's own health probe must never be the thing that
        // trips a limit meant for abusive traffic.
        return request.getRequestURI().startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Window window = windows.computeIfAbsent(clientKey(request), k -> new Window());
        long now = System.currentTimeMillis();
        long windowMillis = properties.window().toMillis();

        int countInWindow;
        synchronized (window) {
            if (now - window.startMillis >= windowMillis) {
                window.startMillis = now;
                window.count.set(0);
            }
            countInWindow = window.count.incrementAndGet();
        }

        if (countInWindow > properties.maxRequests()) {
            response.setStatus(429);
            response.setContentType("application/problem+json");
            response.getWriter().write(
                "{\"type\":\"about:blank\",\"title\":\"TOO_MANY_REQUESTS\",\"status\":429,"
                + "\"detail\":\"Too many requests. Please slow down.\",\"code\":\"rate_limited\"}");
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * The proxy's own address is useless as a key — every client would
     * collapse into one bucket the moment this runs behind a load balancer —
     * but {@code X-Forwarded-For} is whatever the caller typed unless a proxy we
     * run wrote it. So the header is read only when the request arrives from a
     * trusted proxy, and then from the right: each trusted hop is skipped and
     * the first address no trusted proxy vouches for is the client. The leftmost
     * entry is never taken on trust, because a proxy that appends rather than
     * overwrites leaves the caller's own value there.
     */
    String clientKey(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank() || !isTrustedProxy(remote)) {
            return remote;
        }
        String[] hops = forwardedFor.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (hop.isEmpty()) continue;
            if (!isTrustedProxy(hop) || i == 0) return hop;
        }
        return remote;
    }

    private boolean isTrustedProxy(String address) {
        // Only an IP literal can be a proxy. Checked first because the matcher
        // resolves anything else through DNS, which a caller must not be able
        // to trigger by typing a hostname into a header.
        if (!IP_LITERAL.matcher(address).matches()) return false;
        for (IpAddressMatcher proxy : trustedProxies) {
            try {
                if (proxy.matches(address)) return true;
            } catch (IllegalArgumentException notAnAddress) {
                return false;
            }
        }
        return false;
    }

    /**
     * Without this, every distinct client the instance has ever seen stays in
     * memory forever — on a public API that is every IP address that has ever
     * made one request, which turns the map itself into the thing an attacker
     * grows without bound. Idle for two full windows is the bar for "stale":
     * long enough that a client mid-window is never evicted out from under it.
     */
    @Scheduled(fixedDelayString = "${commerce.rate-limit.cleanup-interval:300000}")
    void evictStale() {
        long cutoff = System.currentTimeMillis() - properties.window().toMillis() * 2;
        windows.values().removeIf(w -> w.startMillis < cutoff);
    }

    int trackedClientCount() {
        return windows.size();
    }
}
