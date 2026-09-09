package com.fashion.commerce.it;

import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Customer profiles. Sections 3.29.1–3.29.8.
 *
 * <p>Two clusters carry the weight. The credential changes — login and password
 * — because a session that can move either one without proving the current
 * password is an account takeover. And closure, because the obvious reading of
 * "delete the profile" would destroy tax records.
 */
@AutoConfigureMockMvc
class OccUserIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountService accounts;
    @Autowired PasswordEncoder passwords;
    @Autowired com.fashion.commerce.user.persistence.OAuthClientRepository clients;
    @Autowired com.fashion.commerce.user.api.OAuthTokenService tokens;
    @Autowired com.fashion.commerce.user.domain.AccessTokenIssuer accessTokens;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse";

    UUID storeId, ananya, ravi;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        ananya = customer("ananya@example.com", "9800000001", "Ananya", "Sen");
        ravi   = customer("ravi@example.com",   "9800000002", "Ravi",   "Kumar");
    }

    private UUID customer(String email, String phone, String first, String last) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, last_name, status,
                                  phone_verified, password_hash)
            VALUES (?, ?, ?, ?, 'ACTIVE', true, ?) RETURNING id
            """, UUID.class, email, phone, first, last, passwords.encode(PASSWORD));
    }

    private String token(UUID c) { return accessTokens.issueForCustomer(c, Set.of("basic")); }

    private String clientToken() {
        String id = "user-it-client";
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

    private String u(String userId) { return "/occ/v2/IN-WEB/users/" + userId; }

    // ---------------------------------------------------------------- 3.29.1

    @Test
    @DisplayName("a customer registers with an email and password")
    void register() throws Exception {
        mvc.perform(as(post("/occ/v2/IN-WEB/users"), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "uid", "new@example.com", "password", "long-enough-1",
                    "firstName", "Meera", "lastName", "Nair"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.uid").value("new@example.com"))
            .andExpect(jsonPath("$.displayUid").value("new@example.com"))
            .andExpect(jsonPath("$.name").value("Meera Nair"))
            .andExpect(jsonPath("$.customerId").exists());
    }

    @Test
    @DisplayName("registration is the one endpoint a machine token may call")
    void register_needs_no_customer() throws Exception {
        // The caller does not have an account yet — that is the point of it.
        mvc.perform(as(post("/occ/v2/IN-WEB/users"), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "login", "viaLogin@example.com", "password", "long-enough-1",
                    "firstName", "Meera"))))
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("a newly registered account is not verified")
    void registration_verifies_nothing() throws Exception {
        mvc.perform(as(post("/occ/v2/IN-WEB/users"), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "uid", "new@example.com", "password", "long-enough-1",
                    "firstName", "Meera"))))
            .andExpect(status().isCreated());

        // Nothing was proven at sign-up, so the address must not yet work as a
        // password-reset route.
        assertThat(jdbc.queryForObject(
            "SELECT email_verified FROM customer WHERE email = 'new@example.com'",
            Boolean.class)).isFalse();
    }

    @Test
    @DisplayName("an email already registered is refused")
    void register_duplicate() throws Exception {
        mvc.perform(as(post("/occ/v2/IN-WEB/users"), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "uid", "ananya@example.com", "password", "long-enough-1",
                    "firstName", "Someone"))))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a short password is refused at registration too")
    void register_weak_password() throws Exception {
        // The same floor as a password change; a looser rule on the way in would
        // be the hole that makes the stricter one pointless.
        mvc.perform(as(post("/occ/v2/IN-WEB/users"), clientToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "uid", "new@example.com", "password", "short", "firstName", "Meera"))))
            .andExpect(status().isUnprocessableEntity());
    }

    // ------------------------------------------------------------ 3.29.2/3/5

    @Test
    @DisplayName("a customer reads their own profile")
    void profile() throws Exception {
        mvc.perform(as(get(u("current")), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.uid").value("ananya@example.com"))
            .andExpect(jsonPath("$.firstName").value("Ananya"))
            .andExpect(jsonPath("$.customerId").value(ananya.toString()));
    }

    @Test
    @DisplayName("the default shipping address rides along with the profile")
    void profile_carries_default_address() throws Exception {
        tx.execute(s -> accounts.addAddress(ananya, new AddressCommand(
            "Home", "Ananya Sen", "9800000001", "12 Park Street", null, null,
            "Kolkata", "West Bengal", "700016")));

        mvc.perform(as(get(u("current")), token(ananya)))
            .andExpect(jsonPath("$.defaultAddress.line1").value("12 Park Street"))
            .andExpect(jsonPath("$.defaultAddress.region.isocode").value("IN-WB"));
    }

    @Test
    @DisplayName("one customer cannot read another's profile")
    void profile_is_owned() throws Exception {
        mvc.perform(as(get(u(ravi.toString())), token(ananya)))
            .andExpect(status().isForbidden())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("a machine token cannot read a profile")
    void profile_refuses_client_token() throws Exception {
        mvc.perform(as(get(u("current")), clientToken()))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT replaces: an omitted name is cleared")
    void put_replaces() throws Exception {
        mvc.perform(as(put(u("current")), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("firstName", "Ananya"))))
            .andExpect(status().isOk());

        mvc.perform(as(get(u("current")), token(ananya)))
            .andExpect(jsonPath("$.firstName").value("Ananya"))
            .andExpect(jsonPath("$.lastName").doesNotExist());
    }

    @Test
    @DisplayName("PATCH changes only what was sent")
    void patch_merges() throws Exception {
        mvc.perform(as(patch(u("current")), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("firstName", "Ana"))))
            .andExpect(status().isOk());

        mvc.perform(as(get(u("current")), token(ananya)))
            .andExpect(jsonPath("$.firstName").value("Ana"))
            .andExpect(jsonPath("$.lastName").value("Sen"));
    }

    @Test
    @DisplayName("a profile update cannot move the login address")
    void profile_update_cannot_change_login() throws Exception {
        // Changing it needs the password, and 3.29.7 exists to do that. Letting
        // PUT do it silently is the takeover this API has to prevent.
        mvc.perform(as(put(u("current")), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "firstName", "Ananya", "uid", "attacker@example.com"))))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT email FROM customer WHERE id = ?",
            String.class, ananya)).isEqualTo("ananya@example.com");
    }

    @Test
    @DisplayName("one customer cannot rewrite another's profile")
    void put_is_owned() throws Exception {
        mvc.perform(as(put(u(ravi.toString())), token(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("firstName", "Hijacked"))))
            .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT first_name FROM customer WHERE id = ?",
            String.class, ravi)).isEqualTo("Ravi");
    }

    // ---------------------------------------------------------------- 3.29.6

    @Test
    @DisplayName("customer groups are the segments the customer belongs to")
    void customer_groups() throws Exception {
        UUID insiders = fixtures.segment("INSIDERS");
        jdbc.update("INSERT INTO customer_segment_member (customer_id, segment_id) VALUES (?,?)",
            ananya, insiders);

        mvc.perform(as(get(u("current") + "/customergroups"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userGroups.length()").value(1))
            .andExpect(jsonPath("$.userGroups[0].uid").value("INSIDERS"));
    }

    @Test
    @DisplayName("a customer in no segment gets an empty list")
    void no_groups() throws Exception {
        mvc.perform(as(get(u("current") + "/customergroups"), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userGroups.length()").value(0));
    }

    // ---------------------------------------------------------------- 3.29.7

    @Test
    @DisplayName("the login address changes on proof of the password")
    void change_login() throws Exception {
        mvc.perform(as(put(u("current") + "/login"), token(ananya))
                .param("newLogin", "ananya.sen@example.com").param("password", PASSWORD))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT email FROM customer WHERE id = ?",
            String.class, ananya)).isEqualTo("ananya.sen@example.com");
    }

    @Test
    @DisplayName("the wrong password does not change the login")
    void change_login_wrong_password() throws Exception {
        // The case the whole endpoint exists for: an unattended session that
        // could move the login and then trigger a reset owns the account.
        mvc.perform(as(put(u("current") + "/login"), token(ananya))
                .param("newLogin", "attacker@example.com").param("password", "guessing"))
            .andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject("SELECT email FROM customer WHERE id = ?",
            String.class, ananya)).isEqualTo("ananya@example.com");
    }

    @Test
    @DisplayName("a new login already in use is refused")
    void change_login_taken() throws Exception {
        mvc.perform(as(put(u("current") + "/login"), token(ananya))
                .param("newLogin", "ravi@example.com").param("password", PASSWORD))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("changing the login un-verifies the new address")
    void change_login_unverifies() throws Exception {
        jdbc.update("UPDATE customer SET email_verified = true WHERE id = ?", ananya);

        mvc.perform(as(put(u("current") + "/login"), token(ananya))
                .param("newLogin", "ananya.sen@example.com").param("password", PASSWORD))
            .andExpect(status().isOk());

        // Carrying the flag over would make an unproven address a reset route.
        assertThat(jdbc.queryForObject("SELECT email_verified FROM customer WHERE id = ?",
            Boolean.class, ananya)).isFalse();
    }

    // ---------------------------------------------------------------- 3.29.8

    @Test
    @DisplayName("the password changes on proof of the old one")
    void change_password() throws Exception {
        mvc.perform(as(put(u("current") + "/password"), token(ananya))
                .param("old", PASSWORD).param("new", "a-longer-new-one"))
            .andExpect(status().isCreated());

        String hash = jdbc.queryForObject("SELECT password_hash FROM customer WHERE id = ?",
            String.class, ananya);
        assertThat(passwords.matches("a-longer-new-one", hash)).isTrue();
    }

    @Test
    @DisplayName("the old password is required, despite being documented as optional")
    void change_password_requires_old() throws Exception {
        // "Required only for ROLE_CUSTOMERGROUP" — and every caller here is a
        // customer. Treating it as optional lets an unattended session take the
        // account without ever knowing the password.
        mvc.perform(as(put(u("current") + "/password"), token(ananya))
                .param("new", "a-longer-new-one"))
            .andExpect(status().isBadRequest());

        String hash = jdbc.queryForObject("SELECT password_hash FROM customer WHERE id = ?",
            String.class, ananya);
        assertThat(passwords.matches(PASSWORD, hash)).isTrue();
    }

    @Test
    @DisplayName("a wrong old password does not change anything")
    void change_password_wrong_old() throws Exception {
        mvc.perform(as(put(u("current") + "/password"), token(ananya))
                .param("old", "guessing").param("new", "a-longer-new-one"))
            .andExpect(status().is4xxClientError());

        assertThat(passwords.matches(PASSWORD, jdbc.queryForObject(
            "SELECT password_hash FROM customer WHERE id = ?", String.class, ananya))).isTrue();
    }

    @Test
    @DisplayName("changing the password ends every existing session")
    void change_password_revokes_sessions() throws Exception {
        jdbc.update("""
            INSERT INTO refresh_token (customer_id, token_hash, family_id, expires_at)
            VALUES (?, 'deadbeef', gen_random_uuid(), now() + interval '30 days')
            """, ananya);

        mvc.perform(as(put(u("current") + "/password"), token(ananya))
                .param("old", PASSWORD).param("new", "a-longer-new-one"))
            .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM refresh_token WHERE customer_id = ? AND revoked_at IS NULL
            """, Integer.class, ananya))
            .as("a password change that leaves a thief's session alive changes nothing")
            .isZero();
    }

    // ---------------------------------------------------------------- 3.29.4

    @Test
    @DisplayName("closing an account strips the personal data but keeps the row")
    void close_account() throws Exception {
        mvc.perform(as(delete(u("current")), token(ananya)))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        Map<String, Object> row = jdbc.queryForMap(
            "SELECT status, email, phone, first_name, password_hash FROM customer WHERE id = ?",
            ananya);
        assertThat(row.get("status")).isEqualTo("CLOSED");
        assertThat((String) row.get("email")).doesNotContain("ananya");
        assertThat(row.get("phone")).isNull();
        assertThat(row.get("first_name")).isNull();
        assertThat(row.get("password_hash")).isNull();
    }

    @Test
    @DisplayName("closing an account does not destroy the customer's orders")
    void close_keeps_orders() throws Exception {
        jdbc.update("""
            INSERT INTO customer_order (order_number, store_id, customer_id, currency, locale,
                                        ship_recipient_name, ship_phone, ship_line1, ship_city,
                                        ship_state, ship_postal_code, delivery_mode_code,
                                        status, subtotal, grand_total)
            VALUES ('IN-WEB-0001', ?, ?, 'INR', 'en-IN',
                    'Ananya Sen', '9800000001', '12 Park Street', 'Kolkata',
                    'West Bengal', '700016', 'standard',
                    'CONFIRMED', 1299, 1299)
            """, storeId, ananya);

        mvc.perform(as(delete(u("current")), token(ananya))).andExpect(status().isOk());

        // The order is a tax record: GST invoices are retained for 72 months
        // under section 36 of the CGST Act. A hard delete would also simply fail
        // — customer_order.customer_id has no ON DELETE clause.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM customer_order WHERE customer_id = ?", Integer.class, ananya))
            .isEqualTo(1);
    }

    @Test
    @DisplayName("closing an account ends every session and removes the addresses")
    void close_revokes_and_clears() throws Exception {
        tx.execute(s -> accounts.addAddress(ananya, new AddressCommand(
            "Home", "Ananya Sen", "9800000001", "12 Park Street", null, null,
            "Kolkata", "West Bengal", "700016")));
        jdbc.update("""
            INSERT INTO refresh_token (customer_id, token_hash, family_id, expires_at)
            VALUES (?, 'deadbeef', gen_random_uuid(), now() + interval '30 days')
            """, ananya);

        mvc.perform(as(delete(u("current")), token(ananya))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE customer_id = ?",
            Integer.class, ananya))
            .as("a live credential for an account nobody can identify is the worst outcome")
            .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM address WHERE customer_id = ?",
            Integer.class, ananya)).isZero();
    }

    @Test
    @DisplayName("one customer cannot close another's account")
    void close_is_owned() throws Exception {
        mvc.perform(as(delete(u(ravi.toString())), token(ananya)))
            .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT status FROM customer WHERE id = ?",
            String.class, ravi)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("every profile endpoint needs a token")
    void secured() throws Exception {
        mvc.perform(get(u("current"))).andExpect(status().isUnauthorized());
        mvc.perform(delete(u("current"))).andExpect(status().isUnauthorized());
        mvc.perform(put(u("current") + "/password").param("new", "x").param("old", "y"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("an unknown base site is a 404")
    void unknown_base_site() throws Exception {
        mvc.perform(as(get("/occ/v2/NOPE/users/current"), token(ananya)))
            .andExpect(status().isNotFound());
    }
}
