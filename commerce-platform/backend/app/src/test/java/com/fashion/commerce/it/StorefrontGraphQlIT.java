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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The storefront GraphQL API through the real filter chain: store context from
 * the headers, the shopper's token when sent, and the same cart rules as REST.
 */
@AutoConfigureMockMvc
class StorefrontGraphQlIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.catalog.api.CategoryService categories;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))));
        jdbc.update("UPDATE product SET status = 'ACTIVE' WHERE code = 'KURTA-001'");
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) VALUES (?, ?, true)",
            product, storeId);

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
    }

    /** Posts a GraphQL document in the IN-WEB store and returns the response body. */
    private JsonNode graphql(String query, Map<String, Object> variables, String token) throws Exception {
        var request = post("/graphql").header("X-Store", "IN-WEB")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("query", query, "variables", variables)));
        if (token != null) request.header("Authorization", "Bearer " + token);
        MvcResult started = mvc.perform(request).andReturn();
        MvcResult done = started.getRequest().isAsyncStarted()
            ? mvc.perform(asyncDispatch(started)).andReturn() : started;
        assertThat(done.getResponse().getStatus()).isEqualTo(200);
        return json.readTree(done.getResponse().getContentAsString());
    }

    private JsonNode graphql(String query, Map<String, Object> variables) throws Exception {
        return graphql(query, variables, null);
    }

    @Test
    @DisplayName("a product comes back with its price, SKUs and stock in one query")
    void product_query() throws Exception {
        JsonNode body = graphql("""
            query($code: String!) {
              product(code: $code) {
                product { code name }
                price { from currency }
                variants { id sku available inStock options { name value } }
                rating { reviewCount distribution { stars count } }
                gallery { url fallback variantUrls { size url } }
                attributes { code dataType facetable values }
              }
            }""", Map.of("code", "KURTA-001"));

        assertThat(body.has("errors")).as(body.toString()).isFalse();
        JsonNode product = body.at("/data/product");
        assertThat(product.at("/product/code").asText()).isEqualTo("KURTA-001");
        assertThat(product.at("/price/from").decimalValue()).isEqualByComparingTo("1500");
        assertThat(product.at("/price/currency").asText()).isEqualTo("INR");
        assertThat(product.at("/variants/0/sku").asText()).isEqualTo("KURTA-001-NAVY-M");
        assertThat(product.at("/variants/0/available").asInt()).isEqualTo(50);
    }

    @Test
    @DisplayName("an unknown product is a NOT_FOUND error, not an empty success")
    void unknown_product() throws Exception {
        JsonNode body = graphql("{ product(code: \"NOPE\") { product { code } } }", Map.of());

        assertThat(body.at("/errors/0/extensions/classification").asText()).isEqualTo("NOT_FOUND");
        assertThat(body.at("/data/product").isNull()).isTrue();
    }

    @Test
    @DisplayName("an agent can create a cart and fill it, with totals worked out by the server")
    void cart_flow() throws Exception {
        String cartId = graphql("mutation { createCart { id currency } }", Map.of())
            .at("/data/createCart/id").asText();

        JsonNode added = graphql("""
            mutation($cart: ID!, $sku: ID!) {
              addToCart(cartId: $cart, variantId: $sku, quantity: 2) {
                lines { entryId sku quantity unitPrice } subtotal grandTotal calculated
              }
            }""", Map.of("cart", cartId, "sku", variant.toString()));

        assertThat(added.has("errors")).as(added.toString()).isFalse();
        assertThat(added.at("/data/addToCart/lines/0/sku").asText()).isEqualTo("KURTA-001-NAVY-M");
        assertThat(added.at("/data/addToCart/lines/0/quantity").asInt()).isEqualTo(2);
        assertThat(added.at("/data/addToCart/subtotal").decimalValue()).isEqualByComparingTo("3000");

        JsonNode read = graphql("query($id: ID!) { cart(id: $id) { lines { quantity } } }",
            Map.of("id", cartId));
        assertThat(read.at("/data/cart/lines/0/quantity").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("a customer's cart is as hidden over GraphQL as it is over REST")
    void customer_cart_is_hidden_from_strangers() throws Exception {
        String cartId = graphql("mutation { createCart { id } }", Map.of())
            .at("/data/createCart/id").asText();
        UUID customer = jdbc.queryForObject("""
            INSERT INTO customer (email, customer_type, status, first_name, last_name, registered_store_id)
            VALUES ('owner@example.com', 'REGISTERED', 'ACTIVE', 'Ira', 'Sen', ?) RETURNING id
            """, UUID.class, storeId);
        jdbc.update("UPDATE cart SET customer_id = ? WHERE id = ?", customer, UUID.fromString(cartId));

        JsonNode read = graphql("query($id: ID!) { cart(id: $id) { id } }", Map.of("id", cartId));
        assertThat(read.at("/errors/0/extensions/classification").asText()).isEqualTo("NOT_FOUND");

        JsonNode write = graphql("""
            mutation($cart: ID!, $sku: ID!) { addToCart(cartId: $cart, variantId: $sku) { id } }""",
            Map.of("cart", cartId, "sku", variant.toString()));
        assertThat(write.at("/errors/0/extensions/classification").asText()).isEqualTo("NOT_FOUND");
    }

    @Test
    @DisplayName("agents can read the schema, and it offers no way to place or pay for an order")
    void schema_is_introspectable_and_has_no_checkout() throws Exception {
        JsonNode body = graphql("{ __schema { mutationType { fields { name } } } }", Map.of());

        assertThat(body.at("/data/__schema/mutationType/fields").findValuesAsText("name"))
            .containsExactlyInAnyOrder("createCart", "addToCart", "updateCartQuantity", "removeFromCart");
    }

    @Test
    @DisplayName("a category listing accepts the storefront's facet filters")
    void category_listing_with_filters() throws Exception {
        categories.create("kurtas");
        categories.assignProduct("KURTA-001", "kurtas");

        JsonNode body = graphql("""
            query($filters: [AttributeFilter!]) {
              categoryProducts(category: "kurtas", priceMin: 100, priceMax: 5000, filters: $filters) {
                items { code } facets { code values { code count } } totalItems
              }
            }""", Map.of("filters", java.util.List.of(
                Map.of("code", "colors", "values", java.util.List.of("navy-blue")))));

        assertThat(body.has("errors")).as(body.toString()).isFalse();
        assertThat(body.at("/data/categoryProducts/totalItems").isNumber()).isTrue();

        // An attribute value nothing carries narrows the listing to nothing.
        JsonNode none = graphql("""
            query($filters: [AttributeFilter!]) {
              categoryProducts(category: "kurtas", filters: $filters) { totalItems }
            }""", Map.of("filters", java.util.List.of(
                Map.of("code", "colors", "values", java.util.List.of("no-such-colour")))));
        assertThat(none.at("/data/categoryProducts/totalItems").asInt()).isZero();
    }
}
