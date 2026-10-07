package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.search.api.*;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Search, faceting and sorting served from the index.
 *
 * <p>The index is a projection behind a port, with an Elasticsearch adapter
 * intended to replace this one. So the tests are written against the port rather
 * than the SQL: every one of them should pass unchanged against the other
 * engine, and any that could not is testing the wrong thing.
 */
class ProductSearchIT extends AbstractIntegrationTest {

    @Autowired ProductSearchService search;
    @Autowired SearchIndexService index;
    @Autowired CategoryService categories;
    @Autowired AttributeService attributes;
    @Autowired ProductPublishingService publishing;
    @Autowired OutboxEventProcessor processor;
    @Autowired com.fashion.commerce.pricing.persistence.PriceRowRepository prices;
    @Autowired com.fashion.commerce.inventory.persistence.StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, warehouse;

    @BeforeEach
    void catalogue() {
        storeId = fixtures.store("IN-WEB");
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, ships_orders,
                                   sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', true, true, true) RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);

        for (String code : List.of("women", "women-clothing", "kurtas", "sarees")) {
            categories.create(code);
        }
        categories.addParent("women-clothing", "women");
        categories.addParent("kurtas", "women-clothing");
        categories.addParent("sarees", "women-clothing");
        name("women", "Women"); name("women-clothing", "Clothing");
        name("kurtas", "Kurtas"); name("sarees", "Sarees");

        fixtures.attribute("fabric", "ENUM", false, "cotton", "silk", "linen");
        fixtures.attribute("occasion", "ENUM", true, "everyday", "festive");
        jdbc.update("UPDATE attribute_definition SET facetable = true "
                  + "WHERE code IN ('fabric','occasion')");
    }

    private void name(String code, String label) {
        jdbc.update("""
            INSERT INTO category_translation (category_id, locale, name)
            SELECT id, 'en-IN', ? FROM category WHERE code = ?
            """, label, code);
    }

