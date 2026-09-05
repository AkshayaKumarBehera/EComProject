package com.fashion.commerce.it;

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
 * The address book on the OCC surface.
 *
 * <p>The first OCC endpoints touching personal data, so most of what is under
 * test here is who may read whose. An address book that returns somebody else's
 * addresses does not throw, log, or look wrong — it simply answers, which is why
 * the ownership cases outnumber the functional ones.
 */
@AutoConfigureMockMvc
class OccAddressIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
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

    /** A token that identifies a person, as the password grant produces. */
    private String customerToken(UUID customerId) {
        return accessTokens.issueForCustomer(customerId, Set.of("basic"));
    }

    /** A machine token — valid, scoped, and not a person. */
    private String clientToken() {
        String id = "addr-test-client";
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

    private String url(String userId, String suffix) {
        return "/occ/v2/IN-WEB/users/" + userId + "/addresses" + suffix;
    }

    private Map<String, Object> body(String first, String last, String line1, String town) {
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("firstName", first);
        address.put("lastName", last);
        address.put("line1", line1);
        address.put("line2", "Flat 3B");
        address.put("town", town);
        address.put("postalCode", "700016");
        address.put("phone", "9800000001");
        address.put("region", Map.of("name", "West Bengal"));
        return address;
    }

    private UUID seedAddress(UUID customerId, String line1) {
        return tx.execute(s -> accounts.addAddress(customerId, new AddressCommand(
            "Home", "Ananya Sen", "9800000001", line1, "Flat 3B", "Near the park",
            "Kolkata", "West Bengal", "700016"))).id();
    }

    // ---------------------------------------------------------- who may read

    @Test
    @DisplayName("a machine token cannot reach an address book")
    void client_token_is_refused() throws Exception {
        // client_credentials satisfies SCOPE_basic and is perfectly valid — it
        // simply identifies software, not a person. This is the case that makes
        // CurrentCustomer's allowlist necessary rather than tidy.
        mvc.perform(as(get(url("current", "")), clientToken()))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("no token at all is 401")
    void anonymous_is_refused() throws Exception {
        mvc.perform(get(url("current", "")))
            .andExpect(status().isUnauthorized())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("one customer cannot read another's addresses by id")
    void cannot_read_another_customers_book() throws Exception {
        seedAddress(ravi, "9 Ravi Road");

        // The whole point of the resolver. An id that parses is not permission.
        mvc.perform(as(get(url(ravi.toString(), "")), customerToken(ananya)))
            .andExpect(status().isForbidden())
            .andExpect(content().string(""));
    }

    @Test
    @DisplayName("'current' means the authenticated customer and nobody else")
    void current_resolves_to_the_caller() throws Exception {
        seedAddress(ananya, "12 Park Street");
        seedAddress(ravi, "9 Ravi Road");

        mvc.perform(as(get(url("current", "")), customerToken(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.addresses.length()").value(1))
            .andExpect(jsonPath("$.addresses[0].line1").value("12 Park Street"));
    }

    @Test
    @DisplayName("an explicit id matching the caller is allowed")
    void own_id_is_allowed() throws Exception {
        seedAddress(ananya, "12 Park Street");

        mvc.perform(as(get(url(ananya.toString(), "")), customerToken(ananya)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.addresses.length()").value(1));
    }

    @Test
    @DisplayName("'anonymous' has no address book")
    void anonymous_literal_is_refused() throws Exception {
        mvc.perform(as(get(url("anonymous", "")), customerToken(ananya)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("another customer's address id behaves like one that does not exist")
    void foreign_address_id_is_a_404() throws Exception {
        UUID ravisAddress = seedAddress(ravi, "9 Ravi Road");

        // Ananya is allowed to ask about her own book; the id simply is not in
        // it. Anything other than 404 confirms which ids are real.
        mvc.perform(as(get(url("current", "/" + ravisAddress)), customerToken(ananya)))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }

    // ----------------------------------------------------------- 3.1.1 create

    @Test
    @DisplayName("an address is created and returned in the OOTB shape")
    void create() throws Exception {
        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("Ananya", "Sen", "12 Park Street", "Kolkata"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.firstName").value("Ananya"))
            .andExpect(jsonPath("$.lastName").value("Sen"))
            .andExpect(jsonPath("$.line1").value("12 Park Street"))
            .andExpect(jsonPath("$.town").value("Kolkata"))
            .andExpect(jsonPath("$.region.name").value("West Bengal"))
            .andExpect(jsonPath("$.country.isocode").value("IN"))
            .andExpect(jsonPath("$.formattedAddress")
                .value(org.hamcrest.Matchers.containsString("Park Street")));
    }

    @Test
    @DisplayName("a multi-word surname survives the round trip")
    void name_round_trips() throws Exception {
        // Indian names do not divide reliably into two parts, so the split is on
        // the first space only and everything after it stays together.
        String created = mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                    body("Ananya", "Sen Gupta Roy", "12 Park Street", "Kolkata"))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertThat((String) com.jayway.jsonpath.JsonPath.read(created, "$.lastName"))
            .isEqualTo("Sen Gupta Roy");
    }

    @Test
    @DisplayName("an invalid PIN code is a 400, not a server fault")
    void create_rejects_bad_postcode() throws Exception {
        Map<String, Object> bad = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        bad.put("postalCode", "0123");

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(bad)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("defaultAddress on create makes it the default")
    void create_as_default() throws Exception {
        seedAddress(ananya, "12 Park Street");
        Map<String, Object> second = body("Ananya", "Sen", "5 Lake Road", "Kolkata");
        second.put("defaultAddress", true);

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(second)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.defaultAddress").value(true));
    }

    // ------------------------------------------------------------- 3.1.5 PUT

    @Test
    @DisplayName("PUT replaces: an omitted field is cleared")
    void put_replaces() throws Exception {
        UUID id = seedAddress(ananya, "12 Park Street");

        Map<String, Object> replacement = body("Ananya", "Sen", "5 Lake Road", "Kolkata");
        replacement.remove("line2");

        mvc.perform(as(put(url("current", "/" + id)), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(replacement)))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        // Destructive by design — the contract says absent attributes are reset,
        // and that is exactly why PATCH exists alongside it.
        mvc.perform(as(get(url("current", "/" + id)), customerToken(ananya)))
            .andExpect(jsonPath("$.line1").value("5 Lake Road"))
            .andExpect(jsonPath("$.line2").doesNotExist());
    }

    // ----------------------------------------------------------- 3.1.7 PATCH

    @Test
    @DisplayName("PATCH changes only what was sent")
    void patch_merges() throws Exception {
        UUID id = seedAddress(ananya, "12 Park Street");

        mvc.perform(as(patch(url("current", "/" + id)), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("line1", "5 Lake Road"))))
            .andExpect(status().isOk());

        // The difference from PUT, and the entire reason a client picks this verb.
        mvc.perform(as(get(url("current", "/" + id)), customerToken(ananya)))
            .andExpect(jsonPath("$.line1").value("5 Lake Road"))
            .andExpect(jsonPath("$.line2").value("Flat 3B"))
            .andExpect(jsonPath("$.town").value("Kolkata"))
            .andExpect(jsonPath("$.district").value("Near the park"));
    }

    @Test
    @DisplayName("PATCH on another customer's address is refused")
    void patch_is_owned() throws Exception {
        UUID ravisAddress = seedAddress(ravi, "9 Ravi Road");

        mvc.perform(as(patch(url("current", "/" + ravisAddress)), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("line1", "Hijacked"))))
            .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT line1 FROM address WHERE id = ?",
            String.class, ravisAddress)).isEqualTo("9 Ravi Road");
    }

    // ---------------------------------------------------------- 3.1.6 delete

    @Test
    @DisplayName("an address is deleted")
    void delete_address() throws Exception {
        UUID id = seedAddress(ananya, "12 Park Street");

        mvc.perform(as(delete(url("current", "/" + id)), customerToken(ananya)))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        mvc.perform(as(get(url("current", "")), customerToken(ananya)))
            .andExpect(jsonPath("$.addresses.length()").value(0));
    }

    @Test
    @DisplayName("deleting another customer's address does nothing to it")
    void delete_is_owned() throws Exception {
        UUID ravisAddress = seedAddress(ravi, "9 Ravi Road");

        mvc.perform(as(delete(url("current", "/" + ravisAddress)), customerToken(ananya)));

        assertThat(jdbc.queryForList("SELECT id FROM address WHERE id = ?", ravisAddress))
            .as("a delete that silently reached across accounts would be unrecoverable")
            .hasSize(1);
    }

    // ---------------------------------------------------- 3.1.3 verification

    @Test
    @DisplayName("a complete address is accepted")
    void verify_accepts() throws Exception {
        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("Ananya", "Sen", "12 Park Street", "Kolkata"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("ACCEPT"))
            .andExpect(jsonPath("$.errors.errors.length()").value(0));
    }

    @Test
    @DisplayName("missing fields are named individually")
    void verify_reports_each_missing_field() throws Exception {
        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("line1", "12 Park Street"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("REJECT"))
            // A client highlights the offending inputs, so one lumped message
            // would leave the customer hunting for what is wrong.
            .andExpect(jsonPath("$.errors.errors[*].subject")
                .value(org.hamcrest.Matchers.hasItems("town", "postalCode", "region")));
    }

    @Test
    @DisplayName("a malformed PIN code is rejected with a reason")
    void verify_rejects_bad_postcode() throws Exception {
        Map<String, Object> bad = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        bad.put("postalCode", "012345");

        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(bad)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("REJECT"))
            .andExpect(jsonPath("$.errors.errors[?(@.subject=='postalCode')].message")
                .value(org.hamcrest.Matchers.hasItem(
                    org.hamcrest.Matchers.containsString("six digits"))));
    }

    @Test
    @DisplayName("an undialable phone number is rejected")
    void verify_rejects_bad_phone() throws Exception {
        Map<String, Object> bad = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        bad.put("phone", "12345");

        // A courier cannot deliver without reaching someone.
        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(bad)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("REJECT"))
            .andExpect(jsonPath("$.errors.errors[?(@.subject=='phone')]").exists());
    }

    @Test
    @DisplayName("verification never invents a suggested address")
    void verify_suggests_nothing() throws Exception {
        Map<String, Object> bad = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        bad.put("postalCode", "999999");

        // There is no PIN database behind this. A corrected address offered
        // without one is a guess a customer would reasonably take as fact.
        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(bad)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.suggestedAddresses.length()").value(0));
    }

    @Test
    @DisplayName("verification saves nothing")
    void verify_is_read_only() throws Exception {
        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body("Ananya", "Sen", "12 Park Street", "Kolkata"))))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM address", Integer.class)).isZero();
    }

    // -------------------------------------------------------------- regions

    @Test
    @DisplayName("a region sent as an isocode is resolved to its state")
    void region_by_isocode() throws Exception {
        // The Spartacus region dropdown sends only this. Before the lookup
        // existed it was a 400, which made the endpoint unusable from the
        // stock storefront.
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("isocode", "IN-WB"));

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.region.name").value("West Bengal"))
            .andExpect(jsonPath("$.region.isocode").value("IN-WB"));
    }

    @Test
    @DisplayName("a bare state code works too")
    void region_by_bare_code() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("isocode", "wb"));

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.region.name").value("West Bengal"));
    }

    @Test
    @DisplayName("a renamed state is accepted under its old code")
    void region_alias() throws Exception {
        // Catalogues seeded from older vendor lists still send OD and TS.
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Bhubaneswar");
        address.put("region", Map.of("isocode", "OD"));
        address.put("postalCode", "751001");

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.region.name").value("Odisha"))
            .andExpect(jsonPath("$.region.isocode").value("IN-OR"));
    }

    @Test
    @DisplayName("a free-text state is normalised to its canonical spelling")
    void region_name_is_normalised() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Bhubaneswar");
        address.put("region", Map.of("name", "orissa"));
        address.put("postalCode", "751001");

        // The state decides CGST+SGST against IGST, so two spellings of one
        // place must not reach the tax calculation as two different places.
        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.region.name").value("Odisha"));
    }

    @Test
    @DisplayName("an unknown region code is refused rather than saved as nothing")
    void unknown_region_code_is_rejected() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("isocode", "IN-XX"));

        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM address", Integer.class))
            .as("an address with no state at all must not reach the table")
            .isZero();
    }

    @Test
    @DisplayName("a state that is not in the table is still saved as typed")
    void unrecognised_region_name_is_kept() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("name", "Bangar Republic"));

        // Refusing to save what a customer typed because a lookup table is
        // incomplete is the worse failure.
        mvc.perform(as(post(url("current", "")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.region.name").value("Bangar Republic"))
            .andExpect(jsonPath("$.region.isocode").doesNotExist());
    }

    @Test
    @DisplayName("verification accepts an address whose region is only a code")
    void verify_accepts_region_code() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("isocode", "IN-WB"));

        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("ACCEPT"));
    }

    @Test
    @DisplayName("verification rejects an unknown region code")
    void verify_rejects_unknown_region_code() throws Exception {
        Map<String, Object> address = body("Ananya", "Sen", "12 Park Street", "Kolkata");
        address.put("region", Map.of("isocode", "IN-XX"));

        mvc.perform(as(post(url("current", "/verification")), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(address)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("REJECT"))
            .andExpect(jsonPath("$.errors.errors[?(@.subject=='region')]").exists());
    }

    @Test
    @DisplayName("the region survives an edit-form round trip")
    void region_round_trips() throws Exception {
        // Read the address, send the whole thing back unchanged as a client's
        // edit form does. The state must still be there afterwards.
        UUID id = seedAddress(ananya, "12 Park Street");
        String read = mvc.perform(as(get(url("current", "/" + id)), customerToken(ananya)))
            .andReturn().getResponse().getContentAsString();

        mvc.perform(as(put(url("current", "/" + id)), customerToken(ananya))
                .contentType(MediaType.APPLICATION_JSON).content(read))
            .andExpect(status().isOk());

        mvc.perform(as(get(url("current", "/" + id)), customerToken(ananya)))
            .andExpect(jsonPath("$.region.name").value("West Bengal"))
            .andExpect(jsonPath("$.region.isocode").value("IN-WB"));
    }

    @Test
    @DisplayName("an unknown base site is a 404 with no body")
    void unknown_base_site() throws Exception {
        mvc.perform(as(get("/occ/v2/NOPE/users/current/addresses"), customerToken(ananya)))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
    }
}
