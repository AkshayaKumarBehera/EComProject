package com.fashion.commerce.integration.captcha;

import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fashion.commerce.user.api.CaptchaVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * The captcha verifier, when {@code commerce.captcha.provider} names a provider.
 *
 * <p>Refuses to start half-configured: a provider with no keys would refuse
 * every registration at a store that asks for a captcha, which is a failure
 * better met at boot than at a customer's sign-up.
 */
@Configuration
class CaptchaConfiguration {

    @Bean
    @ConditionalOnIntegration(Integration.CAPTCHA)
    CaptchaVerifier captchaVerifier(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.captcha.provider}") String provider,
            @Value("${commerce.captcha.site-key:}") String siteKey,
            @Value("${commerce.captcha.secret-key:}") String secretKey,
            // Short: a person is waiting on the sign-up form, and a slow provider
            // is a reason to let them try again, not to hold the request thread.
            @Value("${commerce.captcha.connect-timeout:2s}") Duration connectTimeout,
            @Value("${commerce.captcha.read-timeout:3s}") Duration readTimeout) {
        CaptchaProvider chosen = CaptchaProvider.from(provider);
        if (siteKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException("commerce.captcha.provider=" + chosen.code()
                + " needs commerce.captcha.site-key and commerce.captcha.secret-key "
                + "(COMMERCE_CAPTCHA_SITE_KEY / COMMERCE_CAPTCHA_SECRET_KEY)");
        }
        return new SiteVerifyCaptchaVerifier(
            BoundedRestTemplates.of(builder, connectTimeout, readTimeout),
            resilience, endpoints, chosen, siteKey, secretKey);
    }
}
