package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import java.util.ArrayList;
import java.util.Comparator;
import com.fashion.commerce.catalog.api.AttributeService;
import com.fashion.commerce.catalog.api.AttributeValue;
import com.fashion.commerce.catalog.api.Facet;
import java.util.Map;
import java.util.Set;
import com.fashion.commerce.catalog.api.ProductFilter;
import com.fashion.commerce.catalog.api.ProductListItem;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Navigation and listing — the two endpoints a category page needs.
 *
 * <p>The listing query is the one worth scrutiny. It resolves a price range per
 * product in a single statement mirroring {@code PriceRow.specificity()}, because
 * the alternative was a detail call per tile, and a naive {@code MIN(amount)}
 * would advertise prices nobody can be charged.
 */
class CatalogBrowseIT extends AbstractIntegrationTest {

    @Autowired CatalogNavigationService navigation;
    @Autowired ProductListingService listings;
    @Autowired AttributeService attributes;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;

    @BeforeEach
    void taxonomy() {
        storeId = fixtures.store("IN-WEB");

        // Women > Clothing > Kurtas, and a cross-cutting Collections branch.
        for (String code : List.of("women", "women-clothing", "kurtas", "sarees",
                                   "women-collections", "festive")) {
            categories.create(code);
        }
        categories.addParent("women-clothing", "women");
        categories.addParent("women-collections", "women");
        categories.addParent("kurtas", "women-clothing");
        categories.addParent("sarees", "women-clothing");
        categories.addParent("festive", "women-collections");

        name("women", "Women"); name("women-clothing", "Clothing");
        name("kurtas", "Kurtas"); name("sarees", "Sarees");
        name("women-collections", "Collections"); name("festive", "Festive Edit");

        // Navigation lists what this store sells, so the leaves need something
        // in them for their ancestors to appear. Deliberately unpriced: a
        // listing requires a public price and so ignores these, which keeps
        // every product-count assertion below reading exactly as it did.
        stockOnly("kurtas", "NAV-KURTA");
        stockOnly("sarees", "NAV-SAREE");
        stockOnly("festive", "NAV-FESTIVE");
    }

    /** In the menu, absent from listings — published but carrying no price. */
    private void stockOnly(String categoryCode, String productCode) {
        fixtures.product(productCode);
        categories.assignProduct(productCode, categoryCode);
        publishing.publish(productCode, "IN-WEB");
    }

    private void name(String code, String label) {
        jdbc.update("""
            INSERT INTO category_translation (category_id, locale, name)
            SELECT id, 'en-IN', ? FROM category WHERE code = ?
            """, label, code);
    }

