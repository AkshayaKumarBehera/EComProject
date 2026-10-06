package com.fashion.commerce.search.domain.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.api.SearchClusterClient;
import com.fashion.commerce.search.domain.FacetLabels;
import com.fashion.commerce.search.domain.HitPricing;
import com.fashion.commerce.search.domain.SearchIndexMirror;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;


/**
 * Chooses the search engine ({@code commerce.search.engine}).
 *
 * <p>{@code postgres} — the default — wires nothing from this package: the
 * PostgreSQL service and a no-op mirror. {@code opensearch} or
 * {@code elasticsearch} mirrors every indexed document into the cluster and
 * serves search from it, through the {@link SearchClusterClient} the
 * 3PIntegration module registers for the same setting.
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
            @Value("${commerce.search.cluster.shards:1}") int shards,
            @Value("${commerce.search.cluster.replicas:1}") int replicas,
            @Value("${commerce.search.cluster.refresh-on-write:false}") boolean refreshOnWrite) {
        return new SearchClusterSettings(kind, indexName, shards, replicas, refreshOnWrite);
    }

    /** The cluster client is the 3PIntegration module's; startup fails here if it is missing. */
    @Bean
    @ConditionalOnExpression(CLUSTER)
    EngineCluster engineCluster(SearchClusterClient client, SearchClusterSettings settings,
                                ObjectMapper json) {
        return new EngineCluster(client, settings, json);
    }

    @Bean
    SearchIndexMirror searchIndexMirror(SearchEngineKind kind,
                                        ObjectProvider<EngineCluster> cluster, ObjectMapper json) {
        return kind.isCluster() ? new EngineIndexMirror(cluster.getObject(), json) : SearchIndexMirror.NONE;
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    ProductSearchService engineProductSearchService(EngineCluster cluster, ObjectMapper json,
                                                    HitPricing pricing, FacetLabels facetLabels,
                                                    JdbcTemplate jdbc) {
        return new EngineProductSearchService(cluster, new EngineQueries(json), pricing, facetLabels, jdbc);
    }

    @Bean
    @ConditionalOnExpression(CLUSTER)
    SearchEngineBootstrap searchEngineBootstrap(SearchIndexMirror mirror,
                                                com.fashion.commerce.search.api.SearchIndexService index) {
        return new SearchEngineBootstrap((EngineIndexMirror) mirror, index);
    }
}
