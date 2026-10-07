package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.domain.FacetLabels;
import com.fashion.commerce.search.domain.HitPricing;
import com.fashion.commerce.search.domain.SearchIndexMirror;
import com.fashion.commerce.shared.integration.ExternalApiEndpointResolver;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

/**
 * Chooses the search engine ({@code commerce.search.engine}).
 *
 * <p>{@code postgres} — the default — wires nothing from this package: the
 * PostgreSQL service and a no-op mirror. {@code opensearch} or
 * {@code elasticsearch} adds the cluster client, mirrors every indexed
 * document into the cluster, and serves search from it.
 */
@Configuration
class SearchEngineConfiguration {

    /** Matches the PostgreSQL service's own condition, so exactly one serves. */
    static final String CLUSTER =
        "'${commerce.search.engine:postgres}'.toLowerCase() != 'postgres'";

    @Bean
    SearchEngineKind searchEngineKind(@Value("${commerce.search.engine:postgres}") String engine) {
        return SearchEngineKind.from(engine);
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    SearchClusterSettings searchClusterSettings(
            SearchEngineKind kind,
            @Value("${commerce.search.cluster.index-name:commerce-products-v1}") String indexName,
            @Value("${commerce.search.cluster.username:}") String username,
            @Value("${commerce.search.cluster.password:}") String password,
            @Value("${commerce.search.cluster.api-key:}") String apiKey,
            @Value("${commerce.search.cluster.shards:1}") int shards,
            @Value("${commerce.search.cluster.replicas:1}") int replicas,
            @Value("${commerce.search.cluster.refresh-on-write:false}") boolean refreshOnWrite,
            @Value("${commerce.search.cluster.connect-timeout:2s}") Duration connectTimeout,
            @Value("${commerce.search.cluster.read-timeout:5s}") Duration readTimeout) {
        return new SearchClusterSettings(kind, indexName, username, password, apiKey, shards,
            replicas, refreshOnWrite, connectTimeout, readTimeout);
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    SearchEngineClient searchEngineClient(RestTemplateBuilder builder, ResilientHttpExecutor resilience,
                                          ExternalApiEndpointResolver endpoints,
                                          SearchClusterSettings settings, ObjectMapper json) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) settings.connectTimeout().toMillis());
        factory.setReadTimeout((int) settings.readTimeout().toMillis());
        return new SearchEngineClient(builder.requestFactory(() -> factory).build(), resilience,
            endpoints, settings, json);
    }

    @Bean
    SearchIndexMirror searchIndexMirror(SearchEngineKind kind,
                                        ObjectProvider<SearchEngineClient> client, ObjectMapper json) {
        return kind.isCluster() ? new EngineIndexMirror(client.getObject(), json) : SearchIndexMirror.NONE;
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    ProductSearchService engineProductSearchService(SearchEngineClient client, ObjectMapper json,
                                                    HitPricing pricing, FacetLabels facetLabels,
                                                    JdbcTemplate jdbc) {
        return new EngineProductSearchService(client, new EngineQueries(json), pricing, facetLabels, jdbc);
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    SearchEngineBootstrap searchEngineBootstrap(SearchIndexMirror mirror,
                                                com.fashion.commerce.search.api.SearchIndexService index) {
        return new SearchEngineBootstrap((EngineIndexMirror) mirror, index);
    }
}
