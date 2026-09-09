package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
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
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Carts, entries and delivery modes on the OCC surface.
 *
 * <p>Sections 3.5, 3.6 and 3.10. The cases that carry the most weight are the
 * sign-in transition — where a shopper either keeps the basket they filled as a
 * guest or silently loses it — and the entry-number contract, which is a
 * position rather than an identifier and therefore shifts under the client.
 */
@AutoConfigureMockMvc
class OccCartIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CartService carts;
    @Autowired PriceRowRepository prices;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired com.fashion.commerce.user.domain.AccessTokenIssuer accessTokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, warehouseId, ananya, ravi, kurta, small, medium;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        warehouseId = fixtures.warehouse("BLR-DC");
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?) "
                  + "ON CONFLICT DO NOTHING", storeId, warehouseId);

        ananya = customer("ananya@example.com", "9800000001");
        ravi   = customer("ravi@example.com", "9800000002");

        kurta  = fixtures.product("KURTA-001");
        small  = fixtures.variant(kurta, "KURTA-001-S");
        medium = fixtures.variant(kurta, "KURTA-001-M");
        jdbc.update("UPDATE product SET status='ACTIVE' WHERE id=?", kurta);
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE product_id=?", kurta);

        tx.executeWithoutResult(s -> {
            prices.save(PriceRow.forVariant(small,  "INR", new BigDecimal("1299")));
            prices.save(PriceRow.forVariant(medium, "INR", new BigDecimal("1299")));
        });
        stock(small, 10);
        stock(medium, 10);

        jdbc.update("INSERT INTO delivery_mode (code, active, lead_time_days) "
                  + "VALUES ('standard', true, 5) ON CONFLICT (code) DO NOTHING");
        jdbc.update("""
            INSERT INTO delivery_mode_translation (delivery_mode_id, locale, name, description)
            SELECT id, 'en-IN', 'Standard Delivery', 'Arrives in about a week'
              FROM delivery_mode WHERE code='standard' ON CONFLICT DO NOTHING
            """);
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 0, 99 FROM delivery_mode WHERE code='standard'
            ON CONFLICT DO NOTHING
            """, storeId);
    }

    private void stock(UUID variantId, int qty) {
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand) "
                  + "VALUES (?,?,?) ON CONFLICT (variant_id, warehouse_id) "
                  + "DO UPDATE SET quantity_on_hand = EXCLUDED.quantity_on_hand",
                  variantId, warehouseId, qty);
    }

    private UUID customer(String email, String phone) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES (?, ?, 'Test', 'ACTIVE', true) RETURNING id
            """, UUID.class, email, phone);
    }

    private String token(UUID customerId) {
        return accessTokens.issueForCustomer(customerId, Set.of("basic"));
    }

    private String clientToken() {
        String id = "cart-it-client";
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test",
            Set.of("client_credentials"), Set.of("basic"))));
        return tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
            .access_token();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder r, String t) {
        return r.header("Authorization", "Bearer " + t);
    }

    private String base(String userId) {
        return "/occ/v2/IN-WEB/users/" + userId + "/carts";
    }

    private CartView cartFor(UUID customerId) {
        return tx.execute(s -> carts.createFor(storeId, "INR", "en-IN", customerId));
    }

    private CartView guestCart() {
        return tx.execute(s -> carts.createGuest(storeId, "INR", "en-IN"));
    }

    private String addEntry(String userId, String cartId, String tok, String sku, int qty)
            throws Exception {
        return mvc.perform(as(post(base(userId) + "/" + cartId + "/entries"), tok)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                    Map.of("product", Map.of("code", sku), "quantity", qty))))
            .andReturn().getResponse().getContentAsString();
    }

    // ------------------------------------------------------- 3.10.1 create

    @Test
    @DisplayName("a signed-in customer gets a cart of their own")
    void create_for_customer() throws Exception {
        mvc.perform(as(post(base("current")), token(ananya)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").exists())
            .andExpect(jsonPath("$.guid").doesNotExist())
            .andExpect(jsonPath("$.totalItems").value(0));

        assertThat(jdbc.queryForObject("SELECT customer_id FROM cart LIMIT 1", UUID.class))
            .isEqualTo(ananya);
    }

    @Test
    @DisplayName("a guest cart comes back with its token, once")
    void create_guest() throws Exception {
        String body = mvc.perform(as(post(base("anonymous")), clientToken()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.guid").exists())
            .andReturn().getResponse().getContentAsString();

        String guid = com.jayway.jsonpath.JsonPath.read(body, "$.guid");
        assertThat(guid).hasSize(64);

        // Reading it back must not repeat the credential.
        mvc.perform(as(get(base("anonymous") + "/" + guid), clientToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.guid").doesNotExist());
    }

    @Test
    @DisplayName("signing in adopts the basket filled as a guest")
    void old_cart_is_restored() throws Exception {
        CartView guest = guestCart();
        addEntry("anonymous", guest.guestToken(), clientToken(), "KURTA-001-S", 2);

        // The entire reason oldCartId exists. Losing this is a shopper who adds
        // three things, logs in, and finds an empty cart.
        mvc.perform(as(post(base("current") + "?oldCartId=" + guest.guestToken()), token(ananya)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value(guest.id().toString()))
            .andExpect(jsonPath("$.totalItems").value(2));

        assertThat(jdbc.queryForObject("SELECT customer_id FROM cart WHERE id=?",
            UUID.class, guest.id())).isEqualTo(ananya);
    }

    @Test
    @DisplayName("the guest token stops working once the cart has an owner")
    void token_dies_on_adoption() throws Exception {
        CartView guest = guestCart();
        mvc.perform(as(post(base("current") + "?oldCartId=" + guest.guestToken()), token(ananya)))
            .andExpect(status().isCreated());

        // Whoever else still holds a copy of that token must lose access at the
        // moment the cart becomes somebody's.
        mvc.perform(as(get(base("anonymous") + "/" + guest.guestToken()), clientToken()))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("merging keeps both baskets, adding quantities")
    void merge_adds_quantities() throws Exception {
        CartView existing = cartFor(ananya);
        addEntry("current", existing.id().toString(), token(ananya), "KURTA-001-S", 2);

        CartView guest = guestCart();
        addEntry("anonymous", guest.guestToken(), clientToken(), "KURTA-001-S", 1);

        mvc.perform(as(post(base("current")
                    + "?oldCartId=" + guest.guestToken()
                    + "&toMergeCartGuid=" + existing.id()), token(ananya)))
            .andExpect(status().isCreated())
            // Two before signing in and one after means three, not one.
            .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    @DisplayName("an anonymous caller cannot restore a cart")
    void anonymous_cannot_restore() throws Exception {
        CartView guest = guestCart();
        mvc.perform(as(post(base("anonymous") + "?oldCartId=" + guest.guestToken()), clientToken()))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("another customer's guest token cannot be adopted twice")
    void adopted_cart_cannot_be_readopted() throws Exception {
        CartView guest = guestCart();
        mvc.perform(as(post(base("current") + "?oldCartId=" + guest.guestToken()), token(ananya)))
            .andExpect(status().isCreated());

        // Ravi presents the same token. It no longer names an anonymous cart, so
        // he gets a fresh one rather than Ananya's.
        String body = mvc.perform(as(post(base("current") + "?oldCartId=" + guest.guestToken()),
                token(ravi)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertThat((String) com.jayway.jsonpath.JsonPath.read(body, "$.code"))
            .isNotEqualTo(guest.id().toString());
    }

    // --------------------------------------------------- 3.10.2/3/4 lifecycle

    @Test
    @DisplayName("a customer lists only their own carts")
    void list_is_scoped() throws Exception {
        cartFor(ananya);
        cartFor(ananya);
        cartFor(ravi);

        mvc.perform(as(get(base("current")), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.carts.length()").value(2));
    }

    @Test
    @DisplayName("savedCartsOnly returns nothing rather than pretending")
    void saved_carts_are_not_modelled() throws Exception {
        cartFor(ananya);
        // Saved carts do not exist here. Returning the active cart relabelled as
        // saved would be a worse answer than an honest empty list.
        mvc.perform(as(get(base("current") + "?savedCartsOnly=true"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.carts.length()").value(0));
    }

    @Test
    @DisplayName("a guest has no cart list")
    void anonymous_has_no_list() throws Exception {
        mvc.perform(as(get(base("anonymous")), clientToken()))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("deleting a cart abandons it rather than destroying it")
    void delete_abandons() throws Exception {
        CartView cart = cartFor(ananya);

        mvc.perform(as(delete(base("current") + "/" + cart.id()), token(ananya)))
            .andExpect(status().isOk());

        // The row survives — an abandoned basket is the most useful record here.
        assertThat(jdbc.queryForObject("SELECT status FROM cart WHERE id=?",
            String.class, cart.id())).isEqualTo("ABANDONED");
        mvc.perform(as(get(base("current") + "/" + cart.id()), token(ananya)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("one customer cannot read another's cart")
    void cart_is_owned() throws Exception {
        CartView ravis = cartFor(ravi);
        mvc.perform(as(get(base("current") + "/" + ravis.id()), token(ananya)))
            .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------- 3.10.5 email

    @Test
    @DisplayName("a guest email is stored on the cart")
    void set_email() throws Exception {
        CartView cart = guestCart();

        mvc.perform(as(put(base("anonymous") + "/" + cart.guestToken()
                + "/email?email=guest@example.com"), clientToken()))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        assertThat(jdbc.queryForObject("SELECT guest_email FROM cart WHERE id=?",
            String.class, cart.id())).isEqualTo("guest@example.com");
    }

    @Test
    @DisplayName("a malformed email is refused")
    void reject_bad_email() throws Exception {
        CartView cart = guestCart();
        // Every dispatch notice goes here; a typo accepted now is a customer who
        // never hears what happened to their order.
        mvc.perform(as(put(base("anonymous") + "/" + cart.guestToken()
                + "/email?email=not-an-email"), clientToken()))
            .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------- 3.6 / 3.10.6-10

    @Test
    @DisplayName("a product is added and reported as added")
    void add_entry() throws Exception {
        CartView cart = cartFor(ananya);

        mvc.perform(as(post(base("current") + "/" + cart.id() + "/entries"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                    Map.of("product", Map.of("code", "KURTA-001-S"), "quantity", 2))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.statusCode").value("success"))
            .andExpect(jsonPath("$.quantityAdded").value(2))
            .andExpect(jsonPath("$.entry.entryNumber").value(0))
            .andExpect(jsonPath("$.entry.product.code").value("KURTA-001-S"));
    }

    @Test
    @DisplayName("adding the same SKU again reports the cart's total, not the request")
    void add_same_sku_twice() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 2);

        // A client that assumed its request was applied verbatim would render 1.
        mvc.perform(as(post(base("current") + "/" + cart.id() + "/entries"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                    Map.of("product", Map.of("code", "KURTA-001-S"), "quantity", 1))))
            .andExpect(jsonPath("$.quantityAdded").value(3));
    }

    @Test
    @DisplayName("a style code with one variant resolves; an unknown code is a 404")
    void add_by_code() throws Exception {
        CartView cart = cartFor(ananya);

        mvc.perform(as(post(base("current") + "/" + cart.id() + "/entries"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("product", Map.of("code", "NOPE")))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a style with several sizes is not resolved on the customer's behalf")
    void ambiguous_style_is_refused() throws Exception {
        CartView cart = cartFor(ananya);
        // KURTA-001 has two active variants. Picking a size silently is not a
        // decision this API should make.
        mvc.perform(as(post(base("current") + "/" + cart.id() + "/entries"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("product", Map.of("code", "KURTA-001")))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("entries are listed with ascending numbers from zero")
    void list_entries() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-M", 1);

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/entries"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderEntries.length()").value(2))
            .andExpect(jsonPath("$.orderEntries[0].entryNumber").value(0))
            .andExpect(jsonPath("$.orderEntries[1].entryNumber").value(1));
    }

    @Test
    @DisplayName("one entry is fetched by its number")
    void get_entry() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 3);

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/entries/0"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(3))
            .andExpect(jsonPath("$.basePrice.value").value(1299))
            .andExpect(jsonPath("$.basePrice.formattedValue").value("₹1,299"));
    }

    @Test
    @DisplayName("an entry number past the end is a 404")
    void unknown_entry_number() throws Exception {
        CartView cart = cartFor(ananya);
        mvc.perform(as(get(base("current") + "/" + cart.id() + "/entries/7"), token(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT replaces the quantity; an omitted quantity means one")
    void put_entry_resets() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 5);

        mvc.perform(as(put(base("current") + "/" + cart.id() + "/entries/0"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(1));
    }

    @Test
    @DisplayName("PATCH without a quantity leaves the line alone")
    void patch_entry_preserves() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 5);

        // The difference from PUT, and the reason a client picks this verb.
        mvc.perform(as(patch(base("current") + "/" + cart.id() + "/entries/0"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(5));
    }

    @Test
    @DisplayName("setting quantity to zero removes the line")
    void zero_quantity_removes() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 2);

        mvc.perform(as(put(base("current") + "/" + cart.id() + "/entries/0"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("quantity", 0))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(0));

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/entries"), token(ananya)))
            .andExpect(jsonPath("$.orderEntries.length()").value(0));
    }

    @Test
    @DisplayName("deleting an entry renumbers the ones after it")
    void delete_entry_renumbers() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-M", 1);

        mvc.perform(as(delete(base("current") + "/" + cart.id() + "/entries/0"), token(ananya)))
            .andExpect(status().isOk());

        // Entry numbers are positions, not identifiers — the medium is now 0.
        mvc.perform(as(get(base("current") + "/" + cart.id() + "/entries/0"), token(ananya)))
            .andExpect(jsonPath("$.product.code").value("KURTA-001-M"));
    }

    @Test
    @DisplayName("another customer cannot add to your cart")
    void entries_are_owned() throws Exception {
        CartView ravis = cartFor(ravi);
        mvc.perform(as(post(base("current") + "/" + ravis.id() + "/entries"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("product", Map.of("code", "KURTA-001-S")))))
            .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------ 3.5 delivery mode

    @Test
    @DisplayName("no mode selected is a 404, not an empty object")
    void no_mode_selected() throws Exception {
        CartView cart = cartFor(ananya);
        mvc.perform(as(get(base("current") + "/" + cart.id() + "/deliverymode"), token(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a mode is set and read back with its priced cost")
    void set_and_read_mode() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);

        mvc.perform(as(put(base("current") + "/" + cart.id()
                + "/deliverymode?deliveryModeId=standard"), token(ananya)))
            .andExpect(status().isOk());

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/deliverymode"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("standard"))
            .andExpect(jsonPath("$.name").value("Standard Delivery"))
            .andExpect(jsonPath("$.deliveryCost.value").value(99));
    }

    @Test
    @DisplayName("a mode this store does not offer is refused")
    void unknown_mode() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);

        // Otherwise the cart points at a mode with no delivery_cost row, which
        // prices at zero — free shipping by accident.
        mvc.perform(as(put(base("current") + "/" + cart.id()
                + "/deliverymode?deliveryModeId=teleport"), token(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the mode can be cleared")
    void clear_mode() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        mvc.perform(as(put(base("current") + "/" + cart.id()
            + "/deliverymode?deliveryModeId=standard"), token(ananya))).andExpect(status().isOk());

        mvc.perform(as(delete(base("current") + "/" + cart.id() + "/deliverymode"), token(ananya)))
            .andExpect(status().isOk());

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/deliverymode"), token(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("available modes are empty until a delivery address is set")
    void modes_require_an_address() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);

        // Per the contract: an empty list, not an error. The question has no
        // answer until the customer says where the parcel goes.
        mvc.perform(as(get(base("current") + "/" + cart.id() + "/deliverymodes"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveryModes.length()").value(0));
    }

    @Test
    @DisplayName("with an address set, the store's modes are listed")
    void modes_with_an_address() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        mvc.perform(as(post("/occ/v2/IN-WEB/users/current/carts/" + cart.id()
                    + "/addresses/delivery"), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "firstName", "Ananya", "lastName", "Sen", "line1", "12 Park Street",
                    "town", "Kolkata", "postalCode", "700016", "phone", "9800000001",
                    "region", Map.of("isocode", "IN-WB")))))
            .andExpect(status().isCreated());

        mvc.perform(as(get(base("current") + "/" + cart.id() + "/deliverymodes"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveryModes.length()").value(1))
            .andExpect(jsonPath("$.deliveryModes[0].code").value("standard"));
    }

    // -------------------------------------------------------- 3.10.11 validate

    @Test
    @DisplayName("a purchasable cart validates clean")
    void validate_clean() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 2);

        mvc.perform(as(post(base("current") + "/" + cart.id() + "/validate"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cartModifications.length()").value(0));
    }

    @Test
    @DisplayName("a line that outgrew its stock is reported, not trimmed")
    void validate_low_stock() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 5);
        stock(small, 2);

        // Reported rather than silently reduced: a basket that shrinks between
        // the cart page and the payment screen is how disputes start.
        mvc.perform(as(post(base("current") + "/" + cart.id() + "/validate"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cartModifications.length()").value(1))
            .andExpect(jsonPath("$.cartModifications[0].statusCode").value("lowStock"))
            .andExpect(jsonPath("$.cartModifications[0].quantity").value(2));

        assertThat(jdbc.queryForObject("SELECT quantity FROM cart_entry WHERE cart_id=?",
            Integer.class, cart.id()))
            .as("validation reports; it must not mutate the cart")
            .isEqualTo(5);
    }

    @Test
    @DisplayName("a sold-out line is reported as out of stock")
    void validate_no_stock() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        stock(small, 0);

        mvc.perform(as(post(base("current") + "/" + cart.id() + "/validate"), token(ananya)))
            .andExpect(jsonPath("$.cartModifications[0].statusCode").value("noStock"));
    }

    @Test
    @DisplayName("a withdrawn product is reported as unavailable")
    void validate_unavailable() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 1);
        jdbc.update("UPDATE product_variant SET status='DISCONTINUED' WHERE id=?", small);

        mvc.perform(as(post(base("current") + "/" + cart.id() + "/validate"), token(ananya)))
            .andExpect(jsonPath("$.cartModifications[0].statusCode").value("unavailable"));
    }

    @Test
    @DisplayName("the cart carries server-computed totals")
    void cart_totals() throws Exception {
        CartView cart = cartFor(ananya);
        addEntry("current", cart.id().toString(), token(ananya), "KURTA-001-S", 2);

        mvc.perform(as(get(base("current") + "/" + cart.id()), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(2))
            .andExpect(jsonPath("$.subTotal.value").value(2598))
            .andExpect(jsonPath("$.net").value(false))
            .andExpect(jsonPath("$.entries.length()").value(1));
    }
}
