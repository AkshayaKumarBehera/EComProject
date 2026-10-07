package com.fashion.commerce.it;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * {@link ProductSearchIT}, unchanged, against Elasticsearch.
 *
 * <p>Every search, facet, sort, typeahead and indexing rule the PostgreSQL
 * engine is held to, the cluster is held to as well — the port's promise that
 * the engine is a deployment decision, checked rather than assumed.
 */
@Tag("search-engine")
class ElasticsearchProductSearchIT extends ProductSearchIT {

    @DynamicPropertySource
    static void engine(DynamicPropertyRegistry registry) {
        SearchEngineContainers.register(registry, "elasticsearch", SearchEngineContainers.elasticsearch());
    }

    /**
     * After, not before: JUnit runs the parent's set-up first, and the market
     * suite indexes its whole world there — emptying the cluster afterwards
     * would delete what the test is about to search.
     */
    @AfterEach
    void emptyCluster() {
        SearchEngineContainers.clear(SearchEngineContainers.elasticsearch(), "elasticsearch");
    }

    @Override
    protected void wipeIndex() {
        super.wipeIndex();
        SearchEngineContainers.clear(SearchEngineContainers.elasticsearch(), "elasticsearch");
    }
}
