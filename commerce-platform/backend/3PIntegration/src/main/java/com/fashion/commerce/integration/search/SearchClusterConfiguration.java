package com.fashion.commerce.integration.search;

import com.fashion.commerce.integration.switches.ConditionalOnIntegration;
import com.fashion.commerce.integration.switches.Integration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.http.BoundedRestTemplates;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.search.api.SearchClusterClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Locale;

/**
 * The search cluster client, registered when {@code commerce.search.engine}
 * selects OpenSearch or Elasticsearch — the same setting search reads to use it.
 */
@Configuration
class SearchClusterConfiguration {

    @Bean
    @ConditionalOnIntegration(Integration.SEARCH_CLUSTER)
    SearchClusterClient searchClusterClient(
            RestTemplateBuilder builder, ResilientHttpExecutor resilience,
            ExternalApiEndpointResolver endpoints, ObjectMapper json,
            @Value("${commerce.search.engine}") String engine,
            @Value("${commerce.search.cluster.username:}") String username,
            @Value("${commerce.search.cluster.password:}") String password,
            @Value("${commerce.search.cluster.api-key:}") String apiKey,
            @Value("${commerce.search.cluster.connect-timeout:2s}") Duration connectTimeout,
            @Value("${commerce.search.cluster.read-timeout:5s}") Duration readTimeout) {
        // One breaker per engine kind: an OpenSearch outage never opens the
        // breaker a later Elasticsearch deployment would use.
        String instanceKey = engine.trim().toLowerCase(Locale.ROOT);
        return new HttpSearchClusterClient(BoundedRestTemplates.of(builder, connectTimeout, readTimeout),
            resilience, endpoints, instanceKey,
            new HttpSearchClusterClient.Credentials(username, password, apiKey), json);
    }
}
