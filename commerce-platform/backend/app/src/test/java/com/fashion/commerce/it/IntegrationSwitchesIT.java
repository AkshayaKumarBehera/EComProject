package com.fashion.commerce.it;

import com.fashion.commerce.media.api.StorageProvider;
import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerce.payment.api.WebhookSignatureVerifier;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Switching integrations off, in a running application.
 *
 * <p>Off removes the third-party adapter and nothing else: the platform's own
 * warehouses, local media storage and stub gateway are still there, and a
 * payment provider's callback is still refused for want of a secret rather
 * than finding no verifier at all.
 */
class IntegrationSwitchesIT extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void switchedOff(DynamicPropertyRegistry registry) {
        registry.add("commerce.fulfilment.third-party-logistics.enabled", () -> "off");
        registry.add("commerce.fulfilment.drop-ship-vendor.enabled", () -> "false");
        registry.add("media.storage.s3.enabled", () -> "no");
    }

    @Autowired ApplicationContext context;

    @Test
    @DisplayName("with the courier and vendor off, only the platform's own warehouses dispatch")
    void only_owned_dc_dispatches() {
        List<String> modes = context.getBeansOfType(FulfilmentDispatcher.class).values().stream()
            .map(FulfilmentDispatcher::mode).toList();

        assertThat(modes).containsExactly("OWNED_DC");
    }

    @Test
    @DisplayName("with S3 off, media storage is local only")
    void no_s3_adapter() {
        List<String> providers = context.getBeansOfType(StorageProvider.class).values().stream()
            .map(StorageProvider::providerName).toList();

        assertThat(providers).containsExactly("local");
    }

    @Test
    @DisplayName("payment keeps its stub gateway and both webhook verifiers with the providers off")
    void payment_baseline_survives() {
        assertThat(context.getBeansOfType(PaymentGateway.class)).hasSize(1);   // the stub
        assertThat(context.getBeansOfType(WebhookSignatureVerifier.class).values())
            .extracting(WebhookSignatureVerifier::provider)
            .containsExactlyInAnyOrder("razorpay", "stripe");
        assertThat(context.getBeansOfType(WebhookSignatureVerifier.class).values())
            .noneMatch(WebhookSignatureVerifier::isConfigured);
    }
}