    /** A published, priced, stocked product with attributes — the indexable shape. */
    private UUID product(String code, String displayName, String category, String price,
                         String fabric, String occasion, int onHand) {
        UUID productId = fixtures.product(code);
        UUID variant = fixtures.variant(productId, code + "-M");
        jdbc.update("""
            INSERT INTO product_translation (product_id, locale, name, summary)
            VALUES (?, 'en-IN', ?, 'Handwoven and lovely')
            """, productId, displayName);
        tx.executeWithoutResult(s -> prices.save(
            com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                variant, "INR", new BigDecimal(price))));
        tx.executeWithoutResult(s -> stock.save(
            new com.fashion.commerce.inventory.domain.StockLevel(variant, warehouse, onHand)));
        categories.assignProduct(code, category);
        tx.executeWithoutResult(s -> {
            attributes.setValue(code, "fabric", AttributeValue.option(fabric));
            if (occasion != null) attributes.addValue(code, "occasion", AttributeValue.option(occasion));
        });
        tx.executeWithoutResult(s -> publishing.publish(code, "IN-WEB"));
        return productId;
    }

    /** Runs the outbox the way the dispatcher would, then drains the rebuild queue. */
    private void indexEverything() {
        for (UUID id : List.copyOf(processor.claimDue(200))) processor.processOne(id);
        tx.executeWithoutResult(s -> index.reindexAll());
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }
    }

    /**
     * Loses every indexed document, as a new or wiped engine would. Engine
     * suites also empty the cluster: PostgreSQL's rows are only half of it there.
     */
    protected void wipeIndex() {
        jdbc.update("DELETE FROM search_document");
    }

    private SearchResult find(String text) {
        return search.search(new SearchQuery(storeId, text, null, Map.of(),
            null, null, null, null, null, 0, 24));
    }

    private SearchResult browse(String category, Map<String, Set<String>> filters, String sort) {
        return search.search(new SearchQuery(storeId, null, category, filters,
            null, null, null, null, sort, 0, 24));
    }

    private List<String> codes(SearchResult result) {
        return result.hits().stream().map(SearchHit::code).toList();
    }

    // ------------------------------------------------------------------ index

    // -------------------------------------------------------------- type-ahead

    @Test
    @DisplayName("three letters mid-word suggest, where a full-text search finds nothing")
    void suggestions_match_before_a_word_is_finished() {
        product("KURTA-1", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        product("KURTA-2", "Anarkali kurta with gota work", "kurtas", "2499", "silk", "festive", 3);
        indexEverything();

        // This is the whole reason the endpoint exists. The text index matches
        // whole words, so a customer three letters in gets nothing from it.
        assertThat(codes(find("kur"))).isEmpty();

        assertThat(search.suggest(storeId, "kur", 8))
            .extracting(ProductSearchService.Suggestion::value)
            .contains("Chikankari cotton kurta", "Anarkali kurta with gota work");
    }

    @Test
    @DisplayName("a suggestion says how many products it would find")
    void suggestions_carry_their_hit_count() {
        product("KURTA-1", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        product("SAREE-1", "Banarasi silk saree", "sarees", "5999", "silk", "festive", 2);
        indexEverything();

        // "Kurtas" is a category both products do not share; one leading to a
        // single result and one leading to forty are different offers.
        assertThat(search.suggest(storeId, "kurta", 8))
            .allSatisfy(suggestion -> assertThat(suggestion.hits()).isPositive());
    }

    @Test
    @DisplayName("a word the customer is reaching for outranks a coincidental near-match")
    void prefix_matches_rank_first() {
        product("KURTA-1", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        product("SAREE-1", "Chanderi silk saree", "sarees", "4999", "silk", "festive", 2);
        indexEverything();

        // Someone typing "chik" means Chikankari, not Chanderi — and trigram
        // closeness alone would happily disagree.
        assertThat(search.suggest(storeId, "chik", 8))
            .extracting(ProductSearchService.Suggestion::value)
            .first().asString().containsIgnoringCase("chikankari");
    }

    @Test
    @DisplayName("publishing a product makes it findable")
    void publishing_indexes() {
        product("KURTA-1", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();

        assertThat(codes(find("chikankari"))).containsExactly("KURTA-1");
    }

    @Test
    @DisplayName("a product with no public price is never indexed")
    void unpriced_is_not_findable() {
        UUID productId = fixtures.product("NOPRICE-1");
        fixtures.variant(productId, "NOPRICE-1-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) "
                  + "VALUES (?, 'en-IN', 'Priceless kurta')", productId);
        categories.assignProduct("NOPRICE-1", "kurtas");
        tx.executeWithoutResult(s -> publishing.publish("NOPRICE-1", "IN-WEB"));
        indexEverything();

        // A product nobody can buy must never reach a results page.
        assertThat(codes(find("priceless"))).isEmpty();
    }

    @Test
    @DisplayName("withdrawing the price removes an already-indexed product")
    void withdrawn_price_removes_the_document() {
        product("KURTA-9", "Discontinued kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();
        assertThat(codes(find("discontinued"))).containsExactly("KURTA-9");

        // Ending a price is how merchandising takes something off sale without
        // unpublishing it. Skipping the rewrite instead of deleting would leave
        // the old document findable — and a shopper clicking it lands on a
        // product with no price.
        jdbc.update("UPDATE price_row SET valid_to = now() - interval '1 minute'");
        tx.executeWithoutResult(s -> index.reindex(
            jdbc.queryForObject("SELECT id FROM product WHERE code='KURTA-9'", UUID.class)));

        assertThat(codes(find("discontinued"))).isEmpty();
    }

    @Test
    @DisplayName("unpublishing removes it from the index")
    void unpublishing_removes() {
        product("KURTA-2", "Anarkali silk kurta", "kurtas", "2499", "silk", "festive", 5);
        indexEverything();
        assertThat(codes(find("anarkali"))).containsExactly("KURTA-2");

        tx.executeWithoutResult(s -> publishing.unpublish("KURTA-2", "IN-WEB"));
        indexEverything();

        // A re-read would find a perfectly healthy ACTIVE product; only an
        // explicit removal takes it out of a store that no longer sells it.
        assertThat(codes(find("anarkali"))).isEmpty();
    }

    @Test
    @DisplayName("a price change reaches the index")
    void price_change_reindexes() {
        product("KURTA-3", "Cotton kurta", "kurtas", "999", "cotton", "everyday", 5);
        indexEverything();
        assertThat(find("cotton kurta").hits().getFirst().priceFrom())
            .isEqualByComparingTo("999");

        jdbc.update("UPDATE price_row SET amount = 1499 WHERE amount = 999");
        tx.executeWithoutResult(s -> index.reindex(
            jdbc.queryForObject("SELECT id FROM product WHERE code='KURTA-3'", UUID.class)));

        assertThat(find("cotton kurta").hits().getFirst().priceFrom())
            .isEqualByComparingTo("1499");
    }

    // ------------------------------------------------------------------- text

    @Test
    @DisplayName("a misspelling still finds the product")
    void fuzzy_matching_works() {
        product("KURTA-4", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();

        // Indian fashion vocabulary has severe transliteration variance, and a
        // search that only matches whole words fails most of it.
        assertThat(codes(find("chikankaari"))).containsExactly("KURTA-4");
    }

    @Test
    @DisplayName("a search matches the category and brand, not only the title")
    void text_covers_more_than_the_name() {
        product("SAREE-1", "Banarasi handloom", "sarees", "4999", "silk", "festive", 3);
        indexEverything();

        // "saree" is nowhere in the product's own name; it is the category.
        assertThat(codes(find("saree"))).containsExactly("SAREE-1");
    }

    @Test
    @DisplayName("a search that finds nothing suggests something close")
    void did_you_mean() {
        product("KURTA-5", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();

        SearchResult result = find("chikankaari palazzo trousers");

        assertThat(result.hits()).isEmpty();
        assertThat(result.didYouMean()).isNotNull();
    }

    @Test
    @DisplayName("a suggestion is not offered when there are results")
    void no_suggestion_when_found() {
        product("KURTA-6", "Chikankari cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();

        // Suggesting an alternative to someone who already has what they asked
        // for is noise.
        assertThat(find("chikankari").didYouMean()).isNull();
    }

    // --------------------------------------------------------------- browsing

    @Test
    @DisplayName("a category filter includes everything beneath it")
    void category_includes_descendants() {
        product("KURTA-7", "Cotton kurta", "kurtas", "1299", "cotton", "everyday", 5);
        product("SAREE-2", "Silk saree", "sarees", "4999", "silk", "festive", 5);
        indexEverything();

        // Ancestors are flattened at index time, so "Women" matches a kurta
        // pinned only to "Kurtas" without a recursive query per search.
        assertThat(codes(browse("women", Map.of(), null)))
            .containsExactlyInAnyOrder("KURTA-7", "SAREE-2");
        assertThat(codes(browse("kurtas", Map.of(), null))).containsExactly("KURTA-7");
    }

    @Test
    @DisplayName("price sorting orders the whole result, not each page")
    void price_sort_is_global() {
        product("P-A", "Alpha kurta", "kurtas", "2499", "cotton", "everyday", 5);
        product("P-B", "Beta kurta", "kurtas", "649", "cotton", "everyday", 5);
        product("P-C", "Gamma kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();

        List<BigDecimal> everything = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            search.search(new SearchQuery(storeId, null, "kurtas", Map.of(), null, null,
                null, null, "price_asc", page, 1)).hits().forEach(h -> everything.add(h.priceFrom()));
        }

        assertThat(everything).map(BigDecimal::doubleValue).containsExactly(649.0, 1299.0, 2499.0);
    }

    @Test
    @DisplayName("attribute values are OR-ed, attributes are AND-ed")
    void filter_logic() {
        product("F-1", "Cotton everyday kurta", "kurtas", "999", "cotton", "everyday", 5);
        product("F-2", "Cotton festive kurta", "kurtas", "1999", "cotton", "festive", 5);
        product("F-3", "Silk festive kurta", "kurtas", "4999", "silk", "festive", 5);
        indexEverything();

        // Ticking two fabrics means "either" — no garment is both at once.
        assertThat(codes(browse("kurtas", Map.of("fabric", Set.of("cotton", "silk")), null)))
            .hasSize(3);
        assertThat(codes(browse("kurtas",
            Map.of("fabric", Set.of("cotton"), "occasion", Set.of("festive")), null)))
            .containsExactly("F-2");
    }

    @Test
    @DisplayName("a facet's counts ignore its own selection so it can be widened")
    void facets_stay_widenable() {
        product("W-1", "Cotton kurta", "kurtas", "999", "cotton", "everyday", 5);
        product("W-2", "Silk kurta", "kurtas", "1999", "silk", "festive", 5);
        product("W-3", "Linen kurta", "kurtas", "1499", "linen", "everyday", 5);
        indexEverything();

        Facets fabric = browse("kurtas", Map.of("fabric", Set.of("cotton")), null).facets()
            .stream().filter(f -> f.code().equals("fabric")).findFirst().orElseThrow();

        // Counting a facet with its own selection applied leaves only "cotton"
        // on screen, and the customer can never add silk without clearing.
        assertThat(fabric.values()).extracting(Facets.Value::code)
            .containsExactlyInAnyOrder("cotton", "silk", "linen");
        assertThat(fabric.values()).filteredOn(v -> v.code().equals("cotton"))
            .allMatch(Facets.Value::selected);
    }

    @Test
    @DisplayName("other facets do narrow with the selection")
    void other_facets_narrow() {
        product("N-1", "Cotton everyday", "kurtas", "999", "cotton", "everyday", 5);
        product("N-2", "Cotton festive", "kurtas", "1999", "cotton", "festive", 5);
        product("N-3", "Silk festive", "kurtas", "4999", "silk", "festive", 5);
        indexEverything();

        Facets occasion = browse("kurtas", Map.of("fabric", Set.of("cotton")), null).facets()
            .stream().filter(f -> f.code().equals("occasion")).findFirst().orElseThrow();

        assertThat(occasion.values()).extracting(Facets.Value::count).containsOnly(1L, 1L);
    }

    @Test
    @DisplayName("the total describes the filtered set")
    void total_matches_the_filter() {
        product("T-1", "Cotton kurta", "kurtas", "999", "cotton", "everyday", 5);
        product("T-2", "Silk kurta", "kurtas", "1999", "silk", "festive", 5);
        indexEverything();

        assertThat(browse("kurtas", Map.of("fabric", Set.of("cotton")), null).totalHits())
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a price band filters on the indexed price")
    void price_band() {
        product("B-1", "Cheap kurta", "kurtas", "649", "cotton", "everyday", 5);
        product("B-2", "Mid kurta", "kurtas", "1499", "cotton", "everyday", 5);
        product("B-3", "Costly kurta", "kurtas", "4999", "cotton", "everyday", 5);
        indexEverything();

        SearchResult result = search.search(new SearchQuery(storeId, null, "kurtas", Map.of(),
            new BigDecimal("1000"), new BigDecimal("2000"), null, null, null, 0, 24));

        assertThat(codes(result)).containsExactly("B-2");
    }

    @Test
    @DisplayName("out-of-stock products are indexed but can be filtered out")
    void stock_filter() {
        product("S-1", "In stock kurta", "kurtas", "999", "cotton", "everyday", 5);
        product("S-2", "Sold out kurta", "kurtas", "1299", "cotton", "everyday", 0);
        indexEverything();

        // Kept in the index deliberately: a sold-out product still answers "do
        // you make this", and hiding it entirely loses that search every time.
        assertThat(codes(browse("kurtas", Map.of(), null))).hasSize(2);

        SearchResult inStock = search.search(new SearchQuery(storeId, null, "kurtas", Map.of(),
            null, null, null, true, null, 0, 24));
        assertThat(codes(inStock)).containsExactly("S-1");
    }

    @Test
    @DisplayName("a browse with no text sorts by newest, not by relevance")
    void browse_defaults_sensibly() {
        product("D-1", "Kurta one", "kurtas", "999", "cotton", "everyday", 5);
        indexEverything();

        // Relevance is identical for every row without a query, so ordering by
        // it would leave a browse page in arbitrary order.
        assertThat(browse("kurtas", Map.of(), null).sort()).isEqualTo("newest");
        assertThat(find("kurta").sort()).isEqualTo("relevance");
    }

    @Test
    @DisplayName("an unknown sort falls back rather than failing")
    void unknown_sort_falls_back() {
        product("U-1", "Kurta one", "kurtas", "999", "cotton", "everyday", 5);
        indexEverything();

        assertThat(browse("kurtas", Map.of(), "'; DROP TABLE search_document--").sort())
            .isEqualTo("newest");
    }

    // ---------------------------------------------------------------- rebuild

    @Test
    @DisplayName("a full rebuild recovers an index that was wiped")
    void rebuild_from_nothing() {
        product("R-1", "Chikankari kurta", "kurtas", "1299", "cotton", "everyday", 5);
        indexEverything();
        assertThat(codes(find("chikankari"))).containsExactly("R-1");

        // Seed and migrated data is written by SQL that emits no events, and a
        // new engine starts empty — so outbox replay is not a backfill and this
        // path has to work.
        wipeIndex();
        assertThat(codes(find("chikankari"))).isEmpty();

        tx.executeWithoutResult(s -> index.reindexAll());
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }

        assertThat(codes(find("chikankari"))).containsExactly("R-1");
    }
}
