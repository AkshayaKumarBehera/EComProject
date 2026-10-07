package com.fashion.commerce.integration.http;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * A {@link RestTemplate} with explicit connect and read timeouts.
 *
 * <p>Every adapter builds its client here, because a client without a read
 * timeout waits on a stalled provider forever — holding a request thread the
 * whole time. Each integration chooses its own budget: a payment waits longer
 * than a content read, because a timeout there means not knowing whether money
 * moved.
 */
public final class BoundedRestTemplates {

    private BoundedRestTemplates() {}

    public static RestTemplate of(RestTemplateBuilder builder, Duration connectTimeout,
                                  Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return builder.requestFactory(() -> factory).build();
    }
}
