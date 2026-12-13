package com.fashion.commerce.shared.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.*;

/**
 * Which address a request is counted against. The forwarded header is the
 * caller's own text unless a proxy we run wrote it, so a client talking to the
 * app directly must not be able to pick its own bucket.
 */
class RateLimitFilterTest {

    private final RateLimitFilter filter =
        new RateLimitFilter(new RateLimitProperties(300, Duration.ofMinutes(1), null));

    private static MockHttpServletRequest from(String remote, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remote);
        if (forwardedFor != null) request.addHeader("X-Forwarded-For", forwardedFor);
        return request;
    }

    @Test
    void a_direct_caller_cannot_choose_its_bucket_with_the_header() {
        assertThat(filter.clientKey(from("203.0.113.9", "198.51.100.1"))).isEqualTo("203.0.113.9");
    }

    @Test
    void behind_a_trusted_proxy_the_forwarded_client_is_used() {
        assertThat(filter.clientKey(from("10.0.0.5", "198.51.100.1"))).isEqualTo("198.51.100.1");
    }

    @Test
    void a_spoofed_leftmost_entry_is_ignored_when_a_proxy_appends() {
        // The caller sent "1.2.3.4"; the load balancer appended the real address.
        assertThat(filter.clientKey(from("10.0.0.5", "1.2.3.4, 198.51.100.1"))).isEqualTo("198.51.100.1");
    }

    @Test
    void trusted_hops_in_the_chain_are_skipped() {
        assertThat(filter.clientKey(from("10.0.0.5", "198.51.100.1, 10.0.0.7"))).isEqualTo("198.51.100.1");
    }

    @Test
    void no_header_means_the_peer_address() {
        assertThat(filter.clientKey(from("203.0.113.9", null))).isEqualTo("203.0.113.9");
    }

    @Test
    void a_hostname_in_the_header_is_never_treated_as_a_proxy() {
        assertThat(filter.clientKey(from("10.0.0.5", "evil.example, 198.51.100.1"))).isEqualTo("198.51.100.1");
        assertThat(filter.clientKey(from("10.0.0.5", "evil.example"))).isEqualTo("evil.example");
    }
}
