package com.fashion.commerce.it;

import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The delivery address on a cart.
 *
 * <p>A cart is the one place on this surface where an anonymous caller is
 * legitimate, so the security cases here are the mirror image of the address
 * book's: the question is not "is this a person" but "does this caller hold the
 * cart". Most of what follows is about the ways that can be faked.
 */
@AutoConfigureMockMvc
class OccCartAddressIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CartService carts;
    @Autowired AccountService accounts;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired com.fashion.commerce.user.domain.AccessTokenIssuer accessTokens;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, ananya, ravi;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        ananya = customer("ananya@example.com", "9800000001");
        ravi = customer("ravi@example.com", "9800000002");
    }

    private UUID customer(String email, String phone) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES (?, ?, 'Test', 'ACTIVE', true) RETURNING id
            """, UUID.class, email, phone);
    }

    private String customerToken(UUID customerId) {
        return accessTokens.issueForCustomer(customerId, Set.of("basic"));
    }

    private String clientToken() {
        String id = "cart-test-client";
        jdbc.update("DELETE FROM oauth_client WHERE client_id = ?", id);
        tx.executeWithoutResult(s -> clients.save(new com.fashion.commerce.user.domain.OAuthClient(
            id, passwords.encode("s3cret-value"), "Test",
            Set.of("client_credentials"), Set.of("basic"))));
        return tokens.issue("client_credentials", id, "s3cret-value", null, null, null)
            .access_token();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder r, String token) {
        return r.header("Authorization", "Bearer " + token);
    }

    private String url(String userId, String cartId) {
        return "/occ/v2/IN-WEB/users/" + userId + "/carts/" + cartId + "/addresses/delivery";
    }

    private CartView customerCart(UUID customerId) {
        return tx.execute(s -> carts.createFor(storeId, "INR", "en-IN", customerId));
    }

    private CartView guestCart() {
        return tx.execute(s -> carts.createGuest(storeId, "INR", "en-IN"));
    }

    private Map<String, Object> body(String line1) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("firstName", "Ananya");
        a.put("lastName", "Sen");
        a.put("line1", line1);
        a.put("line2", "Flat 3B");
        a.put("town", "Kolkata");
        a.put("postalCode", "700016");
        a.put("phone", "9800000001");
        a.put("region", Map.of("isocode", "IN-WB"));
        return a;
    }

    private UUID deliveryAddressOf(UUID cartId) {
        return jdbc.queryForObject(
            "SELECT delivery_address_id FROM cart WHERE id = ?", UUID.class, cartId);
    }

    private UUID bookAddress(UUID customerId, String line1) {
        return tx.execute(s -> accounts.addAddress(customerId, new AddressCommand(
            "Home", "Ananya Sen", "9800000001", line1, "Flat 3B", "Near the park",
            "Kolkata", "West Bengal", "700016"))).id();
    }

    // ------------------------------------------------------- who holds a cart

    @Test
    @DisplayName("a guest cart is reached by its token, not by its id")
    void guest_cart_id_is_not_a_credential() throws Exception {
        CartView cart = guestCart();

        // The id is in URLs, logs and the database; the token is the secret. If
        // the id worked here, the token would be decorative.
        mvc.perform(as(post(url("anonymous", cart.id().toString())), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isNotFound());

        mvc.perform(as(post(url("anonymous", cart.guestToken())), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("'anonymous' cannot reach a signed-in customer's cart")
    void anonymous_cannot_claim_an_owned_cart() throws Exception {
        CartView cart = customerCart(ananya);

        // The obvious attack: skip the identity check by declaring yourself
        // anonymous, and name somebody's cart.
        mvc.perform(as(post(url("anonymous", cart.id().toString())), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("Hijacked"))))
            .andExpect(status().isNotFound());

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    @Test
    @DisplayName("one customer cannot set the delivery address on another's cart")
    void cannot_touch_another_customers_cart() throws Exception {
        CartView cart = customerCart(ravi);

        mvc.perform(as(post(url("current", cart.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("Hijacked"))))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    @Test
    @DisplayName("a machine token cannot act as a named customer")
    void client_token_cannot_be_a_customer() throws Exception {
        CartView cart = customerCart(ananya);

        // client_credentials is allowed on this endpoint — but only for guest
        // carts. It is not a person, so it cannot be 'current'.
        mvc.perform(as(post(url("current", cart.id().toString())), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("an ownerless cart cannot be claimed by anyone")
    void legacy_ownerless_cart_is_unreachable() throws Exception {
        // Carts created before ownership was recorded have neither a customer
        // nor a token. There is no claim to verify, so nobody gets them.
        CartView orphan = tx.execute(s -> carts.create(storeId, "INR", "en-IN"));

        mvc.perform(as(post(url("current", orphan.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a cart from another store is not this site's to change")
    void cart_from_another_store() throws Exception {
        UUID other = fixtures.store("IN-APP");
        CartView cart = tx.execute(s -> carts.createFor(other, "INR", "en-IN", ananya));

        mvc.perform(as(post(url("current", cart.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("no token is 401")
    void no_token() throws Exception {
        CartView cart = customerCart(ananya);
        mvc.perform(post(url("current", cart.id().toString()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("'current' has no meaning for a guest")
    void current_cart_is_meaningless_anonymously() throws Exception {
        guestCart();
        mvc.perform(as(post(url("anonymous", "current")), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("'current' resolves to the customer's most recent cart")
    void current_cart_for_a_customer() throws Exception {
        customerCart(ananya);
        CartView newest = customerCart(ananya);

        mvc.perform(as(post(url("current", "current")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isCreated());

        assertThat(deliveryAddressOf(newest.id())).isNotNull();
    }

    // --------------------------------------------------------------- 3.4.1

    @Test
    @DisplayName("an address is created and attached to the cart")
    void create_and_attach() throws Exception {
        CartView cart = customerCart(ananya);

        String response = mvc.perform(as(post(url("current", cart.id().toString())),
                    customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.line1").value("12 Park Street"))
            .andExpect(jsonPath("$.region.name").value("West Bengal"))
            .andExpect(jsonPath("$.country.isocode").value("IN"))
            .andReturn().getResponse().getContentAsString();

        UUID created = UUID.fromString(com.jayway.jsonpath.JsonPath.read(response, "$.id"));
        assertThat(deliveryAddressOf(cart.id())).isEqualTo(created);
    }

    @Test
    @DisplayName("a signed-in customer's checkout address joins their address book")
    void customer_address_is_saved_to_the_book() throws Exception {
        CartView cart = customerCart(ananya);

        mvc.perform(as(post(url("current", cart.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isCreated());

        // What a shopper expects: typed once at checkout, offered next time.
        assertThat(accounts.addresses(ananya)).singleElement()
            .satisfies(a -> assertThat(a.line1()).isEqualTo("12 Park Street"));
    }

    @Test
    @DisplayName("a guest's address belongs to nobody's address book")
    void guest_address_is_detached() throws Exception {
        CartView cart = guestCart();

        mvc.perform(as(post(url("anonymous", cart.guestToken())), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject(
            "SELECT customer_id FROM address WHERE line1 = '12 Park Street'", UUID.class))
            .as("a detached row must never surface in a customer's saved addresses")
            .isNull();
    }

    @Test
    @DisplayName("correcting a guest address does not leave the old one behind")
    void replacing_a_guest_address_cleans_up() throws Exception {
        CartView cart = guestCart();
        String path = url("anonymous", cart.guestToken());

        mvc.perform(as(post(path), clientToken()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("12 Park Street")))).andExpect(status().isCreated());
        mvc.perform(as(post(path), clientToken()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("5 Lake Road")))).andExpect(status().isCreated());

        // Otherwise every typo at guest checkout leaves a row holding somebody's
        // name, phone and street with nothing pointing at it.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM address", Integer.class))
            .isEqualTo(1);
    }

    @Test
    @DisplayName("re-entering an address does not duplicate the customer's book")
    void replacing_an_owned_address_keeps_the_book() throws Exception {
        CartView cart = customerCart(ananya);
        String path = url("current", cart.id().toString());
        String token = customerToken(ananya);

        mvc.perform(as(post(path), token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("12 Park Street")))).andExpect(status().isCreated());
        mvc.perform(as(post(path), token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("5 Lake Road")))).andExpect(status().isCreated());

        // Both are the customer's own saved addresses; neither may be deleted
        // just because the cart stopped pointing at it.
        assertThat(accounts.addresses(ananya)).hasSize(2);
    }

    @Test
    @DisplayName("an invalid PIN code is a 400")
    void create_rejects_bad_postcode() throws Exception {
        CartView cart = customerCart(ananya);
        Map<String, Object> bad = body("12 Park Street");
        bad.put("postalCode", "0123");

        mvc.perform(as(post(url("current", cart.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(bad)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("an ordered cart can no longer be changed")
    void ordered_cart_is_closed() throws Exception {
        CartView cart = customerCart(ananya);
        jdbc.update("UPDATE cart SET status = 'ORDERED' WHERE id = ?", cart.id());

        mvc.perform(as(post(url("current", cart.id().toString())), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("12 Park Street"))))
            .andExpect(status().isConflict());
    }

    // --------------------------------------------------------------- 3.4.2

    @Test
    @DisplayName("an existing address from the book is assigned")
    void assign_existing() throws Exception {
        CartView cart = customerCart(ananya);
        UUID saved = bookAddress(ananya, "12 Park Street");

        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + saved),
                customerToken(ananya)))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        assertThat(deliveryAddressOf(cart.id())).isEqualTo(saved);
    }

    @Test
    @DisplayName("another customer's address cannot be assigned")
    void cannot_assign_someone_elses_address() throws Exception {
        CartView cart = customerCart(ananya);
        UUID ravisAddress = bookAddress(ravi, "9 Ravi Road");

        // Assigning it would copy Ravi's name, phone and street onto Ananya's
        // order — readable to her on every checkout screen afterwards.
        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + ravisAddress),
                customerToken(ananya)))
            .andExpect(status().isNotFound());

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    @Test
    @DisplayName("a guest can only re-assign the address already on their cart")
    void guest_cannot_assign_an_arbitrary_address() throws Exception {
        CartView cart = guestCart();
        UUID someonesAddress = bookAddress(ananya, "12 Park Street");

        // A guest has no address book, so any id they can name is one they
        // guessed. There is no legitimate call that looks like this.
        mvc.perform(as(put(url("anonymous", cart.guestToken()) + "?addressId=" + someonesAddress),
                clientToken()))
            .andExpect(status().isNotFound());

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    @Test
    @DisplayName("a guest re-assigning their own address succeeds")
    void guest_can_reassign_its_own() throws Exception {
        CartView cart = guestCart();
        mvc.perform(as(post(url("anonymous", cart.guestToken())), clientToken())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("12 Park Street")))).andExpect(status().isCreated());
        UUID own = deliveryAddressOf(cart.id());

        mvc.perform(as(put(url("anonymous", cart.guestToken()) + "?addressId=" + own), clientToken()))
            .andExpect(status().isOk());
        assertThat(deliveryAddressOf(cart.id())).isEqualTo(own);
    }

    @Test
    @DisplayName("an address id that does not exist is a 404")
    void assign_unknown_address() throws Exception {
        CartView cart = customerCart(ananya);
        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + UUID.randomUUID()),
                customerToken(ananya)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an address outside the store's delivery country is refused")
    void undeliverable_country() throws Exception {
        CartView cart = customerCart(ananya);
        UUID saved = bookAddress(ananya, "12 Park Street");
        jdbc.update("UPDATE address SET country = 'US' WHERE id = ?", saved);

        // Accepting it defers the failure to fulfilment, after payment.
        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + saved),
                customerToken(ananya)))
            .andExpect(status().isBadRequest());

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    // --------------------------------------------------------------- 3.4.3

    @Test
    @DisplayName("the delivery address is removed from the cart")
    void remove() throws Exception {
        CartView cart = customerCart(ananya);
        UUID saved = bookAddress(ananya, "12 Park Street");
        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + saved),
            customerToken(ananya))).andExpect(status().isOk());

        mvc.perform(as(delete(url("current", cart.id().toString())), customerToken(ananya)))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        assertThat(deliveryAddressOf(cart.id())).isNull();
    }

    @Test
    @DisplayName("removing it from the cart does not delete it from the address book")
    void remove_keeps_the_book_entry() throws Exception {
        CartView cart = customerCart(ananya);
        UUID saved = bookAddress(ananya, "12 Park Street");
        mvc.perform(as(put(url("current", cart.id().toString()) + "?addressId=" + saved),
            customerToken(ananya))).andExpect(status().isOk());

        mvc.perform(as(delete(url("current", cart.id().toString())), customerToken(ananya)))
            .andExpect(status().isOk());

        // The customer changed their mind about one order, not about an address
        // they saved.
        assertThat(accounts.addresses(ananya)).hasSize(1);
    }

    @Test
    @DisplayName("removing a guest's address deletes it outright")
    void remove_deletes_a_detached_address() throws Exception {
        CartView cart = guestCart();
        mvc.perform(as(post(url("anonymous", cart.guestToken())), clientToken())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body("12 Park Street")))).andExpect(status().isCreated());

        mvc.perform(as(delete(url("anonymous", cart.guestToken())), clientToken()))
            .andExpect(status().isOk());

        // Nothing can ever reach it again, so leaving it is retaining personal
        // data for no purpose.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM address", Integer.class)).isZero();
    }

    @Test
    @DisplayName("removing an address that was never set is harmless")
    void remove_when_absent() throws Exception {
        CartView cart = customerCart(ananya);
        mvc.perform(as(delete(url("current", cart.id().toString())), customerToken(ananya)))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("the guest token is handed over once and never echoed again")
    void guest_token_is_not_echoed() {
        CartView created = guestCart();

        assertThat(created.guestToken())
            .as("256 bits of hex, so a cart cannot be walked")
            .hasSize(64).matches("[0-9a-f]+");

        // It is the whole credential for this cart. Returning it from routine
        // reads would spread it through logs and caches to no benefit.
        assertThat(tx.execute(s -> carts.get(created.id())).guestToken())
            .isNull();
    }

    @Test
    @DisplayName("two guest carts do not share a token")
    void guest_tokens_are_distinct() {
        assertThat(guestCart().guestToken()).isNotEqualTo(guestCart().guestToken());
    }

    @Test
    @DisplayName("an unknown base site is a 404")
    void unknown_base_site() throws Exception {
        CartView cart = customerCart(ananya);
        mvc.perform(as(delete("/occ/v2/NOPE/users/current/carts/" + cart.id() + "/addresses/delivery"),
                customerToken(ananya)))
            .andExpect(status().isNotFound());
    }
}
