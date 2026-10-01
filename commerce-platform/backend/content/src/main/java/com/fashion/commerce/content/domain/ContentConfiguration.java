package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.shared.integration.ExternalApiEndpointResolver;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;

/** Wires the CMS adapter with a client whose timeouts a visitor can afford to wait for. */
@Configuration
class ContentConfiguration {

    @Bean
    ContentDirectory contentDirectory(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints, JdbcTemplate jdbc, ObjectMapper json,
            @Value("${commerce.content.connect-timeout:2s}") Duration connectTimeout,
            @Value("${commerce.content.read-timeout:3s}") Duration readTimeout,
            @Value("${commerce.content.local-delivery-enabled:false}") boolean localEnabled,
            @Value("${commerce.content.external-pull-enabled:true}") boolean externalEnabled,
            @Value("${commerce.content.delivery-precedence:local-first}") String precedence,
            @Value("${commerce.content.provider:}") String legacyProvider) {
        // Compatibility with the original one-of-two selector. New deployments
        // should use the independent switches, which also permit both sources.
        if ("local".equalsIgnoreCase(legacyProvider)) {
            localEnabled = true;
            externalEnabled = false;
        } else if ("external".equalsIgnoreCase(legacyProvider)) {
            localEnabled = false;
            externalEnabled = true;
        }
        if (!localEnabled && !externalEnabled) {
            throw new IllegalStateException("At least one CMS delivery source must be enabled");
        }
        ContentDirectory local = localEnabled ? new LocalCmsContentDirectory(jdbc, json) : null;
        ContentDirectory external = externalEnabled ? new HeadlessCmsContentDirectory(
            boundedClient(builder, connectTimeout, readTimeout), resilience, endpoints) : null;
        return new SwitchableContentDirectory(local, external, precedence);
    }

    /**
     * Much tighter than the fulfilment and payment budgets, and deliberately so.
     *
     * <p>Those calls move parcels and money, and a timeout there means
     * re-dispatching a real thing — waiting is usually cheaper than retrying. A
     * content read is on the page-render path with a person waiting for it, and
     * there is an acceptable page behind it without the campaign block. Past a
     * few seconds the degraded page is simply the better answer.
     */
    private static RestTemplate boundedClient(RestTemplateBuilder builder,
                                              Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return builder.requestFactory(() -> factory).build();
    }
}
