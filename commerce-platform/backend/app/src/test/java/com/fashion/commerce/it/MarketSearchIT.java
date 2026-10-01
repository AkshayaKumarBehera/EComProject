package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.catalog.domain.ProductMarket;
import com.fashion.commerce.catalog.domain.ProductMarketId;
import com.fashion.commerce.catalog.persistence.ProductMarketRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.api.SearchHit;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.search.api.SearchQuery;
import com.fashion.commerce.search.api.SearchResult;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A product withdrawn in a market must not be findable there.
 *
 * <p>Search is the last surface where a withdrawal could still show: the product
 * page 404s and the grid excludes it, so a search result would be the one place
 * a shopper could still see and click it.
 *
 * <p>Filtered at query time rather than indexed per market, which is the
 * trade-off worth stating: a document per (product, market) multiplies the index
 * by the number of markets and must be rebuilt whenever a withdrawal changes,
 * while withdrawals are rare and few.
 */
class MarketSearchIT extends AbstractIntegrationTest {

    @Autowired ProductSearchService search;
    @Autowired SearchIndexService index;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired ProductMarketRepository productMarkets;
    @Autowired PriceRowRepository prices;
    @Autowired OutboxEventProcessor processor;
    @Autowired com.fashion.commerce.inventory.persistence.StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID warehouse;
    UUID keptProduct;
    UUID withdrawnProduct;
    UUID india;
    UUID uk;

    @BeforeEach
    void world() {
        storeId = fixtures.store("SEARCH-STORE");
        // A search document carries stock, so the store needs somewhere to hold it.
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, ships_orders,
                                   sourcing_enabled, active)
            VALUES ('SCH-DC','SCH-DC','DISTRIBUTION_CENTER','19', true, true, true) RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);
        categories.create("search-cat");

        india = market("SCH-IN", "IN");
        uk = market("SCH-GB", "GB");

        keptProduct = published("KEPT-KURTA", "Kept Kurta");
        withdrawnProduct = published("GONE-KURTA", "Gone Kurta");

        tx.executeWithoutResult(s -> {
            ProductMarket row = new ProductMarket(new ProductMarketId(withdrawnProduct, uk));
            row.withdraw("merch@example.com", Instant.now());
            productMarkets.save(row);
        });

        indexEverything();
    }

    /**
     * Indexing is event-driven: publishing enqueues, the outbox dispatches and
     * the index drains. Calling reindexAll alone leaves the queue full and every
     * search returns nothing — which reads as a bug in the query under test.
     */
    private void indexEverything() {
        for (UUID id : List.copyOf(processor.claimDue(200))) processor.processOne(id);
        tx.executeWithoutResult(s -> index.reindexAll());
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }
    }

    private UUID market(String code, String country) {
        return jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
    }

    private UUID published(String code, String name) {
        UUID productId = fixtures.product(code);
        UUID variantId = fixtures.variant(productId, code + "-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) VALUES (?,'en-IN',?)",
            productId, name);
        categories.assignProduct(code, "search-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        tx.executeWithoutResult(s -> stock.save(
            new com.fashion.commerce.inventory.domain.StockLevel(variantId, warehouse, 10)));
        tx.executeWithoutResult(s -> publishing.publish(code, "SEARCH-STORE"));
        return productId;
    }

    private SearchResult searchIn(UUID marketId, String text) {
        return search.search(new SearchQuery(storeId, marketId, text, null, Map.of(),
            null, null, null, null, null, 0, 24));
    }

    @Test
    @DisplayName("a withdrawn product is not findable in the market it left")
    void withdrawn_product_is_not_searchable() {
        assertThat(searchIn(india, "kurta").hits()).extracting(SearchHit::code)
            .containsExactlyInAnyOrder("KEPT-KURTA", "GONE-KURTA");

        assertThat(searchIn(uk, "kurta").hits()).extracting(SearchHit::code)
            .as("the last surface where a withdrawal could still be seen and clicked")
            .containsExactly("KEPT-KURTA");
    }

    @Test
    @DisplayName("the result total drops with the results, not independently of them")
    void total_matches_the_hits() {
        SearchResult ukResult = searchIn(uk, "kurta");

        assertThat(ukResult.hits()).hasSize(1);
        assertThat(ukResult.totalHits())
            .as("results and total are built from one WHERE, so they cannot disagree")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("one index serves every market — withdrawal does not require reindexing")
    void index_is_not_per_market() {
        Long documents = jdbc.queryForObject(
            "SELECT count(*) FROM search_document WHERE store_id = ?", Long.class, storeId);

        assertThat(documents)
            .as("two products, one document each, however many markets the store serves")
            .isEqualTo(2);
    }

    @Test
    @DisplayName("a search with no market is unchanged, as before markets existed")
    void null_market_searches_store_wide() {
        assertThat(searchIn(null, "kurta").hits()).extracting(SearchHit::code)
            .containsExactlyInAnyOrder("KEPT-KURTA", "GONE-KURTA");
    }

    @Test
    @DisplayName("search replaces the index projection with the authored market price")
    void search_uses_live_market_currency_price() {
        UUID variantId = jdbc.queryForObject(
            "SELECT id FROM product_variant WHERE product_id = ? LIMIT 1", UUID.class, keptProduct);
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "GBP", new BigDecimal("49")).market(uk)));

        SearchResult result = search.search(new SearchQuery(storeId, uk, "GBP", "kurta", null,
            Map.of(), null, null, null, null, null, 0, 24));

        assertThat(result.hits()).hasSize(1);
        assertThat(result.hits().getFirst().priceFrom()).isEqualByComparingTo("49");
    }
}
