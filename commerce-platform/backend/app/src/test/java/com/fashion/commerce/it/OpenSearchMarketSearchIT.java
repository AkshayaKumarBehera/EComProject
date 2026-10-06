package com.fashion.commerce.it;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** {@link MarketSearchIT}, unchanged, against OpenSearch: withdrawals and market prices. */
@Tag("search-engine")
class OpenSearchMarketSearchIT extends MarketSearchIT {

    @DynamicPropertySource
    static void engine(DynamicPropertyRegistry registry) {
        SearchEngineContainers.register(registry, "opensearch", SearchEngineContainers.openSearch());
    }

    /**
     * After, not before: JUnit runs the parent's set-up first, and the market
     * suite indexes its whole world there — emptying the cluster afterwards
     * would delete what the test is about to search.
     */
    @AfterEach
    void emptyCluster() {
        SearchEngineContainers.clear(SearchEngineContainers.openSearch(), "opensearch");
    }
}
