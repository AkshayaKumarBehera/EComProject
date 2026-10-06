package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.search.api.SearchQuery;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * A search cluster that does not answer is reported, never disguised.
 *
 * <p>An empty result would read as "we do not sell that" to every shopper for
 * as long as the cluster was down, and an indexing pass that swallowed the
 * failure would leave products missing from search with nothing left to retry
 * them. Neither may happen. No container here: the cluster is a closed port.
 */
class SearchEngineUnavailableIT extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void unreachableCluster(DynamicPropertyRegistry registry) {
        registry.add("commerce.search.engine", () -> "opensearch");
        registry.add("external-apis.integrations.search.mode", () -> "REAL");
        // Port 9 (discard) — nothing listens; the connection is refused at once.
        registry.add("external-apis.integrations.search.real.base-url", () -> "http://127.0.0.1:9");
        registry.add("commerce.search.cluster.connect-timeout", () -> "500ms");
    }

    @Autowired ProductSearchService search;
    @Autowired SearchIndexService index;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("the application starts with the cluster down")
    void starts_without_the_cluster() {
        assertThat(search.getClass().getSimpleName()).isEqualTo("EngineProductSearchService");
    }

    @Test
    @DisplayName("a search is a 503, not an empty result")
    void search_reports_unavailable() {
        UUID storeId = fixtures.store("DOWN-STORE");

        assertThatThrownBy(() -> search.search(new SearchQuery(storeId, "kurta", null, Map.of(),
                null, null, null, null, null, 0, 24)))
            .isInstanceOfSatisfying(BusinessException.class, e -> {
                assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(e.getCode()).isEqualTo("search.unavailable");
            });
        assertThatThrownBy(() -> search.suggest(storeId, "kur", 5))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a product that could not be mirrored stays queued for the next pass")
    void failed_indexing_stays_queued() {
        UUID storeId = fixtures.store("DOWN-STORE");
        categories.create("down-cat");
        UUID product = fixtures.product("DOWN-KURTA");
        UUID variant = fixtures.variant(product, "DOWN-KURTA-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) VALUES (?,'en-IN','Down kurta')",
            product);
        categories.assignProduct("DOWN-KURTA", "down-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variant, "INR", new BigDecimal("999")).store(storeId)));
        tx.executeWithoutResult(s -> publishing.publish("DOWN-KURTA", "DOWN-STORE"));
        jdbc.update("DELETE FROM search_reindex_queue");
        jdbc.update("INSERT INTO search_reindex_queue (product_id) VALUES (?)", product);

        assertThatThrownBy(() -> tx.execute(s -> index.drainQueue(100)))
            .isInstanceOf(RuntimeException.class);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM search_reindex_queue WHERE product_id = ?",
            Long.class, product)).as("rolled back with the failed pass, so it is retried").isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM search_document WHERE product_id = ?",
            Long.class, product)).as("and PostgreSQL did not move ahead of the cluster").isZero();
    }
}