    /** A published product with one variant and a price. */
    private UUID product(String code, String label, String categoryCode, String price) {
        UUID productId = fixtures.product(code);
        UUID variantId = fixtures.variant(productId, code + "-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) VALUES (?,'en-IN',?)",
            productId, label);
        categories.assignProduct(code, categoryCode);
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variantId, "INR", new BigDecimal(price))));
        publishing.publish(code, "IN-WEB");
        return productId;
    }

    // ---------------------------------------------------------- navigation

    @Test
    @DisplayName("the tree nests departments, groups and garment types")
    void tree_is_three_levels() {
        List<CategoryNode> tree = navigation.navigationTree(storeId, "en-IN");

        assertThat(tree).extracting(CategoryNode::code).contains("women");
        CategoryNode women = tree.stream().filter(n -> n.code().equals("women")).findFirst().orElseThrow();

        assertThat(women.name()).isEqualTo("Women");
        assertThat(women.children()).extracting(CategoryNode::code)
            .containsExactlyInAnyOrder("women-clothing", "women-collections");

        CategoryNode clothing = women.children().stream()
            .filter(n -> n.code().equals("women-clothing")).findFirst().orElseThrow();
        assertThat(clothing.children()).extracting(CategoryNode::code)
            .containsExactlyInAnyOrder("kurtas", "sarees");
    }

    @Test
    @DisplayName("each node carries the path taken to reach it")
    void nodes_carry_their_path() {
        CategoryNode kurtas = navigation.category("kurtas", storeId, "en-IN").orElseThrow();

        assertThat(kurtas.path())
            .as("breadcrumbs and canonical URLs need the route, which the graph alone cannot give")
            .isEqualTo("/women/women-clothing/kurtas");
    }

    @Test
    @DisplayName("breadcrumb runs from the root down to the category")
    void breadcrumb_is_ordered() {
        assertThat(navigation.breadcrumb("kurtas", storeId, "en-IN"))
            .extracting(CategoryNode::code)
            .containsExactly("women", "women-clothing", "kurtas");
    }

    @Test
    @DisplayName("a missing translation degrades to the code, never to a blank menu item")
    void missing_translation_falls_back() {
        categories.create("untranslated");
        categories.addParent("untranslated", "women");
        // Stocked, because an empty category is not in this store's menu at all
        // — and a category that never appears cannot demonstrate how its name
        // degrades when it does.
        stockOnly("untranslated", "NAV-UNTRANSLATED");

        CategoryNode node = navigation.category("untranslated", storeId, "en-IN").orElseThrow();
        assertThat(node.name()).isEqualTo("untranslated");
    }

    // ------------------------------------------------------------- listing

    @Test
    @DisplayName("a parent category lists products from its descendants")
    void listing_includes_descendants() {
        product("KURTA-1", "Chikankari kurta", "kurtas", "1299");
        product("SAREE-1", "Banarasi saree",  "sarees", "4999");

        // Nothing is pinned to "women" itself; a listing that ignored descendants
        // would be empty, which is not what a customer means by "Women".
        ProductPage page = listings.inCategory("women", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24);

        assertThat(page.items()).extracting(ProductListItem::code)
            .containsExactlyInAnyOrder("KURTA-1", "SAREE-1");
        assertThat(page.totalItems()).isEqualTo(2);
    }

    @Test
    @DisplayName("a tile carries the name and price a grid actually needs")
    void listing_carries_display_fields() {
        product("KURTA-1", "Chikankari kurta", "kurtas", "1299");

        ProductListItem item = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24)
            .items().getFirst();

        assertThat(item.name()).isEqualTo("Chikankari kurta");
        assertThat(item.priceFrom()).isEqualByComparingTo("1299");
        assertThat(item.priceVaries()).isFalse();
    }

    @Test
    @DisplayName("a style with SKUs at different prices reports a range")
    void listing_reports_a_range() {
        UUID productId = product("KURTA-2", "Anarkali kurta", "kurtas", "1299");
        UUID xxl = fixtures.variant(productId, "KURTA-2-XXL");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(xxl, "INR", new BigDecimal("1499"))));

        ProductListItem item = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24)
            .items().getFirst();

        assertThat(item.priceVaries()).isTrue();
        assertThat(item.priceFrom()).isEqualByComparingTo("1299");
        assertThat(item.priceTo()).isEqualByComparingTo("1499");
    }

    @Test
    @DisplayName("a segment-only price never reaches a public listing")
    void segment_prices_are_excluded() {
        UUID productId = product("KURTA-3", "Cotton kurta", "kurtas", "1299");
        UUID insiders = fixtures.segment("INSIDERS");
        UUID variantId = jdbc.queryForObject(
            "SELECT id FROM product_variant WHERE product_id = ? LIMIT 1", UUID.class, productId);
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("499")).segment(insiders)));

        ProductListItem item = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24)
            .items().getFirst();

        assertThat(item.priceFrom())
            .as("advertising ₹499 to everyone when only members can pay it is false")
            .isEqualByComparingTo("1299");
    }

    @Test
    @DisplayName("an unpublished product is absent from the listing")
    void unpublished_products_are_hidden() {
        product("KURTA-1", "Chikankari kurta", "kurtas", "1299");
        UUID hidden = fixtures.product("KURTA-HIDDEN");
        fixtures.variant(hidden, "KURTA-HIDDEN-M");
        categories.assignProduct("KURTA-HIDDEN", "kurtas");

        assertThat(listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24).items())
            .extracting(ProductListItem::code)
            .containsExactly("KURTA-1");
    }

    @Test
    @DisplayName("a product with no resolvable price is omitted rather than shown blank")
    void unpriced_products_are_omitted() {
        UUID unpriced = fixtures.product("KURTA-NOPRICE");
        fixtures.variant(unpriced, "KURTA-NOPRICE-M");
        categories.assignProduct("KURTA-NOPRICE", "kurtas");
        publishing.publish("KURTA-NOPRICE", "IN-WEB");

        assertThat(listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24).items())
            .isEmpty();
    }

    @Test
    @DisplayName("price sorting orders by the resolved price")
    void sorts_by_price() {
        product("A", "Cheap kurta", "kurtas", "899");
        product("B", "Mid kurta",   "kurtas", "1899");
        product("C", "Dear kurta",  "kurtas", "3899");

        assertThat(listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "price_asc", 0, 24).items())
            .extracting(ProductListItem::code).containsExactly("A", "B", "C");
        assertThat(listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "price_desc", 0, 24).items())
            .extracting(ProductListItem::code).containsExactly("C", "B", "A");
    }

    @Test
    @DisplayName("an unknown sort falls back rather than failing")
    void unknown_sort_is_safe() {
        product("KURTA-1", "Chikankari kurta", "kurtas", "1299");

        // The sort clause is interpolated into SQL, so anything not on the
        // allow-list must never reach the query.
        ProductPage page = listings.inCategory("kurtas", storeId, "en-IN",
            ProductFilter.none(), "price_asc; DROP TABLE product--", 0, 24);

        assertThat(page.sort()).isEqualTo("newest");
        assertThat(page.items()).hasSize(1);
    }

    @Test
    @DisplayName("paging reports totals across the whole category")
    void paging_reports_totals() {
        for (int i = 0; i < 5; i++) product("K" + i, "Kurta " + i, "kurtas", "999");

        ProductPage first = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 2);
        assertThat(first.items()).hasSize(2);
        assertThat(first.totalItems()).isEqualTo(5);
        assertThat(first.totalPages()).isEqualTo(3);
        assertThat(first.hasNext()).isTrue();

        assertThat(listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 2, 2).hasNext())
            .isFalse();
    }

    // ------------------------------------------------------------- sorting

    /** Six prices, deliberately out of insertion order, spanning three pages of two. */
    private void priceLadder() {
        product("P-A", "A", "kurtas", "2499");
        product("P-B", "B", "kurtas", "649");
        product("P-C", "C", "kurtas", "4999");
        product("P-D", "D", "kurtas", "999");
        product("P-E", "E", "kurtas", "1299");
        product("P-F", "F", "kurtas", "799");
    }

    private List<BigDecimal> pricesOnPage(String sort, int page, int size) {
        return listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), sort, page, size)
            .items().stream().map(ProductListItem::priceFrom).toList();
    }

    @Test
    @DisplayName("price_asc orders the whole listing, not each page on its own")
    void price_sort_spans_pages() {
        priceLadder();

        // The bug this pins: prices used to be resolved for a page that had
        // already been chosen by date, so each page was sorted in isolation and
        // page 2 could be cheaper than page 1. Reading the pages in order is the
        // only way to see it — any single page looks perfectly sorted.
        List<BigDecimal> everything = new ArrayList<>();
        for (int page = 0; page < 3; page++) everything.addAll(pricesOnPage("price_asc", page, 2));

        // Compared by value, not by BigDecimal.equals — 649.00 and 649.0000 are
        // the same price and a scale difference is not a sorting failure.
        assertThat(everything).map(BigDecimal::doubleValue)
            .containsExactly(649.0, 799.0, 999.0, 1299.0, 2499.0, 4999.0);
    }

    @Test
    @DisplayName("price_desc likewise")
    void price_desc_spans_pages() {
        priceLadder();

        List<BigDecimal> everything = new ArrayList<>();
        for (int page = 0; page < 3; page++) everything.addAll(pricesOnPage("price_desc", page, 2));

        assertThat(everything).isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    @DisplayName("paging shows every product exactly once")
    void paging_neither_drops_nor_repeats() {
        priceLadder();

        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 4; page++) {
            listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "price_asc", page, 2)
                .items().forEach(item -> seen.add(item.code()));
        }

        // Without a tiebreaker after the sort key, equal values can be ordered
        // differently per query and a product slips between two pages.
        assertThat(seen).containsExactlyInAnyOrder("P-A", "P-B", "P-C", "P-D", "P-E", "P-F");
    }

    @Test
    @DisplayName("products at the same price still page deterministically")
    void ties_do_not_shuffle() {
        product("T-1", "One", "kurtas", "1499");
        product("T-2", "Two", "kurtas", "1499");
        product("T-3", "Three", "kurtas", "1499");

        List<String> first = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "price_asc", 0, 2)
            .items().stream().map(ProductListItem::code).toList();
        List<String> again = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "price_asc", 0, 2)
            .items().stream().map(ProductListItem::code).toList();

        assertThat(first).isEqualTo(again);
    }

    @Test
    @DisplayName("the total counts the products that are actually shown")
    void total_matches_the_rows() {
        product("PRICED-1", "Priced", "kurtas", "1299");

        // Published and visible, but with no price at all: unbuyable, so it must
        // not be listed — and must not be counted either. The count and the page
        // used to apply different rules, which made the last page come back short.
        UUID unpriced = fixtures.product("UNPRICED-1");
        fixtures.variant(unpriced, "UNPRICED-1-M");
        jdbc.update("INSERT INTO product_category (product_id, category_id) "
                  + "VALUES (?, (SELECT id FROM category WHERE code = 'kurtas'))", unpriced);
        publishing.publish("UNPRICED-1", "IN-WEB");

        var page = listings.inCategory("kurtas", storeId, "en-IN", ProductFilter.none(), "newest", 0, 24);

        assertThat(page.items()).hasSize(1);
        assertThat(page.totalItems())
            .as("a total that counts rows the page then drops overstates the results")
            .isEqualTo(1);
    }

    // -------------------------------------------------------------- facets

    /** Four kurtas across two fabrics and two occasions, deliberately overlapping. */
    private void filterable() {
        fixtures.attribute("fabric", "ENUM", false, "cotton", "linen", "silk");
        fixtures.attribute("occasion", "ENUM", true, "everyday", "festive");
        jdbc.update("UPDATE attribute_definition SET facetable = true "
                  + "WHERE code IN ('fabric','occasion')");

        product("F-COTTON-DAY",  "Cotton everyday",  "kurtas", "999");
        product("F-COTTON-FEST", "Cotton festive",   "kurtas", "1999");
        product("F-LINEN-DAY",   "Linen everyday",   "kurtas", "1499");
        product("F-SILK-FEST",   "Silk festive",     "kurtas", "4999");

        tx.executeWithoutResult(s -> {
            attributes.setValue("F-COTTON-DAY",  "fabric", AttributeValue.option("cotton"));
            attributes.setValue("F-COTTON-FEST", "fabric", AttributeValue.option("cotton"));
            attributes.setValue("F-LINEN-DAY",   "fabric", AttributeValue.option("linen"));
            attributes.setValue("F-SILK-FEST",   "fabric", AttributeValue.option("silk"));
            attributes.addValue("F-COTTON-DAY",  "occasion", AttributeValue.option("everyday"));
            attributes.addValue("F-COTTON-FEST", "occasion", AttributeValue.option("festive"));
            attributes.addValue("F-LINEN-DAY",   "occasion", AttributeValue.option("everyday"));
            attributes.addValue("F-SILK-FEST",   "occasion", AttributeValue.option("festive"));
        });
    }

    private ProductPage filtered(Map<String, Set<String>> selection) {
        return listings.inCategory("kurtas", storeId, "en-IN",
            new ProductFilter(selection, null, null, null), "newest", 0, 24);
    }

    private Facet facet(ProductPage page, String code) {
        return page.facets().stream().filter(f -> f.code().equals(code)).findFirst().orElseThrow();
    }

    private long count(Facet facet, String option) {
        return facet.values().stream().filter(v -> v.code().equals(option))
            .findFirst().map(Facet.Value::count).orElse(0L);
    }

    @Test
    @DisplayName("facet counts describe the unfiltered listing")
    void facets_count_the_listing() {
        filterable();

        ProductPage page = filtered(Map.of());

        assertThat(count(facet(page, "fabric"), "cotton")).isEqualTo(2);
        assertThat(count(facet(page, "fabric"), "linen")).isEqualTo(1);
        assertThat(count(facet(page, "occasion"), "festive")).isEqualTo(2);
    }

    @Test
    @DisplayName("selecting a fabric narrows the grid")
    void filter_narrows_the_results() {
        filterable();

        ProductPage page = filtered(Map.of("fabric", Set.of("cotton")));

        assertThat(page.items()).extracting("code")
            .containsExactlyInAnyOrder("F-COTTON-DAY", "F-COTTON-FEST");
        assertThat(page.totalItems())
            .as("the total has to describe the filtered set, not the category")
            .isEqualTo(2);
    }

    @Test
    @DisplayName("two values of one attribute are OR-ed")
    void values_within_an_attribute_are_or_ed() {
        filterable();

        ProductPage page = filtered(Map.of("fabric", Set.of("cotton", "linen")));

        // Ticking two fabrics means "either", not "both" — no garment is cotton
        // and linen at once, so AND here would always return nothing.
        assertThat(page.items()).hasSize(3);
    }

    @Test
    @DisplayName("two attributes are AND-ed")
    void attributes_are_and_ed() {
        filterable();

        ProductPage page = filtered(Map.of(
            "fabric", Set.of("cotton"), "occasion", Set.of("festive")));

        assertThat(page.items()).extracting("code").containsExactly("F-COTTON-FEST");
    }

    @Test
    @DisplayName("a facet's own counts ignore its own selection, so it can still be widened")
    void selected_facet_stays_widenable() {
        filterable();

        ProductPage page = filtered(Map.of("fabric", Set.of("cotton")));
        Facet fabric = facet(page, "fabric");

        // The dead-end facet: counting a facet with its own selection applied
        // leaves only "cotton (2)" on screen, and the customer can never add
        // linen without clearing everything.
        assertThat(fabric.values()).extracting("code")
            .containsExactlyInAnyOrder("cotton", "linen", "silk");
        assertThat(count(fabric, "linen")).isEqualTo(1);
        assertThat(fabric.values()).filteredOn(v -> v.code().equals("cotton"))
            .allMatch(Facet.Value::selected);
    }

    @Test
    @DisplayName("other facets do reflect the selection")
    void other_facets_narrow() {
        filterable();

        Facet occasion = facet(filtered(Map.of("fabric", Set.of("cotton"))), "occasion");

        // Only the two cotton kurtas are in play, one of each occasion.
        assertThat(count(occasion, "everyday")).isEqualTo(1);
        assertThat(count(occasion, "festive")).isEqualTo(1);
    }

    @Test
    @DisplayName("a price band filters on the resolved price")
    void price_band_filters() {
        filterable();

        ProductPage page = listings.inCategory("kurtas", storeId, "en-IN",
            new ProductFilter(Map.of(), new BigDecimal("1000"), new BigDecimal("2000"), null),
            "price_asc", 0, 24);

        assertThat(page.items()).extracting("code")
            .containsExactly("F-LINEN-DAY", "F-COTTON-FEST");
    }

    @Test
    @DisplayName("an unknown facet value returns nothing rather than everything")
    void unknown_value_matches_nothing() {
        filterable();

        // Failing open would silently ignore a typo in a shared link and show the
        // customer a listing that does not match the filter chips above it.
        assertThat(filtered(Map.of("fabric", Set.of("velvet"))).items()).isEmpty();
    }

    @Test
    @DisplayName("a facet with only one value is not offered")
    void single_valued_facets_are_dropped() {
        fixtures.attribute("fabric", "ENUM", false, "cotton");
        jdbc.update("UPDATE attribute_definition SET facetable = true WHERE code = 'fabric'");
        product("ONE-1", "One", "kurtas", "999");
        product("ONE-2", "Two", "kurtas", "1099");
        tx.executeWithoutResult(s -> {
            attributes.setValue("ONE-1", "fabric", AttributeValue.option("cotton"));
            attributes.setValue("ONE-2", "fabric", AttributeValue.option("cotton"));
        });

        // Every product matches it, so ticking it would change nothing.
        assertThat(filtered(Map.of()).facets()).isEmpty();
    }
}
