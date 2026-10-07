package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.PaymentGateway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Payment's own gateway: the stub, always present.
 *
 * <p>Real providers (Razorpay, Stripe) live in the 3PIntegration module, each
 * registered there as a {@link PaymentGateway} bean behind its own
 * {@code commerce.payment.<provider>.enabled} switch. {@link PaymentGatewayRegistry}
 * collects whatever is registered, so payment never names a provider.
 */
@Configuration
class PaymentGatewayConfiguration {

    @Bean
    PaymentGateway stubPaymentGateway() {
        return new StubPaymentGateway();
    }
}
