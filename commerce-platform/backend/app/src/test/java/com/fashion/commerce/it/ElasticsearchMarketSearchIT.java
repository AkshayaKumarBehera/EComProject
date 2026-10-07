package com.fashion.commerce.it;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** {@link MarketSearchIT}, unchanged, against Elasticsearch: withdrawals and market prices. */
@Tag("search-engine")
class ElasticsearchMarketSearchIT extends MarketSearchIT {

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
}
