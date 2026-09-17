package com.fashion.commerceapimocks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Stands in for every external API the commerce platform calls, so a lower
 * environment can exercise the real integration code without touching a real
 * provider.
 *
 * <p>Its own application on its own port, not a profile of the platform. That
 * separation is the point: the platform switches between real and mock by
 * resolving a different <em>URL</em>, so the same adapter — the same auth
 * headers, the same JSON parsing, the same error branches — runs in every
 * environment. A mock selected by swapping a bean would leave all of that
 * untested exactly where there is most freedom to test it.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CommerceApiMocksApplication {

    public static void main(String[] args) {
        SpringApplication.run(CommerceApiMocksApplication.class, args);
    }
}
