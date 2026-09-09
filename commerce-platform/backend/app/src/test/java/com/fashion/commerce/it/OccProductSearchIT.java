package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The OCC compatibility surface.
 *
 * <p>Exercised through the real filter chain and asserted on the exact JSON
 * paths an OCC client reads. The nesting is peculiar — {@code
 * facets[].values[].query.query.value} — and reproducing it is the entire point:
 * a storefront that expects it will not find a tidier field, and the failure is
 * silent rather than loud.
 */
@AutoConfigureMockMvc
class OccProductSearchIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired CategoryService categories;
    @Autowired AttributeService attributes;
    @Autowired ProductPublishingService publishing;
    @Autowired SearchIndexService index;
    @Autowired OutboxEventProcessor processor;
    @Autowired com.fashion.commerce.pricing.persistence.PriceRowRepository prices;
    @Autowired com.fashion.commerce.inventory.persistence.StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;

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

        categories.create("kurtas");
        jdbc.update("INSERT INTO category_translation (category_id, locale, name) "
                  + "SELECT id, 'en-IN', 'Kurtas' FROM category WHERE code = 'kurtas'");
        fixtures.attribute("fabric", "ENUM", false, "cotton", "silk");
        jdbc.update("UPDATE attribute_definition SET facetable = true WHERE code = 'fabric'");
        jdbc.update("INSERT INTO attribute_definition_translation (attribute_id, locale, name) "
                  + "SELECT id, 'en-IN', 'Fabric' FROM attribute_definition WHERE code = 'fabric'");
        jdbc.update("""
            INSERT INTO attribute_option_translation (option_id, locale, label)
            SELECT id, 'en-IN', initcap(code) FROM attribute_option
            """);

        product("KURTA-COTTON", "Chikankari cotton kurta", "1299", "cotton");
        product("KURTA-SILK", "Anarkali silk kurta", "2499", "silk");

        for (UUID id : List.copyOf(processor.claimDue(200))) processor.processOne(id);
        tx.executeWithoutResult(s -> index.reindexAll());
        while (tx.execute(s -> index.drainQueue(100)) > 0) { /* until empty */ }
    }

    private void product(String code, String displayName, String price, String fabric) {
        UUID productId = fixtures.product(code);
        // A brand, because OOTB maps it to `manufacturer` and a nameless product
        // would leave that field untested.
        jdbc.update("INSERT INTO brand (code, name) VALUES ('ARANYA','Aranya') "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("UPDATE product SET brand_id = (SELECT id FROM brand WHERE code='ARANYA') "
                  + "WHERE id = ?", productId);
        UUID variant = fixtures.variant(productId, code + "-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) "
                  + "VALUES (?, 'en-IN', ?)", productId, displayName);
        tx.executeWithoutResult(s -> prices.save(
            com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                variant, "INR", new BigDecimal(price))));
        tx.executeWithoutResult(s -> stock.save(
            new com.fashion.commerce.inventory.domain.StockLevel(variant, warehouse, 10)));
        // A primary image, because OOTB clients render `images[0]` on every tile
        // and an empty list would leave that mapping unexercised.
        UUID media = jdbc.queryForObject(
            "INSERT INTO media_asset (storage_key, mime_type, width, height, media_type, status, storage_provider) "
          + "VALUES (?, 'image/svg+xml', 600, 800, 'PRODUCT_IMAGE', 'READY', 'local') RETURNING id", UUID.class,
            "catalog/" + code.toLowerCase() + ".svg");
        jdbc.update("INSERT INTO media_assignment (target_type, target_id, variant_id, media_id, usage, position) "
                  + "VALUES ('PRODUCT', ?, NULL, ?, 'GALLERY', 0)", productId, media);

        categories.assignProduct(code, "kurtas");
        tx.executeWithoutResult(s ->
            attributes.setValue(code, "fabric", AttributeValue.option(fabric)));
        tx.executeWithoutResult(s -> publishing.publish(code, "IN-WEB"));
    }

    private String url(String query) {
        return "/occ/v2/IN-WEB/products/search" + (query == null ? "" : "?query=" + query);
    }

    /** A client-credentials token, the way an OCC storefront browses anonymously. */
    private String clientToken() {
        return clientToken("basic");
    }

    private String clientToken(String scopes) {
        String id = "client-" + scopes.replace(' ', '-');
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test client",
            java.util.Set.of("client_credentials", "password"),
            java.util.Set.of(scopes.split(" ")))));
        return tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
            .access_token();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
            authed(String path) {
        return get(path).header("Authorization", "Bearer " + clientToken());
    }

    // ------------------------------------------------------------------ shape

    @Test
    @DisplayName("an empty search returns the OCC page shape")
    void page_shape() throws Exception {
        mvc.perform(authed(url(null)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.products").isArray())
            .andExpect(jsonPath("$.facets").isArray())
            .andExpect(jsonPath("$.sorts").isArray())
            .andExpect(jsonPath("$.pagination.totalResults").value(2))
            .andExpect(jsonPath("$.pagination.currentPage").value(0))
            .andExpect(jsonPath("$.pagination.pageSize").value(20))
            .andExpect(jsonPath("$.currentQuery.query.value").exists());
    }

    @Test
    @DisplayName("a free-text search narrows the results")
    void free_text() throws Exception {
        mvc.perform(authed(url("chikankari")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1))
            .andExpect(jsonPath("$.products[0].code").value("KURTA-COTTON"))
            .andExpect(jsonPath("$.freeTextSearch").value("chikankari"));
    }

    @Test
    @DisplayName("each facet value carries the query that applies it")
    void facet_values_carry_queries() throws Exception {
        // The client never composes a query itself; it follows this string.
        // Getting it wrong does not throw — the links render and stop working.
        mvc.perform(authed(url(":")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.facets[0].name").value("fabric"))
            .andExpect(jsonPath("$.facets[0].multiSelect").value(true))
            .andExpect(jsonPath("$.facets[0].visible").value(true))
            .andExpect(jsonPath("$.facets[0].topValues").isArray())
            .andExpect(jsonPath("$.facets[0].values[0].query.query.value")
                .value(org.hamcrest.Matchers.containsString("fabric")));
    }

    @Test
    @DisplayName("following a facet query actually filters")
    void facet_query_round_trips() throws Exception {
        mvc.perform(authed(url("::fabric:cotton")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1))
            .andExpect(jsonPath("$.products[0].code").value("KURTA-COTTON"));
    }

    @Test
    @DisplayName("a selected facet value is marked selected and offers removal")
    void selected_facet_toggles_off() throws Exception {
        mvc.perform(authed(url("::fabric:cotton")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.facets[0].values[?(@.name=='Cotton')].selected")
                .value(org.hamcrest.Matchers.hasItem(true)))
            // The same link that applied it now clears it.
            .andExpect(jsonPath("$.facets[0].values[?(@.name=='Cotton')].query.query.value")
                .value(org.hamcrest.Matchers.hasItem(":")));
    }

    @Test
    @DisplayName("an applied filter appears as a removable breadcrumb")
    void breadcrumbs() throws Exception {
        mvc.perform(authed(url("::fabric:cotton")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.breadcrumbs[0].facetCode").value("fabric"))
            .andExpect(jsonPath("$.breadcrumbs[0].facetName").value("Fabric"))
            .andExpect(jsonPath("$.breadcrumbs[0].facetValueCode").value("cotton"))
            .andExpect(jsonPath("$.breadcrumbs[0].facetValueName").value("Cotton"))
            .andExpect(jsonPath("$.breadcrumbs[0].removeQuery.query.value").value(":"))
            .andExpect(jsonPath("$.breadcrumbs[0].truncateQuery.query.value").value(":"));
    }

    // ----------------------------------------------------------------- params

    @Test
    @DisplayName("the sort parameter overrides the one inside the query")
    void explicit_sort_wins() throws Exception {
        // It is the one the customer just clicked.
        mvc.perform(authed(url("::") + "&sort=price-desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.products[0].code").value("KURTA-SILK"))
            .andExpect(jsonPath("$.pagination.sort").value("price-desc"))
            .andExpect(jsonPath("$.sorts[?(@.code=='price-desc')].selected")
                .value(org.hamcrest.Matchers.hasItem(true)));
    }

    @Test
    @DisplayName("paging is honoured")
    void paging() throws Exception {
        mvc.perform(authed(url(":price-asc") + "&pageSize=1&currentPage=1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.currentPage").value(1))
            .andExpect(jsonPath("$.pagination.totalPages").value(2))
            .andExpect(jsonPath("$.products[0].code").value("KURTA-SILK"));
    }

    @Test
    @DisplayName("fields=BASIC returns a smaller product")
    void fields_basic() throws Exception {
        // A client asking for BASIC over a slow connection is asking for less
        // payload; sending everything anyway defeats the parameter's purpose.
        mvc.perform(authed(url("chikankari") + "&fields=BASIC"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.products[0].code").value("KURTA-COTTON"))
            .andExpect(jsonPath("$.products[0].images").isEmpty())
            .andExpect(jsonPath("$.products[0].stock").doesNotExist())
            .andExpect(jsonPath("$.products[0].numberOfReviews").doesNotExist());

        mvc.perform(authed(url("chikankari")))
            .andExpect(jsonPath("$.products[0].numberOfReviews").exists())
            .andExpect(jsonPath("$.products[0].stock.stockLevelStatus").value("inStock"));
    }

    @Test
    @DisplayName("a search with no results offers a spelling suggestion")
    void spelling_suggestion() throws Exception {
        mvc.perform(authed(url("chikankaari%20palazzo%20trousers")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(0))
            .andExpect(jsonPath("$.spellingSuggestion.suggestion").exists())
            .andExpect(jsonPath("$.spellingSuggestion.query").exists());
    }

    // --------------------------------------------------- the security contract

    @Test
    @DisplayName("no token is 401 with no body")
    void anonymous_is_unauthorized() throws Exception {
        // The contract secures this with oauth2_password and
        // oauth2_client_credentials. Serving it openly would be convenient and
        // would not be the contract.
        mvc.perform(get(url(null)))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"))
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("a malformed token is 401 with no body")
    void bad_token_is_unauthorized() throws Exception {
        mvc.perform(get(url(null)).header("Authorization", "Bearer not-a-token"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("a valid token without the catalogue scope is 403, not 401")
    void wrong_scope_is_forbidden() throws Exception {
        // The distinction the contract draws: 401 means "who are you", 403 means
        // "I know who you are and you may not". A client branches on it.
        mvc.perform(get(url(null))
                .header("Authorization", "Bearer " + clientToken("reports")))
            .andExpect(status().isForbidden())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("an unknown base site is a 404 with no body")
    void unknown_base_site() throws Exception {
        // A client pointed at the wrong site should hear about it rather than
        // conclude the catalogue is empty — and the contract says the body is
        // empty, not an RFC 9457 problem document.
        mvc.perform(authed("/occ/v2/NOT-A-SITE/products/search"))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    // ------------------------------------------------------- the token endpoint

    @Test
    @DisplayName("client credentials yield a bearer token")
    void client_credentials_grant() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        mvc.perform(post("/authorizationserver/oauth/token")
                .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "client_credentials")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andExpect(status().isOk())
            // RFC 6749 field names, because that is what an OCC client reads.
            .andExpect(jsonPath("$.access_token").exists())
            .andExpect(jsonPath("$.token_type").value("bearer"))
            .andExpect(jsonPath("$.expires_in").isNumber())
            .andExpect(jsonPath("$.scope").value("basic"))
            // No refresh token for a machine grant: the client holds a secret and
            // can ask again, so a second long-lived credential buys nothing.
            .andExpect(jsonPath("$.refresh_token").doesNotExist());
    }

    @Test
    @DisplayName("credentials in the query string work, as SAP's own endpoint accepts")
    void query_string_credentials() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        // RFC 6749 specifies a form body, but SAP's endpoint accepts the query
        // string and every integration written against it does the same.
        // Insisting on the stricter reading rejects the call an existing client
        // already makes.
        mvc.perform(post("/authorizationserver/oauth/token")
                .param("grant_type", "client_credentials")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.access_token").exists());
    }

    @Test
    @DisplayName("the token response is never cacheable")
    void token_response_is_not_cacheable() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        // RFC 6749 §5.1, and not a formality: a bearer token served from a
        // shared cache to the next caller is a full account compromise — which
        // is far likelier once the credentials are in the URL.
        mvc.perform(post("/authorizationserver/oauth/token")
                .param("grant_type", "client_credentials")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control",
                org.hamcrest.Matchers.containsString("no-store")))
            .andExpect(header().string("Pragma", "no-cache"));
    }

    @Test
    @DisplayName("GET is refused, so a token never lands in a proxy cache")
    void get_is_refused() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        mvc.perform(get("/authorizationserver/oauth/token")
                .param("grant_type", "client_credentials")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("the password grant signs a real shopper in")
    void password_grant() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials", "password");

        UUID customerId = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified, email_verified)
            VALUES ('shopper@example.com', '9800000077', 'Ananya', 'ACTIVE', true, true)
            RETURNING id
            """, UUID.class);
        jdbc.update("UPDATE customer SET password_hash = ? WHERE id = ?",
            passwords.encode("a-real-password"), customerId);

        mvc.perform(post("/authorizationserver/oauth/token")
                .param("grant_type", "password")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value")
                .param("username", "shopper@example.com")
                .param("password", "a-real-password"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.access_token").exists())
            // Unlike a machine grant, a user session gets a refresh token —
            // the shopper has no secret to re-present.
            .andExpect(jsonPath("$.refresh_token").exists())
            .andExpect(jsonPath("$.scope").value("basic"));
    }

    @Test
    @DisplayName("a wrong password fails the same way an unknown user does")
    void password_grant_does_not_enumerate() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials", "password");
        UUID customerId = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES ('shopper2@example.com', '9800000078', 'Ananya', 'ACTIVE', true)
            RETURNING id
            """, UUID.class);
        jdbc.update("UPDATE customer SET password_hash = ? WHERE id = ?",
            passwords.encode("a-real-password"), customerId);

        for (String[] attempt : new String[][]{
                {"shopper2@example.com", "wrong"}, {"nobody@example.com", "a-real-password"}}) {
            mvc.perform(post("/authorizationserver/oauth/token")
                    .param("grant_type", "password")
                    .param("client_id", "storefront")
                    .param("client_secret", "s3cret-value")
                    .param("username", attempt[0])
                    .param("password", attempt[1]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
        }
    }

    @Test
    @DisplayName("a password-grant token opens the OCC surface")
    void password_token_works_end_to_end() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials", "password");
        UUID customerId = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES ('shopper3@example.com', '9800000079', 'Ananya', 'ACTIVE', true)
            RETURNING id
            """, UUID.class);
        jdbc.update("UPDATE customer SET password_hash = ? WHERE id = ?",
            passwords.encode("a-real-password"), customerId);

        String body = mvc.perform(post("/authorizationserver/oauth/token")
                .param("grant_type", "password")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value")
                .param("username", "shopper3@example.com")
                .param("password", "a-real-password"))
            .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(body, "$.access_token");

        mvc.perform(get(url("chikankari")).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1));
    }

    @Test
    @DisplayName("a wrong secret and an unknown client fail identically")
    void client_failures_do_not_enumerate() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        for (String[] attempt : new String[][]{
                {"storefront", "wrong"}, {"nobody", "s3cret-value"}}) {
            mvc.perform(post("/authorizationserver/oauth/token")
                    .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                    .param("grant_type", "client_credentials")
                    .param("client_id", attempt[0])
                    .param("client_secret", attempt[1]))
                .andExpect(status().isUnauthorized())
                // RFC 6749 requires a body here naming the error, unlike the
                // resource endpoints — a client tells a bad secret from a bad
                // password by reading it.
                .andExpect(jsonPath("$.error").value("invalid_client"));
        }
    }

    @Test
    @DisplayName("a grant the server does not implement is refused before the client is checked")
    void unsupported_grant_precedes_client_check() throws Exception {
        // No credentials at all, and still the right answer: the grant does not
        // exist, so whose it would have been is beside the point.
        mvc.perform(post("/authorizationserver/oauth/token")
                .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "implicit"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("unsupported_grant_type"));
    }

    @Test
    @DisplayName("a client may not use a grant it was not registered for")
    void grant_is_per_client() throws Exception {
        registerClient("browse-only", "s3cret-value", "client_credentials");

        // A storefront that only browses must not be able to sign users in with
        // a stolen secret.
        mvc.perform(post("/authorizationserver/oauth/token")
                .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "password")
                .param("client_id", "browse-only")
                .param("client_secret", "s3cret-value")
                .param("username", "someone@example.com")
                .param("password", "whatever"))
            // 400, not 401: the client authenticated perfectly well. Telling it
            // to check its secret would send an integrator down the wrong path.
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("unauthorized_client"));
    }

    @Test
    @DisplayName("an unsupported grant is refused by name")
    void unsupported_grant() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        mvc.perform(post("/authorizationserver/oauth/token")
                .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "implicit")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("unsupported_grant_type"));
    }

    @Test
    @DisplayName("a token from the endpoint actually opens the search")
    void issued_token_works_end_to_end() throws Exception {
        registerClient("storefront", "s3cret-value", "client_credentials");

        String body = mvc.perform(post("/authorizationserver/oauth/token")
                .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "client_credentials")
                .param("client_id", "storefront")
                .param("client_secret", "s3cret-value"))
            .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(body, "$.access_token");

        mvc.perform(get(url("chikankari")).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1));
    }

    private void registerClient(String id, String secret, String... grants) {
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode(secret), "Test", java.util.Set.of(grants),
            java.util.Set.of("basic"))));
    }

    // -------------------------------------------------- out-of-the-box fidelity

    @Test
    @DisplayName("the product carries the OOTB field shape, not a convenient one")
    void product_matches_ootb() throws Exception {
        mvc.perform(authed(url("chikankari")))
            .andExpect(status().isOk())
            // stock is an object with OOTB's own vocabulary, never a boolean —
            // clients branch on the status string directly.
            .andExpect(jsonPath("$.products[0].stock.stockLevelStatus").value("inStock"))
            .andExpect(jsonPath("$.products[0].price.currencyIso").value("INR"))
            .andExpect(jsonPath("$.products[0].price.priceType").value("BUY"))
            .andExpect(jsonPath("$.products[0].price.formattedValue").value("₹1,299"))
            .andExpect(jsonPath("$.products[0].url").value("/p/KURTA-COTTON"))
            .andExpect(jsonPath("$.products[0].manufacturer").value("Aranya"))
            .andExpect(jsonPath("$.products[0].purchasable").value(true))
            .andExpect(jsonPath("$.products[0].images[0].imageType").value("PRIMARY"))
            .andExpect(jsonPath("$.products[0].images[0].galleryIndex").value(0));
    }

    @Test
    @DisplayName("the page carries every OOTB top-level field")
    void page_matches_ootb() throws Exception {
        mvc.perform(authed(url(":")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.freeTextSearch").exists())
            .andExpect(jsonPath("$.categoryCode").doesNotExist())   // null unless scoped
            .andExpect(jsonPath("$.products").isArray())
            .andExpect(jsonPath("$.sorts[0].code").exists())
            .andExpect(jsonPath("$.sorts[0].name").exists())
            .andExpect(jsonPath("$.sorts[0].selected").exists())
            .andExpect(jsonPath("$.pagination.totalResults").exists())
            .andExpect(jsonPath("$.currentQuery.query.value").exists())
            .andExpect(jsonPath("$.currentQuery.url").exists())
            .andExpect(jsonPath("$.breadcrumbs").isArray())
            .andExpect(jsonPath("$.facets").isArray());
    }

    @Test
    @DisplayName("searchQueryContext is accepted rather than rejected")
    void search_query_context_is_tolerated() throws Exception {
        // OOTB clients send it routinely to pick between Solr configurations.
        // This platform has one index, so it changes nothing — but a 400 would
        // be a worse answer than an identical result.
        mvc.perform(authed(url("chikankari") + "&searchQueryContext=DEFAULT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagination.totalResults").value(1));
    }

    @Test
    @DisplayName("a style priced across its SKUs reports a range")
    void price_range_when_skus_differ() throws Exception {
        UUID productId = jdbc.queryForObject(
            "SELECT id FROM product WHERE code = 'KURTA-COTTON'", UUID.class);
        UUID second = fixtures.variant(productId, "KURTA-COTTON-XXL");
        tx.executeWithoutResult(s -> prices.save(
            com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                second, "INR", new BigDecimal("1599"))));
        tx.executeWithoutResult(s -> index.reindex(productId));

        mvc.perform(authed(url("chikankari")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.products[0].price.priceType").value("FROM"))
            .andExpect(jsonPath("$.products[0].priceRange.minPrice.value").value(1299))
            .andExpect(jsonPath("$.products[0].priceRange.maxPrice.value").value(1599));
    }

    @Test
    @DisplayName("a single-priced style has no range, so no tile says 'from'")
    void no_range_when_uniform() throws Exception {
        mvc.perform(authed(url("anarkali")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.products[0].price.priceType").value("BUY"))
            .andExpect(jsonPath("$.products[0].priceRange").doesNotExist());
    }
}
