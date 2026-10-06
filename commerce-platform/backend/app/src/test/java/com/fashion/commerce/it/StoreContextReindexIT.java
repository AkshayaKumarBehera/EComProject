package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.search.api.SearchQuery;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * A store's search index follows its markets, not only its products.
 *
 * <p>The storefront searches within the shopper's market and shows only
 * products priced for it, and those per-market prices are computed when a
 * document is built. Activating a market, enabling a currency or adding a
 * website is not a product event, so the index used to stay as it was — and
 * the dev storefront found nothing at all for weeks, because every market had
 * been set up after the last rebuild.
 */
class StoreContextReindexIT extends AbstractIntegrationTest {

    @Autowired SearchIndexService index;
    @Autowired ProductSearchService search;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired OutboxEventProcessor processor;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, market, websiteMarket;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CTX-STORE");
        categories.create("ctx-cat");
        UUID product = fixtures.product("CTX-KURTA");
        UUID variant = fixtures.variant(product, "CTX-KURTA-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) VALUES (?,'en-IN','Ctx Kurta')",
            product);
        categories.assignProduct("CTX-KURTA", "ctx-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variant, "INR", new BigDecimal("999")).store(storeId)));
        tx.executeWithoutResult(s -> publishing.publish("CTX-KURTA", "CTX-STORE"));
        for (UUID id : List.copyOf(processor.claimDue(200))) processor.processOne(id);

        market = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('CTX-IN', 'CTX-IN', 'ACTIVE', 'IN', 'NONE', 'ctx-in') RETURNING id
            """, UUID.class);
        UUID website = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, status, domain, base_url, country)
            VALUES (?, 'CTX-WEB', 'Ctx', 'ACTIVE', 'ctx.example', 'https://ctx.example', 'IN')
            RETURNING id
            """, UUID.class, storeId);
        websiteMarket = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, default_currency)
            VALUES (?, ?, 'DRAFT', 'INR') RETURNING id
            """, UUID.class, website, market);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled)
            VALUES (?, 'INR', true)
            """, websiteMarket);

        // Build the index for the configuration as it stands: the market is
        // still a draft, so nothing is priced for it.
        requeue();
        drain();
    }

    private void drain() {
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }
    }

    private long hitsInMarket() {
        return search.search(new SearchQuery(storeId, market, websiteMarket, "INR", "kurta", null,
            Map.of(), null, null, null, null, null, 0, 24)).totalHits();
    }

    private int requeue() {
        Integer stores = tx.execute(s -> index.requeueStoresWithChangedContext());
        return stores == null ? 0 : stores;
    }

    private long queued() {
        return jdbc.queryForObject("SELECT count(*) FROM search_reindex_queue", Long.class);
    }

    @Test
    @DisplayName("activating a market makes the store's products findable in it")
    void activating_a_market_reindexes_the_store() {
        assertThat(hitsInMarket()).as("a draft market has no prices in the index").isZero();

        jdbc.update("UPDATE website_market SET status = 'ACTIVE' WHERE id = ?", websiteMarket);
        assertThat(requeue()).isEqualTo(1);
        drain();

        assertThat(hitsInMarket()).isEqualTo(1);
    }

    @Test
    @DisplayName("an unchanged configuration queues nothing")
    void unchanged_configuration_is_left_alone() {
        assertThat(requeue()).isZero();
        assertThat(queued()).isZero();
    }

    @Test
    @DisplayName("enabling a currency is a change too")
    void a_new_currency_reindexes() {
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled)
            VALUES (?, 'USD', true)
            """, websiteMarket);

        assertThat(requeue()).isEqualTo(1);
        assertThat(queued()).as("the store's one published product").isEqualTo(1);
    }

    @Test
    @DisplayName("only the store that changed is rebuilt")
    void other_stores_are_not_queued() {
        UUID other = fixtures.store("CTX-OTHER");
        requeue();   // first sight of CTX-OTHER
        drain();

        jdbc.update("UPDATE website_market SET status = 'ACTIVE' WHERE id = ?", websiteMarket);

        assertThat(requeue()).isEqualTo(1);
        assertThat(jdbc.queryForObject(
            "SELECT fingerprint FROM search_store_context WHERE store_id = ?", String.class, other))
            .isNotNull();
    }
}
