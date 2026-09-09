package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.review.api.ReviewService;
import com.fashion.commerce.review.api.ReviewView;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The rest of the OCC product surface.
 *
 * <p>Asserted on the JSON paths an OOTB client actually reads, through the real
 * filter chain and with a real token — the security contract is part of what is
 * under test, not scaffolding around it.
 */
@AutoConfigureMockMvc
class OccProductApiIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoryService categories;
    @Autowired AttributeService attributes;
    @Autowired ProductPublishingService publishing;
    @Autowired ProductReferenceService references;
    @Autowired MediaService media;
    @Autowired ReviewService reviews;
    @Autowired SearchIndexService index;
    @Autowired OutboxEventProcessor processor;
    @Autowired com.fashion.commerce.pricing.persistence.PriceRowRepository prices;
    @Autowired com.fashion.commerce.inventory.persistence.StockLevelRepository stock;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, dc, kolkataShop, bhubaneswarShop, kurtaVariant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        categories.create("kurtas");
        jdbc.update("INSERT INTO category_translation (category_id, locale, name) "
                  + "SELECT id, 'en-IN', 'Kurtas' FROM category WHERE code = 'kurtas'");

        dc = warehouse("KOL-DC", "Kolkata DC", "DISTRIBUTION_CENTER", false, null, null,
            "Kolkata", "700016");
        // Two shops a shopper could walk into. Park Street is ~2 km from the
        // reference point below; Bhubaneswar is ~360 km, which is what makes the
        // distance ordering observable rather than incidental.
        kolkataShop = warehouse("KOL-PARK", "Park Street Store", "RETAIL_STORE", true,
            22.5535, 88.3520, "Kolkata", "700016");
        bhubaneswarShop = warehouse("BBS-SAHID", "Sahid Nagar Store", "RETAIL_STORE", true,
            20.2961, 85.8245, "Bhubaneswar", "751007");

        kurtaVariant = product("KURTA-1", "Chikankari cotton kurta", "1299");
        product("PALAZZO-1", "Solid crepe palazzo", "899");

        tx.executeWithoutResult(s ->
            references.link("KURTA-1", "PALAZZO-1", "COMPLETE_THE_LOOK", 0));

        for (UUID id : List.copyOf(processor.claimDue(200))) processor.processOne(id);
        tx.executeWithoutResult(s -> index.reindexAll());
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }
    }

    private UUID warehouse(String code, String name, String type, boolean pickup,
                           Double lat, Double lon, String city, String postcode) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, display_name, warehouse_type, pickup_enabled,
                                   latitude, longitude, line1, city, state, state_code,
                                   postal_code, country, phone, ships_orders,
                                   sourcing_enabled, active)
            VALUES (?, ?, ?, ?, ?, ?, ?, '1 Main Road', ?, 'West Bengal', '19', ?, 'IN',
                    '+913322001100', true, true, true)
            RETURNING id
            """, UUID.class, code, name, name, type, pickup, lat, lon, city, postcode);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, id, 100);
        return id;
    }

    private UUID product(String code, String displayName, String price) {
        UUID productId = fixtures.product(code);
        UUID variant = fixtures.variant(productId, code + "-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name, summary, description) "
                  + "VALUES (?, 'en-IN', ?, 'A summary', 'A longer description')",
            productId, displayName);
        tx.executeWithoutResult(s -> prices.save(
            com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                variant, "INR", new BigDecimal(price))));
        // Stocked in the DC and in Kolkata, not in Bhubaneswar — so "where can I
        // collect this" has a real answer that differs by location.
        tx.executeWithoutResult(s -> {
            stock.save(new com.fashion.commerce.inventory.domain.StockLevel(variant, dc, 40));
            stock.save(new com.fashion.commerce.inventory.domain.StockLevel(
                variant, kolkataShop, 3));
            stock.save(new com.fashion.commerce.inventory.domain.StockLevel(
                variant, bhubaneswarShop, 0));
        });
        categories.assignProduct(code, "kurtas");
        tx.executeWithoutResult(s -> publishing.publish(code, "IN-WEB"));
        return variant;
    }

    private String token() {
        String id = "occ-test-client";
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test", java.util.Set.of("client_credentials"),
            java.util.Set.of("basic"))));
        return tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
            .access_token();
    }

    private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token());
    }

    private String base(String suffix) { return "/occ/v2/IN-WEB/products" + suffix; }

    // ---------------------------------------------------------- 3.23.4 suggestions

    @Test
    @DisplayName("suggestions come back for a partial term")
    void suggestions() throws Exception {
        mvc.perform(authed(get(base("/suggestions")).param("term", "chik")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.suggestions").isArray())
            .andExpect(jsonPath("$.suggestions[*].value")
                .value(org.hamcrest.Matchers.hasItem(
                    org.hamcrest.Matchers.containsString("Chikankari"))));
    }

    @Test
    @DisplayName("a prefix match outranks a merely similar one")
    void suggestions_prefer_prefix() throws Exception {
        // Someone three letters into "kur" means "Kurtas", and ranking purely by
        // similarity buries the obvious answer under near-misses.
        String body = mvc.perform(authed(get(base("/suggestions")).param("term", "kur")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> values = com.jayway.jsonpath.JsonPath.read(body, "$.suggestions[*].value");
        assertThat(values.getFirst().toLowerCase()).startsWith("kur");
    }

    @Test
    @DisplayName("max limits the dropdown")
    void suggestions_respect_max() throws Exception {
        mvc.perform(authed(get(base("/suggestions")).param("term", "a").param("max", "2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.suggestions.length()")
                .value(org.hamcrest.Matchers.lessThanOrEqualTo(2)));
    }

    @Test
    @DisplayName("suggestions need a token like everything else")
    void suggestions_are_secured() throws Exception {
        mvc.perform(get(base("/suggestions")).param("term", "chik"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }

    // -------------------------------------------------------- 3.23.5 product detail

    @Test
    @DisplayName("product detail returns the OOTB product shape")
    void product_detail() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("KURTA-1"))
            .andExpect(jsonPath("$.name").value("Chikankari cotton kurta"))
            .andExpect(jsonPath("$.summary").value("A summary"))
            .andExpect(jsonPath("$.description").value("A longer description"))
            .andExpect(jsonPath("$.price.formattedValue").value("₹1,299"))
            .andExpect(jsonPath("$.purchasable").value(true))
            // An object with OOTB's own vocabulary, never a boolean.
            .andExpect(jsonPath("$.stock.stockLevelStatus").value("inStock"))
            .andExpect(jsonPath("$.stock.stockLevel").value(43));
    }

    @Test
    @DisplayName("fields=BASIC returns less")
    void product_detail_basic() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1")).param("fields", "BASIC")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("KURTA-1"))
            .andExpect(jsonPath("$.description").doesNotExist())
            .andExpect(jsonPath("$.stock").doesNotExist());
    }

    @Test
    @DisplayName("price-list parameters are accepted rather than rejected")
    void product_detail_tolerates_price_params() throws Exception {
        // OOTB uses these to select price lists. This platform resolves price
        // from store, segment and validity window and has no equivalent, so they
        // change nothing — but a 400 would break a client that sends them out of
        // habit.
        mvc.perform(authed(get(base("/KURTA-1"))
                .param("processType", "B2B").param("region", "EAST")
                .param("userId", "someone")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.price.formattedValue").value("₹1,299"));
    }

    @Test
    @DisplayName("an unpublished product is a 404 with no body")
    void product_detail_unknown() throws Exception {
        mvc.perform(authed(get(base("/NO-SUCH-PRODUCT"))))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    // ----------------------------------------------------------- 3.23.6 references

    @Test
    @DisplayName("references come back in OOTB's own type vocabulary")
    void product_references() throws Exception {
        // COMPLETE_THE_LOOK is this platform's word; OOTB has no equivalent, so
        // it maps onto OTHERS rather than being invented into the enum.
        mvc.perform(authed(get(base("/KURTA-1/references"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.references[0].referenceType").value("OTHERS"))
            .andExpect(jsonPath("$.references[0].target.code").value("PALAZZO-1"))
            .andExpect(jsonPath("$.references[0].target.price.formattedValue").value("₹899"));
    }

    @Test
    @DisplayName("referenceType filters, using OOTB names")
    void references_filter_by_type() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/references"))
                .param("referenceType", "OTHERS")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.references.length()").value(1));

        mvc.perform(authed(get(base("/KURTA-1/references"))
                .param("referenceType", "UPSELLING")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.references.length()").value(0));
    }

    @Test
    @DisplayName("pageSize caps the number of references")
    void references_respect_page_size() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/references")).param("pageSize", "0")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.references.length()").value(0));
    }

    // -------------------------------------------------------------- 3.23.7/8 reviews

    @Test
    @DisplayName("an anonymous review is accepted and enters moderation")
    void anonymous_review_is_created() throws Exception {
        // The one place the two surfaces genuinely disagree: the storefront
        // accepts a review only from a customer who took delivery, and this
        // endpoint is defined as anonymous. Reconciled through moderation rather
        // than by weakening either.
        mvc.perform(authed(post(base("/KURTA-1/reviews")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "rating", 4, "alias", "Meera",
                    "headline", "Lovely fabric", "comment", "Softer than expected."))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rating").value(4.0))
            .andExpect(jsonPath("$.alias").value("Meera"))
            .andExpect(jsonPath("$.headline").value("Lovely fabric"));

        // Accepted, but not on the site: it is PENDING and unverified.
        assertThat(jdbc.queryForList("""
            SELECT status, verified_purchase FROM product_review
            """)).singleElement().satisfies(row -> {
                assertThat(row).containsEntry("status", "PENDING");
                assertThat(row).containsEntry("verified_purchase", false);
            });
        assertThat(reviews.publishedFor("KURTA-1")).isEmpty();
    }

    @Test
    @DisplayName("a review with no alias is not attributed to nobody")
    void anonymous_review_without_alias() throws Exception {
        mvc.perform(authed(post(base("/KURTA-1/reviews")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("rating", 5, "comment", "Good"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.alias").value("Anonymous"));
    }

    @Test
    @DisplayName("a rating outside one to five is refused")
    void review_rating_is_bounded() throws Exception {
        mvc.perform(authed(post(base("/KURTA-1/reviews")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("rating", 9, "comment", "x"))))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("only approved reviews are returned")
    void reviews_are_moderated() throws Exception {
        mvc.perform(authed(post(base("/KURTA-1/reviews")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "rating", 5, "alias", "Meera", "comment", "Lovely"))))
            .andExpect(status().isCreated());

        mvc.perform(authed(get(base("/KURTA-1/reviews"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviews.length()").value(0));

        UUID id = jdbc.queryForObject("SELECT id FROM product_review", UUID.class);
        tx.executeWithoutResult(s -> reviews.approve(id, "mod@example.com"));

        mvc.perform(authed(get(base("/KURTA-1/reviews"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviews.length()").value(1))
            .andExpect(jsonPath("$.reviews[0].alias").value("Meera"))
            .andExpect(jsonPath("$.reviews[0].rating").value(5.0));
    }

    @Test
    @DisplayName("maxCount caps the review list")
    void reviews_respect_max_count() throws Exception {
        for (int i = 0; i < 3; i++) {
            ReviewView written = tx.execute(s -> reviews.writeAnonymous(
                new com.fashion.commerce.review.api.ReviewCommand("KURTA-1", null, 5,
                    "Good", "Very good", null), "Someone"));
            tx.executeWithoutResult(s -> reviews.approve(written.id(), "mod@example.com"));
        }

        mvc.perform(authed(get(base("/KURTA-1/reviews")).param("maxCount", "2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviews.length()").value(2));
    }

    // --------------------------------------------------------- 3.23.9/10/11 stock

    @Test
    @DisplayName("stock lists only places a shopper can walk into")
    void stock_excludes_distribution_centres() throws Exception {
        // The DC holds forty units and is not somewhere anyone can collect from.
        // Listing it would send a shopper to a loading bay.
        mvc.perform(authed(get(base("/KURTA-1/stock"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(2))
            .andExpect(jsonPath("$.stores[*].name")
                .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("KOL-DC"))));
    }

    @Test
    @DisplayName("a geographic search orders by distance and reports it")
    void stock_by_coordinates() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/stock"))
                .param("latitude", "22.5726").param("longitude", "88.3639")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stores[0].name").value("KOL-PARK"))
            .andExpect(jsonPath("$.stores[0].distanceKm")
                .value(org.hamcrest.Matchers.lessThan(10.0)))
            .andExpect(jsonPath("$.stores[0].formattedDistance").exists())
            .andExpect(jsonPath("$.stores[1].name").value("BBS-SAHID"))
            .andExpect(jsonPath("$.stores[1].distanceKm")
                .value(org.hamcrest.Matchers.greaterThan(300.0)));
    }

    @Test
    @DisplayName("stock status is per store, not per catalogue")
    void stock_status_per_store() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/stock"))
                .param("latitude", "22.5726").param("longitude", "88.3639")))
            .andExpect(status().isOk())
            // Three units in Kolkata is lowStock; Bhubaneswar has none.
            .andExpect(jsonPath("$.stores[0].stockInfo.stockLevelStatus").value("lowStock"))
            .andExpect(jsonPath("$.stores[0].stockInfo.stockLevel").value(3))
            .andExpect(jsonPath("$.stores[1].stockInfo.stockLevelStatus").value("outOfStock"));
    }

    @Test
    @DisplayName("a free-text location narrows to matching towns")
    void stock_by_location_text() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/stock")).param("location", "Bhubaneswar")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1))
            .andExpect(jsonPath("$.stores[0].name").value("BBS-SAHID"))
            .andExpect(jsonPath("$.locationText").value("Bhubaneswar"));
    }

    @Test
    @DisplayName("HEAD reports the count in a header and no body")
    void stock_head() throws Exception {
        mvc.perform(authed(head(base("/KURTA-1/stock"))))
            .andExpect(status().isOk())
            .andExpect(header().string("x-total-count", "2"))
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("HEAD is 204 when there is nowhere to collect")
    void stock_head_empty() throws Exception {
        // The client hides the "find in store" control rather than opening an
        // empty list.
        mvc.perform(authed(head(base("/KURTA-1/stock")).param("location", "Chennai")))
            .andExpect(status().isNoContent())
            .andExpect(header().string("x-total-count", "0"));
    }

    @Test
    @DisplayName("stock for one named store")
    void stock_at_one_store() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/stock/KOL-PARK"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stockLevelStatus").value("lowStock"))
            .andExpect(jsonPath("$.stockLevel").value(3));
    }

    @Test
    @DisplayName("asking a distribution centre for collection stock is a 404")
    void stock_at_a_non_collection_point() throws Exception {
        mvc.perform(authed(get(base("/KURTA-1/stock/KOL-DC"))))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }
}
