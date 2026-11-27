package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The HTTP surface, exercised through the real filter chain.
 *
 * <p>These are the tests the service-level suites cannot give: that the security
 * filter actually rejects an unauthenticated call, that a bearer token is really
 * decoded, that store scoping is enforced at the edge, and that failures come
 * back as RFC 9457 problem+json rather than a stack trace. Authorisation that is
 * implemented but not wired is worse than none, because it looks done.
 */
@AutoConfigureMockMvc
class StorefrontApiIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))));

        // A dispatching warehouse must carry a GST registration, or placement
        // refuses the order — so the fixture needs the full entity chain.
        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name, pan)"
            + " VALUES ('BRAND-A','Brand A Retail Pvt Ltd','AAACI1195H') RETURNING id", UUID.class);
        UUID registration = jdbc.queryForObject(
            "INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,"
            + " invoice_series_prefix) VALUES (?,'19','West Bengal','19AAACI1195H1ZS','WB')"
            + " RETURNING id", UUID.class, entity);

        UUID warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, warehouse);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)"
            + " VALUES (?,?,50)", variant, warehouse);

        UUID merchant = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', 'storefront-api', true) RETURNING id
            """, UUID.class, entity);
        jdbc.update("""
            INSERT INTO store_merchant_account(store_id, merchant_account_id, priority, active)
            VALUES (?, ?, 0, true)
            """, storeId, merchant);
    }

    /** Every storefront call carries the store; the filter refuses to guess. */
    private MockHttpServletRequestBuilder inStore(MockHttpServletRequestBuilder builder) {
        return builder.header("X-Store", "IN-WEB").contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(String content) throws Exception {
        return json.readTree(content);
    }

    private String otpFor(String phone, String purpose) {
        return jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested'
               AND payload ->> 'identifier' = ? AND payload ->> 'purpose' = ?
             ORDER BY created_at DESC LIMIT 1
            """, String.class, phone, purpose);
    }

    /** Registers over HTTP and returns the access token. */
    private String registerAndGetToken(String phone, String email) throws Exception {
        mvc.perform(inStore(post("/auth/register/otp"))
                .content("""
                    {"phone":"%s"}""".formatted(phone)))
            .andExpect(status().isAccepted());

        String response = mvc.perform(inStore(post("/auth/register"))
                .content("""
                    {"phone":"%s","otp":"%s","email":"%s","firstName":"Ananya","lastName":"Sen"}"""
                    .formatted(phone, otpFor(phone, "REGISTRATION"), email)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return body(response).get("accessToken").asText();
    }

    // ------------------------------------------------------------- security

    @Test
    void selected_sku_price_works_for_authenticated_customer_without_organization() throws Exception {
        jdbc.update("""
            INSERT INTO product_store(product_id, store_id, visible)
            SELECT product_id, ?, true FROM product_variant WHERE id = ?
            """, storeId, variant);
        String token = registerAndGetToken("9800000001", "retail-price@example.com");
        mvc.perform(inStore(get("/storefront/v1/product-details/KURTA-001"))
                .param("variantId", variant.toString())
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.selectedPrice.variantId").value(variant.toString()))
            .andExpect(jsonPath("$.selectedPrice.sellingPrice").value(1500))
            .andExpect(jsonPath("$.selectedPrice.currency").value("INR"));
    }


    /**
     * A second product that is genuinely sellable here: ACTIVE, published to
     * this store, and priced. `product.status` defaults to DRAFT, so a fixture
     * product is invisible to the listing query until it is activated.
     */
    private UUID sellableProduct(String code) {
        UUID product = fixtures.product(code);
        UUID sku = fixtures.variant(product, code + "-1");
        tx.executeWithoutResult(t ->
            prices.save(PriceRow.forVariant(sku, "INR", new BigDecimal("999"))));
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE id = ?", product);
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) VALUES (?,?,true)",
            product, storeId);
        return product;
    }

    private void reference(String from, String to, String type) {
        jdbc.update("""
            INSERT INTO product_reference (source_product_id, target_product_id, reference_type,
                                           position, active)
            SELECT s.id, t.id, ?, 0, true FROM product s, product t
             WHERE s.code = ? AND t.code = ?
            """, type, from, to);
    }

    @Test
    @DisplayName("curated cross-references come back as rails of real products")
    void curated_references_become_rails() throws Exception {
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE code = 'KURTA-001'");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) "
            + "SELECT id, ?, true FROM product WHERE code = 'KURTA-001'", storeId);
        sellableProduct("BAG-JUTE-004");
        reference("KURTA-001", "BAG-JUTE-004", "COMPLETE_THE_LOOK");

        mvc.perform(inStore(get("/storefront/v1/product-details/KURTA-001")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recommendations.length()").value(1))
            .andExpect(jsonPath("$.recommendations[0].type").value("COMPLETE_THE_LOOK"))
            // A picture and a price are what make it a recommendation rather
            // than a link; the PDP used to render these as bare names.
            .andExpect(jsonPath("$.recommendations[0].products[0].code").value("BAG-JUTE-004"))
            .andExpect(jsonPath("$.recommendations[0].products[0].priceFrom").value(999));
    }

    @Test
    @DisplayName("every reference type gets its own rail, not just complete-the-look")
    void each_type_is_its_own_rail() throws Exception {
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE code = 'KURTA-001'");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) "
            + "SELECT id, ?, true FROM product WHERE code = 'KURTA-001'", storeId);
        sellableProduct("SAREE-1");
        sellableProduct("BAG-1");
        reference("KURTA-001", "SAREE-1", "SIMILAR");
        reference("KURTA-001", "BAG-1", "ACCESSORY");

        // A curated SIMILAR link used to have no effect anywhere, because only
        // COMPLETE_THE_LOOK was ever asked for.
        mvc.perform(inStore(get("/storefront/v1/product-details/KURTA-001")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recommendations.length()").value(2))
            .andExpect(jsonPath("$.recommendations[0].type").value("SIMILAR"))
            .andExpect(jsonPath("$.recommendations[1].type").value("ACCESSORY"));
    }

    @Test
    @DisplayName("a reference to something this store does not sell is dropped, not shown dead")
    void references_respect_store_visibility() throws Exception {
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE code = 'KURTA-001'");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) "
            + "SELECT id, ?, true FROM product WHERE code = 'KURTA-001'", storeId);
        // Exists and is referenced, but never published here.
        fixtures.product("ELSEWHERE-1");
        reference("KURTA-001", "ELSEWHERE-1", "SIMILAR");

        // A curated link must not become a route to something unbuyable.
        mvc.perform(inStore(get("/storefront/v1/product-details/KURTA-001")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recommendations.length()").value(0));
    }

    @Test
    @DisplayName("the filter chain rejects an unauthenticated account request")
    void account_requires_authentication() throws Exception {
        // Asserting WWW-Authenticate distinguishes a rejection by the security
        // filter from one by the controller's own CurrentCustomer.require().
        // Both return 401, so without this the test would pass even with the
        // authorisation rule removed — which is exactly what it must not do.
        mvc.perform(inStore(get("/account/profile")))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"));
    }

    @Test
    @DisplayName("a garbage bearer token is rejected, not ignored")
    void invalid_token_is_rejected() throws Exception {
        mvc.perform(inStore(get("/account/profile"))
                .header("Authorization", "Bearer not-a-real-jwt"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a valid token reaches the account and returns that customer's profile")
    void valid_token_is_accepted() throws Exception {
        String token = registerAndGetToken("9800000001", "ananya@example.com");

        mvc.perform(inStore(get("/account/profile")).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.phone").value("9800000001"))
            .andExpect(jsonPath("$.email").value("ananya@example.com"))
            .andExpect(jsonPath("$.phoneVerified").value(true));
    }

    @Test
    @DisplayName("browsing and the guest cart stay open without a token")
    void storefront_is_public() throws Exception {
        mvc.perform(inStore(post("/storefront/v1/carts")))
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("one customer's token cannot read another's order")
    void orders_are_not_readable_across_customers() throws Exception {
        String ananya = registerAndGetToken("9800000001", "ananya@example.com");
        String rahul  = registerAndGetToken("9800000002", "rahul@example.com");

        String orderNumber = body(placeOrder(ananya)).get("orderNumber").asText();

        mvc.perform(inStore(get("/storefront/v1/orders/" + orderNumber))
                .header("Authorization", "Bearer " + ananya))
            .andExpect(status().isOk());

        // Order numbers are sequential, so this must not be a bare lookup by number.
        mvc.perform(inStore(get("/storefront/v1/orders/" + orderNumber))
                .header("Authorization", "Bearer " + rahul))
            .andExpect(status().isNotFound());
    }

    // ----------------------------------------------------------- error shape

    @Test
    @DisplayName("a validation failure is problem+json with per-field detail")
    void validation_errors_are_problem_json() throws Exception {
        String response = mvc.perform(inStore(post("/auth/otp/request"))
                .content("""
                    {"phone":"12345"}"""))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(header().string("Content-Type",
                org.hamcrest.Matchers.containsString("application/problem+json")))
            .andReturn().getResponse().getContentAsString();

        JsonNode problem = body(response);
        assertThat(problem.get("title").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(problem.get("errors").get(0).get("field").asText()).isEqualTo("phone");
    }

    @Test
    @DisplayName("a business rule failure carries its own code and status")
    void business_errors_carry_a_code() throws Exception {
        String cartId = body(mvc.perform(inStore(post("/storefront/v1/carts")))
            .andReturn().getResponse().getContentAsString()).get("id").asText();

        String response = mvc.perform(inStore(put("/storefront/v1/carts/" + cartId + "/delivery-mode"))
                .content("""
                    {"deliveryModeCode":"same-day"}"""))
            .andExpect(status().isUnprocessableEntity())
            .andReturn().getResponse().getContentAsString();

        assertThat(body(response).get("code").asText()).isEqualTo("cart.delivery_mode_unavailable");
    }

    @Test
    @DisplayName("a request without the store header is refused rather than guessed")
    void store_header_is_mandatory() throws Exception {
        // A missing required header is the caller's mistake: 400, not 500.
        mvc.perform(post("/storefront/v1/carts").contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("store.required"));

        // An unknown store behaves the same way rather than silently guessing.
        mvc.perform(post("/storefront/v1/carts").header("X-Store", "does-not-exist")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------- cart flow

    @Test
    @DisplayName("a guest can build a cart and the totals are server-computed")
    void guest_cart_flow() throws Exception {
        String cartId = body(mvc.perform(inStore(post("/storefront/v1/carts")))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString()).get("id").asText();

        mvc.perform(inStore(post("/storefront/v1/carts/" + cartId + "/entries"))
                .content("""
                    {"variantId":"%s","quantity":2}""".formatted(variant)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subtotal").value(3000.0000))
            .andExpect(jsonPath("$.grandTotal").value(3000.0000))
            .andExpect(jsonPath("$.calculated").value(true))
            .andExpect(jsonPath("$.lines[0].quantity").value(2));

        mvc.perform(inStore(put("/storefront/v1/carts/" + cartId + "/entries/" + variant))
                .content("""
                    {"quantity":0}"""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lines").isEmpty());
    }

    @Test
    @DisplayName("a guest receives a lookup token and can retrieve the order with it")
    void guest_order_lookup() throws Exception {
        String placed = placeOrder(null);
        JsonNode order = body(placed);

        String token = order.get("guestLookupToken").asText();
        assertThat(token).isNotBlank();

        mvc.perform(inStore(get("/storefront/v1/orders/" + order.get("orderNumber").asText()))
                .header("X-Guest-Token", token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.guestLookupToken").doesNotExist());

        mvc.perform(inStore(get("/storefront/v1/orders/" + order.get("orderNumber").asText()))
                .header("X-Guest-Token", "wrong-token"))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("payment cannot switch away from the method frozen on the order")
    void payment_method_is_frozen_at_order_placement() throws Exception {
        JsonNode order = body(placeOrder(null));

        mvc.perform(inStore(post("/storefront/v1/orders/" + order.get("orderNumber").asText()
                    + "/payment"))
                .header("X-Guest-Token", order.get("guestLookupToken").asText())
                .content("{\"methodType\":\"COD\"}"))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("payment.method_mismatch"));
    }

    /** Builds a cart and places it; {@code token} null means a guest checkout. */
    private String placeOrder(String token) throws Exception {
        var createCart = inStore(post("/storefront/v1/carts"));
        if (token != null) createCart.header("Authorization", "Bearer " + token);
        String cartId = body(mvc.perform(createCart).andReturn().getResponse().getContentAsString())
            .get("id").asText();

        var addEntry = inStore(post("/storefront/v1/carts/" + cartId + "/entries"))
            .content("""
                {"variantId":"%s","quantity":1}""".formatted(variant));
        if (token != null) addEntry.header("Authorization", "Bearer " + token);
        mvc.perform(addEntry).andExpect(status().isOk());

        var place = inStore(post("/storefront/v1/orders")).content("""
            {"cartId":"%s","recipientName":"Ananya Sen","phone":"9800000001",
             "line1":"12 Park Street","city":"Kolkata","shipStateCode":"19",
             "postalCode":"700016","guestEmail":"guest@example.com"}""".formatted(cartId));
        if (token != null) place.header("Authorization", "Bearer " + token);

        return mvc.perform(place).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("a customer's cart answers only to that customer")
    void a_customers_cart_is_hidden_from_everyone_else() throws Exception {
        String owner = registerAndGetToken("9876500001", "owner@example.com");
        String stranger = registerAndGetToken("9876500002", "stranger@example.com");
        String cartId = body(mvc.perform(inStore(post("/storefront/v1/carts")))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("id").asText();
        jdbc.update("UPDATE cart SET customer_id = (SELECT id FROM customer WHERE email = ?) WHERE id = ?",
            "owner@example.com", UUID.fromString(cartId));

        // A 404, not a 403: a stranger learns nothing about whether the id exists.
        mvc.perform(inStore(get("/storefront/v1/carts/" + cartId)))
            .andExpect(status().isNotFound());
        mvc.perform(inStore(get("/storefront/v1/carts/" + cartId))
                .header("Authorization", "Bearer " + stranger))
            .andExpect(status().isNotFound());
        mvc.perform(inStore(post("/storefront/v1/carts/" + cartId + "/entries"))
                .header("Authorization", "Bearer " + stranger)
                .content("""
                    {"variantId":"%s","quantity":1}""".formatted(variant)))
            .andExpect(status().isNotFound());
        mvc.perform(inStore(get("/storefront/v1/carts/" + cartId))
                .header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a cart is usable only in the store it was created in")
    void a_cart_is_not_usable_from_another_store() throws Exception {
        fixtures.store("IN-ELEC");
        String cartId = body(mvc.perform(inStore(post("/storefront/v1/carts")))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("id").asText();

        mvc.perform(get("/storefront/v1/carts/" + cartId).header("X-Store", "IN-ELEC"))
            .andExpect(status().isNotFound());
        mvc.perform(inStore(get("/storefront/v1/carts/" + cartId)))
            .andExpect(status().isOk());
    }
}
