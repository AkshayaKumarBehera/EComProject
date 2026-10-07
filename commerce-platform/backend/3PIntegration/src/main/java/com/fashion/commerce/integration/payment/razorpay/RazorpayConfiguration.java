package com.fashion.commerce.integration.payment.razorpay;

import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerce.payment.api.WebhookSignatureVerifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Razorpay: the gateway, when {@code commerce.payment.razorpay.enabled}, and
 * the webhook signature check, always.
 *
 * <p>The check is registered even with the gateway off, so a callback that
 * arrives anyway is refused for want of a secret (503) rather than finding no
 * verifier at all. Payment's {@code PaymentGatewayRegistry} picks the gateway
 * per merchant account from every {@link PaymentGateway} bean registered.
 */
@Configuration
@EnableConfigurationProperties(RazorpayProperties.class)
class RazorpayConfiguration {

    @Bean
    @ConditionalOnIntegration(Integration.RAZORPAY)
    PaymentGateway razorpayGateway(RazorpayProperties properties, RestTemplateBuilder builder,
                                   ResilientHttpExecutor resilience,
                                   ExternalApiEndpointResolver endpoints) {
        return new RazorpayGateway(properties,
            BoundedRestTemplates.of(builder, properties.connectTimeout(), properties.readTimeout()),
            resilience, endpoints);
    }

    @Bean
    WebhookSignatureVerifier razorpayWebhookSignatureVerifier(RazorpayProperties properties,
                                                             RazorpaySignatures signatures) {
        return new WebhookSignatureVerifier() {
            @Override public String provider() { return "razorpay"; }

            @Override public boolean isConfigured() {
                return properties.webhookSecret() != null && !properties.webhookSecret().isBlank();
            }

            @Override public boolean isValid(String rawBody, String signatureHeader) {
                return isConfigured()
                    && signatures.isValidWebhook(rawBody, signatureHeader, properties.webhookSecret());
            }
        };
    }
}
