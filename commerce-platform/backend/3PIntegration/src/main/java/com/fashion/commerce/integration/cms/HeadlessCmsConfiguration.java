package com.fashion.commerce.integration.cms;

import com.fashion.commerce.content.api.ExternalContentDirectory;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * The headless CMS client, registered when content is set to pull from it.
 *
 * <p>The same switches content reads, so the bean exists exactly when content
 * would use it: {@code commerce.content.external-pull-enabled}, or the older
 * one-of-two {@code commerce.content.provider=external}.
 */
@Configuration
class HeadlessCmsConfiguration {

    @Bean
    @ConditionalOnExpression("'${commerce.content.provider:}'.toLowerCase() == 'external' or "
        + "('${commerce.content.provider:}'.toLowerCase() != 'local' and "
        + "${commerce.content.external-pull-enabled:true})")
    ExternalContentDirectory headlessCmsContentDirectory(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints,
            @Value("${commerce.content.connect-timeout:2s}") Duration connectTimeout,
            @Value("${commerce.content.read-timeout:3s}") Duration readTimeout) {
        // Much tighter than the fulfilment and payment budgets, deliberately: a
        // content read is on the page-render path with a person waiting, and
        // there is an acceptable page behind it without the campaign block.
        return new HeadlessCmsContentDirectory(
            BoundedRestTemplates.of(builder, connectTimeout, readTimeout), resilience, endpoints);
    }
}
