package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerce.shared.integration.ExternalApiEndpointResolver;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import com.fashion.commerce.payment.domain.razorpay.RazorpayGateway;
import com.fashion.commerce.payment.domain.razorpay.RazorpayProperties;
import com.fashion.commerce.payment.domain.stripe.StripeGateway;
import com.fashion.commerce.payment.domain.stripe.StripeProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Registers every configured gateway as a bean.
 *
 * <p>All of them, not one. A single active gateway chosen at startup is the
 * wrong shape once a legal entity can hold accounts at more than one
 * aggregator — {@link PaymentGatewayRegistry} is what picks the right one per
 * merchant account, at the time of the call, and it can only do that if
 * every configured gateway actually exists as a bean for it to find. The
 * stub is always registered: a merchant account can be pointed at it (as
 * local development does) regardless of which real providers are also
 * configured, and no deployment is ever left with zero gateways.
 */
@Configuration
@EnableConfigurationProperties({RazorpayProperties.class, StripeProperties.class})
class PaymentGatewayConfiguration {

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        prefix = "commerce.payment.razorpay", name = "enabled", havingValue = "true")
    PaymentGateway razorpayGateway(RazorpayProperties properties, RestTemplateBuilder builder,
                                   ResilientHttpExecutor resilience,
                                   ExternalApiEndpointResolver endpoints) {
        return new RazorpayGateway(properties,
            boundedClient(builder, properties.connectTimeout(), properties.readTimeout()),
            resilience, endpoints);
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        prefix = "commerce.payment.stripe", name = "enabled", havingValue = "true")
    PaymentGateway stripeGateway(StripeProperties properties, RestTemplateBuilder builder,
                                 ResilientHttpExecutor resilience,
                                 ExternalApiEndpointResolver endpoints) {
        return new StripeGateway(properties,
            boundedClient(builder, properties.connectTimeout(), properties.readTimeout()),
            resilience, endpoints);
    }

    @Bean
    PaymentGateway stubPaymentGateway() {
        return new StubPaymentGateway();
    }

    /**
     * Bounded timeouts: an unbounded call to a payment provider ties up a
     * request thread indefinitely and takes checkout down with it.
     */
    private static org.springframework.web.client.RestTemplate boundedClient(
            RestTemplateBuilder builder, Duration connectTimeout, Duration readTimeout) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return builder.requestFactory(() -> factory).build();
    }
}
