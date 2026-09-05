package com.fashion.commerce.it;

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
 * Saved carts. Sections 3.27.1–3.27.5.
 *
 * <p>The property doing the most work here is that a saved cart stops being the
 * session cart: a basket parked in March must not answer to {@code current} in
 * June, and must not appear in the ordinary cart list.
 */
@AutoConfigureMockMvc
class OccSaveCartIT extends AbstractIntegrationTest {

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

    UUID storeId, ananya, ravi, small;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        ananya = customer("ananya@example.com", "9800000001");
        ravi   = customer("ravi@example.com", "9800000002");

        UUID kurta = fixtures.product("KURTA-001");
        small = fixtures.variant(kurta, "KURTA-001-S");
        jdbc.update("UPDATE product SET status='ACTIVE' WHERE id=?", kurta);
        jdbc.update("UPDATE product_variant SET status='ACTIVE' WHERE id=?", small);
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(small, "INR", new BigDecimal("1299"))));
    }

    private UUID customer(String email, String phone) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES (?, ?, 'Test', 'ACTIVE', true) RETURNING id
            """, UUID.class, email, phone);
    }

    private String token(UUID c) { return accessTokens.issueForCustomer(c, Set.of("basic")); }

    private String clientToken() {
        String id = "save-it-client";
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

    private String at(String cartId) {
        return "/occ/v2/IN-WEB/users/current/carts/" + cartId;
    }

    private CartView cartWithAnItem(UUID customerId) {
        CartView cart = tx.execute(s -> carts.createFor(storeId, "INR", "en-IN", customerId));
        tx.executeWithoutResult(s -> carts.addEntry(cart.id(), small, 2));
        return cart;
    }

    private String save(UUID cartId, String token, String name) throws Exception {
        return mvc.perform(as(patch(at(cartId.toString()) + "/save?saveCartName=" + name), token))
            .andReturn().getResponse().getContentAsString();
    }

    // ---------------------------------------------------------------- 3.27.4

    @Test
    @DisplayName("a cart is saved under a name")
    void save_a_cart() throws Exception {
        CartView cart = cartWithAnItem(ananya);

        mvc.perform(as(patch(at(cart.id().toString())
                + "/save?saveCartName=Diwali&saveCartDescription=gifts"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.code").value(cart.id().toString()))
            .andExpect(jsonPath("$.savedCartData.name").value("Diwali"))
            .andExpect(jsonPath("$.savedCartData.description").value("gifts"))
            .andExpect(jsonPath("$.savedCartData.saveTime").exists())
            .andExpect(jsonPath("$.savedCartData.totalItems").value(2));

        assertThat(jdbc.queryForObject("SELECT status FROM cart WHERE id=?",
            String.class, cart.id())).isEqualTo("SAVED");
    }

    @Test
    @DisplayName("a saved cart stops being the session cart")
    void saved_cart_is_no_longer_current() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        // The whole reason this is a status rather than a flag. A basket parked
        // in March must not turn up as 'current' in June.
        mvc.perform(as(get(at("current")), token(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a saved cart drops out of the ordinary cart list")
    void saved_cart_leaves_the_active_list() throws Exception {
        CartView kept = cartWithAnItem(ananya);
        CartView parked = cartWithAnItem(ananya);
        save(parked.id(), token(ananya), "Diwali");

        mvc.perform(as(get("/occ/v2/IN-WEB/users/current/carts"), token(ananya)))
            .andExpect(jsonPath("$.carts.length()").value(1))
            .andExpect(jsonPath("$.carts[0].code").value(kept.id().toString()));
    }

    @Test
    @DisplayName("savedCartsOnly now returns the saved carts")
    void saved_carts_only() throws Exception {
        cartWithAnItem(ananya);
        CartView parked = cartWithAnItem(ananya);
        save(parked.id(), token(ananya), "Diwali");

        mvc.perform(as(get("/occ/v2/IN-WEB/users/current/carts?savedCartsOnly=true"),
                token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.carts.length()").value(1))
            .andExpect(jsonPath("$.carts[0].name").value("Diwali"));
    }

    @Test
    @DisplayName("two saved carts cannot share a name")
    void names_are_unique_per_customer() throws Exception {
        CartView first = cartWithAnItem(ananya);
        CartView second = cartWithAnItem(ananya);
        save(first.id(), token(ananya), "Diwali");

        // A list whose purpose is for a person to recognise which basket is
        // which is useless with two entries called "Diwali".
        mvc.perform(as(patch(at(second.id().toString()) + "/save?saveCartName=Diwali"),
                token(ananya)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("two customers may each have a cart of the same name")
    void names_are_only_unique_within_one_customer() throws Exception {
        CartView hers = cartWithAnItem(ananya);
        CartView his = cartWithAnItem(ravi);
        save(hers.id(), token(ananya), "Diwali");

        mvc.perform(as(patch(at(his.id().toString()) + "/save?saveCartName=Diwali"), token(ravi)))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("re-saving the same cart under its own name is allowed")
    void resave_is_idempotent() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        // Otherwise a client editing only the description would be refused for
        // clashing with itself.
        mvc.perform(as(patch(at(cart.id().toString())
                + "/save?saveCartName=Diwali&saveCartDescription=updated"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.description").value("updated"));
    }

    @Test
    @DisplayName("an anonymous caller cannot save a cart")
    void anonymous_cannot_save() throws Exception {
        CartView guest = tx.execute(s -> carts.createGuest(storeId, "INR", "en-IN"));
        mvc.perform(as(patch("/occ/v2/IN-WEB/users/anonymous/carts/"
                + guest.guestToken() + "/save?saveCartName=Later"), clientToken()))
            .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- 3.27.5

    @Test
    @DisplayName("a saved cart is fetched back")
    void get_saved_cart() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        mvc.perform(as(get(at(cart.id().toString()) + "/savedcart"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.name").value("Diwali"))
            .andExpect(jsonPath("$.savedCartData.entries.length()").value(1));
    }

    @Test
    @DisplayName("an active cart is not a saved cart")
    void active_cart_is_not_saved() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        mvc.perform(as(get(at(cart.id().toString()) + "/savedcart"), token(ananya)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("one customer cannot read another's saved cart")
    void saved_carts_are_owned() throws Exception {
        CartView his = cartWithAnItem(ravi);
        save(his.id(), token(ravi), "Diwali");

        mvc.perform(as(get(at(his.id().toString()) + "/savedcart"), token(ananya)))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    // ---------------------------------------------------------------- 3.27.3

    @Test
    @DisplayName("restoring makes it the session cart again")
    void restore() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        mvc.perform(as(patch(at(cart.id().toString()) + "/restoresavedcart"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.code").value(cart.id().toString()))
            // The save attributes go with it — it is no longer parked.
            .andExpect(jsonPath("$.savedCartData.name").doesNotExist());

        mvc.perform(as(get(at("current")), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(cart.id().toString()));
    }

    @Test
    @DisplayName("a restored cart is re-priced rather than trusted")
    void restore_recalculates() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        // It may have been parked for months. The totals it was saved with are
        // the ones the customer would otherwise be charged.
        jdbc.update("DELETE FROM price_row WHERE variant_id = ?", small);
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(small, "INR", new BigDecimal("1499"))));

        mvc.perform(as(patch(at(cart.id().toString()) + "/restoresavedcart"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.subTotal.value").value(2998));
    }

    @Test
    @DisplayName("only a saved cart can be restored")
    void restore_requires_saved() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        mvc.perform(as(patch(at(cart.id().toString()) + "/restoresavedcart"), token(ananya)))
            .andExpect(status().isConflict());
    }

    // ---------------------------------------------------------------- 3.27.2

    @Test
    @DisplayName("flagging for deletion strips the save attributes but keeps the row")
    void flag_for_deletion() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        mvc.perform(as(patch(at(cart.id().toString()) + "/flagForDeletion"), token(ananya)))
            .andExpect(status().isOk())
            // The response describes what was given up, so a client can confirm
            // which basket it just discarded.
            .andExpect(jsonPath("$.savedCartData.name").value("Diwali"));

        // Nothing is deleted here, per the contract — the sweeper's business.
        assertThat(jdbc.queryForList("SELECT id FROM cart WHERE id=?", cart.id())).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT name FROM cart WHERE id=?",
            String.class, cart.id())).isNull();
        assertThat(jdbc.queryForObject("SELECT status FROM cart WHERE id=?",
            String.class, cart.id())).isEqualTo("ABANDONED");
    }

    @Test
    @DisplayName("a flagged name is free to reuse")
    void flagged_name_is_released() throws Exception {
        CartView first = cartWithAnItem(ananya);
        save(first.id(), token(ananya), "Diwali");
        mvc.perform(as(patch(at(first.id().toString()) + "/flagForDeletion"), token(ananya)))
            .andExpect(status().isOk());

        CartView second = cartWithAnItem(ananya);
        mvc.perform(as(patch(at(second.id().toString()) + "/save?saveCartName=Diwali"),
                token(ananya)))
            .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- 3.27.1

    @Test
    @DisplayName("a saved cart is cloned into a second saved cart")
    void clone_saved_cart() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        String body = mvc.perform(as(post(at(cart.id().toString()) + "/clonesavedcart"),
                    token(ananya))
                .param("name", "Diwali 2027").param("description", "next year"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.name").value("Diwali 2027"))
            .andExpect(jsonPath("$.savedCartData.description").value("next year"))
            .andExpect(jsonPath("$.savedCartData.totalItems").value(2))
            .andReturn().getResponse().getContentAsString();

        String copyId = com.jayway.jsonpath.JsonPath.read(body, "$.savedCartData.code");
        assertThat(copyId).isNotEqualTo(cart.id().toString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cart WHERE status='SAVED'",
            Integer.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("editing the clone does not disturb the original")
    void clone_is_a_copy() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        String body = mvc.perform(as(post(at(cart.id().toString())
                + "/clonesavedcart?name=Copy"), token(ananya)))
            .andReturn().getResponse().getContentAsString();
        UUID copyId = UUID.fromString(
            com.jayway.jsonpath.JsonPath.read(body, "$.savedCartData.code"));

        // A copy, not a reference — the point is reusing a basket without
        // consuming it.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM cart_entry WHERE cart_id=?", Integer.class, copyId))
            .isEqualTo(1);
        assertThat(jdbc.queryForObject(
            "SELECT quantity FROM cart_entry WHERE cart_id=?", Integer.class, cart.id()))
            .isEqualTo(2);
    }

    @Test
    @DisplayName("a clone with no name gets one derived from the original")
    void clone_default_name() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        mvc.perform(as(post(at(cart.id().toString()) + "/clonesavedcart"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedCartData.name").value("Diwali (copy)"));
    }

    @Test
    @DisplayName("a clone cannot take a name already in use")
    void clone_name_clash() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        save(cart.id(), token(ananya), "Diwali");

        mvc.perform(as(post(at(cart.id().toString()) + "/clonesavedcart?name=Diwali"),
                token(ananya)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("only a saved cart can be cloned")
    void clone_requires_saved() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        mvc.perform(as(post(at(cart.id().toString()) + "/clonesavedcart?name=Copy"), token(ananya)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("every save-cart endpoint needs a token")
    void secured() throws Exception {
        CartView cart = cartWithAnItem(ananya);
        mvc.perform(get(at(cart.id().toString()) + "/savedcart"))
            .andExpect(status().isUnauthorized());
        mvc.perform(patch(at(cart.id().toString()) + "/save?saveCartName=X"))
            .andExpect(status().isUnauthorized());
    }
}
