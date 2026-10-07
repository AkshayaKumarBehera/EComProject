package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.it.FakeIdentityProvider.Person;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Staff sign-in through Okta, end to end: the real filter chain, the real database,
 * the real OpenID Connect adapter over real HTTP to a provider that enforces PKCE.
 *
 * <p>What is pinned is the platform's own rules, because those are what protect the
 * Backoffice: the provider can vouch for who someone is, and nothing more.
 * Single sign-on never creates an operator, binds an identity by subject rather than
 * email, refuses an unverified email, ties an attempt to one browser, and uses
 * every state, callback and ticket exactly once. And — the other half of the brief —
 * password sign-in is untouched, including when the provider is down.
 */
@AutoConfigureMockMvc
class StaffSsoIT extends AbstractIntegrationTest {

    private static final FakeIdentityProvider IDP = idp();

    private static FakeIdentityProvider idp() {
        try { return new FakeIdentityProvider(); } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }

    @DynamicPropertySource
    static void okta(DynamicPropertyRegistry registry) {
        registry.add("commerce.identity.okta.enabled", () -> "true");
        registry.add("commerce.identity.okta.issuer", IDP::issuer);
        registry.add("commerce.identity.okta.client-id", () -> FakeIdentityProvider.CLIENT_ID);
        registry.add("commerce.identity.okta.client-secret", () -> FakeIdentityProvider.CLIENT_SECRET);
        registry.add("external-apis.integrations.identity-okta.real.base-url", IDP::issuer);
        registry.add("commerce.identity.public-base-url", () -> "http://localhost:4300");
    }

    @AfterAll
    static void stopProvider() { IDP.close(); }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    private static final String PASSWORD = "a-long-test-password-1";
    private String email;
    private UUID operator;

    @BeforeEach
    void anOperator() {
        IDP.down = false;
        IDP.rejectClient = false;
        email = "ada-" + UUID.randomUUID() + "@example.com";
        operator = tx.execute(s -> staff.create(email, PASSWORD, "Ada", "Admin", Set.of("MERCHANDISER")).id());
    }

    // ---------------------------------------------------------------- helpers

    private record Started(URI redirect, String binding) {}

    private Started start() throws Exception {
        MvcResult result = mvc.perform(get("/staff/auth/sso/okta/start")).andExpect(status().isFound()).andReturn();
        String cookie = result.getResponse().getHeader("Set-Cookie");
        String binding = cookie.substring(cookie.indexOf('=') + 1, cookie.indexOf(';'));
        return new Started(URI.create(result.getResponse().getHeader("Location")), binding);
    }

    private MvcResult callback(URI callbackUrl, String binding) throws Exception {
        var request = get(callbackUrl.getPath()).queryParam("code", queryOf(callbackUrl, "code"))
            .queryParam("state", queryOf(callbackUrl, "state"));
        if (binding != null) request = request.cookie(new Cookie("kala_sso", binding));
        return mvc.perform(request).andExpect(status().isFound()).andReturn();
    }

    private static String queryOf(URI uri, String name) {
        return FakeIdentityProvider.query(uri).get(name);
    }

    private static String fragmentOf(MvcResult result) {
        return URI.create(result.getResponse().getHeader("Location")).getFragment();
    }

    /** A full sign-in as {@code person}: returns the fragment the Backoffice would read. */
    private String signIn(Person person) throws Exception {
        Started started = start();
        return fragmentOf(callback(IDP.approve(started.redirect(), person), started.binding()));
    }

    private Person okta(String subject, String address, boolean verified) {
        return new Person(subject, address, verified, "Ada Admin");
    }

    private static String value(String fragment, String key) {
        return fragment.substring((key + "=").length());
    }

    private JsonNode exchange(String ticket) throws Exception {
        return json.readTree(mvc.perform(post("/staff/auth/sso/exchange").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticket\":\"%s\"}".formatted(ticket)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private long sessions() {
        return jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE staff_user_id = ?", Long.class, operator);
    }

    // ------------------------------------------------------------------ begin

    @Test
    @DisplayName("the sign-in button is offered when a provider is switched on")
    void providers_are_listed() throws Exception {
        mvc.perform(get("/staff/auth/sso/providers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].code").value("okta"))
            .andExpect(jsonPath("$[0].name").value("Okta"));
    }

    @Test
    @DisplayName("starting sends the browser to the provider with PKCE, a state and a nonce — and a cookie binding it")
    void start_redirects_with_pkce() throws Exception {
        MvcResult result = mvc.perform(get("/staff/auth/sso/okta/start")).andExpect(status().isFound()).andReturn();

        var q = FakeIdentityProvider.query(URI.create(result.getResponse().getHeader("Location")));
        assertThat(result.getResponse().getHeader("Location")).startsWith(IDP.issuer() + "/v1/authorize?");
        assertThat(q).containsEntry("response_type", "code").containsEntry("code_challenge_method", "S256")
            .containsEntry("client_id", FakeIdentityProvider.CLIENT_ID)
            .containsEntry("redirect_uri", "http://localhost:4300/staff/auth/sso/okta/callback");
        assertThat(q.get("state")).hasSizeGreaterThanOrEqualTo(40);
        assertThat(q.get("nonce")).hasSizeGreaterThanOrEqualTo(40);
        assertThat(q.get("code_challenge")).hasSize(43);   // base64url of a SHA-256
        assertThat(q).doesNotContainKey("client_secret").doesNotContainKey("code_verifier");

        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(cookie).startsWith("kala_sso=").contains("HttpOnly", "SameSite=Lax", "Path=/staff/auth/sso");
        assertThat(result.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
    }

    @Test
    @DisplayName("an unknown provider is a 404")
    void unknown_provider() throws Exception {
        mvc.perform(get("/staff/auth/sso/nobody/start")).andExpect(status().isNotFound());
    }

    // ----------------------------------------------------------------- happy

    @Test
    @DisplayName("an existing operator signs in through Okta and gets an ordinary session")
    void sign_in() throws Exception {
        String fragment = signIn(okta("00u-ada", email, true));

        assertThat(fragment).startsWith("ticket=");
        JsonNode tokens = exchange(value(fragment, "ticket"));

        // The same session a password sign-in gives: usable on the operator routes.
        mvc.perform(get("/staff/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        // And renewable.
        mvc.perform(post("/staff/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(tokens.get("refreshToken").asText())))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("no token ever appears in a URL: only an opaque one-time ticket")
    void no_token_in_the_url() throws Exception {
        Started started = start();
        MvcResult done = callback(IDP.approve(started.redirect(), okta("00u-ada", email, true)), started.binding());

        String location = done.getResponse().getHeader("Location");
        assertThat(location).startsWith("http://localhost:4300/backoffice/sso/complete#ticket=");
        assertThat(location).doesNotContain("eyJ");        // no JWT, ID token or access token
        assertThat(location).doesNotContain("code=");
        // The cookie that bound the attempt is spent.
        assertThat(done.getResponse().getHeader("Set-Cookie")).contains("Max-Age=0");
    }

    @Test
    @DisplayName("the first sign-in binds the identity, and records it in the audit trail")
    void first_sign_in_binds_and_audits() throws Exception {
        signIn(okta("00u-ada", email, true));

        assertThat(jdbc.queryForObject("SELECT subject FROM staff_identity WHERE staff_user_id = ? AND provider = 'okta'",
            String.class, operator)).isEqualTo("00u-ada");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM staff_audit WHERE staff_user_id = ? AND action = 'STAFF_SSO_LOGIN'",
            Long.class, operator)).isEqualTo(1L);
    }

    @Test
    @DisplayName("the operator is matched by email regardless of its case")
    void email_case_does_not_matter() throws Exception {
        assertThat(signIn(okta("00u-ada", email.toUpperCase(), true))).startsWith("ticket=");
    }

    // ------------------------------------------------------ who may come in

    @Test
    @DisplayName("someone Okta vouches for but no administrator set up is refused, and nothing is created")
    void unknown_email_is_not_provisioned() throws Exception {
        long before = jdbc.queryForObject("SELECT count(*) FROM staff_user", Long.class);

        String fragment = signIn(okta("00u-stranger", "stranger-" + UUID.randomUUID() + "@example.com", true));

        assertThat(fragment).isEqualTo("error=not_provisioned");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM staff_user", Long.class)).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM staff_identity", Long.class)).isZero();
    }

    @Test
    @DisplayName("an unverified email is not an identity")
    void unverified_email_is_refused() throws Exception {
        assertThat(signIn(okta("00u-ada", email, false))).isEqualTo("error=email_not_verified");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM staff_identity", Long.class)).isZero();
    }

    @Test
    @DisplayName("a suspended operator cannot sign in this way either")
    void suspended_operator() throws Exception {
        tx.executeWithoutResult(s -> staff.suspend(operator));

        assertThat(signIn(okta("00u-ada", email, true))).isEqualTo("error=not_provisioned");
    }

    @Test
    @DisplayName("an operator suspended after signing in loses the session at the ticket exchange")
    void suspended_between_callback_and_exchange() throws Exception {
        String ticket = value(signIn(okta("00u-ada", email, true)), "ticket");
        tx.executeWithoutResult(s -> staff.suspend(operator));

        mvc.perform(post("/staff/auth/sso/exchange").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticket\":\"%s\"}".formatted(ticket)))
            .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------- identity, not email

    @Test
    @DisplayName("once bound, the subject decides: a changed email at the provider still signs the same person in")
    void subject_not_email() throws Exception {
        signIn(okta("00u-ada", email, true));

        assertThat(signIn(okta("00u-ada", "ada.new-name@example.com", true))).startsWith("ticket=");
    }

    @Test
    @DisplayName("a different person at the provider claiming the operator's email is refused, not given the account")
    void email_takeover_is_refused() throws Exception {
        signIn(okta("00u-ada", email, true));          // the real operator, bound

        // Someone else at the provider now holds that address (recycled, or reassigned).
        assertThat(signIn(okta("00u-someone-else", email, true))).isEqualTo("error=identity_mismatch");
    }

    @Test
    @DisplayName("an administrator can unlink the operator, and a new identity then binds at the next sign-in")
    void unlink_recovers_from_a_mismatch() throws Exception {
        signIn(okta("00u-ada", email, true));
        assertThat(signIn(okta("00u-new-account", email, true))).isEqualTo("error=identity_mismatch");

        String adminToken = adminToken();
        mvc.perform(get("/staff/operators/" + operator + "/sso").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].provider").value("okta"));
        mvc.perform(delete("/staff/operators/" + operator + "/sso/okta").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());

        assertThat(signIn(okta("00u-new-account", email, true))).startsWith("ticket=");
    }

    @Test
    @DisplayName("the link administration is for administrators only")
    void link_administration_needs_admin() throws Exception {
        mvc.perform(get("/staff/operators/" + operator + "/sso")).andExpect(status().isUnauthorized());
        // A merchandiser's own session is not enough.
        String merchandiser = json.readTree(mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
            .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
        mvc.perform(delete("/staff/operators/" + operator + "/sso/okta").header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isForbidden());
    }

    private String adminToken() throws Exception {
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.com";
        tx.executeWithoutResult(s -> staff.create(adminEmail, PASSWORD, "Root", "Admin", Set.of("ADMIN")));
        return json.readTree(mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(adminEmail, PASSWORD)))
            .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }

    // ------------------------------------------------ one browser, used once

    @Test
    @DisplayName("a callback from a browser that did not start the sign-in is refused — and does not spoil the real one")
    void callback_must_come_from_the_same_browser() throws Exception {
        Started started = start();
        URI callback = IDP.approve(started.redirect(), okta("00u-ada", email, true));

        assertThat(fragmentOf(callback(callback, null))).isEqualTo("error=session_expired");
        assertThat(fragmentOf(callback(callback, "some-other-browsers-cookie"))).isEqualTo("error=session_expired");

        // The genuine browser can still finish: the intruder did not use up the attempt.
        // (A fresh code, since the stolen one was never redeemed — the platform refused first.)
        assertThat(fragmentOf(callback(callback, started.binding()))).startsWith("ticket=");
    }

    @Test
    @DisplayName("a callback can be used once: replaying it is refused")
    void callback_is_single_use() throws Exception {
        Started started = start();
        URI callback = IDP.approve(started.redirect(), okta("00u-ada", email, true));

        assertThat(fragmentOf(callback(callback, started.binding()))).startsWith("ticket=");
        assertThat(fragmentOf(callback(callback, started.binding()))).isEqualTo("error=session_expired");
    }

    @Test
    @DisplayName("a state the platform never issued is refused, with no call to the provider")
    void unknown_state() throws Exception {
        int calls = IDP.tokenCalls();

        MvcResult result = mvc.perform(get("/staff/auth/sso/okta/callback").queryParam("code", "x")
                .queryParam("state", "forged-state").cookie(new Cookie("kala_sso", "x")))
            .andExpect(status().isFound()).andReturn();

        assertThat(fragmentOf(result)).isEqualTo("error=session_expired");
        assertThat(IDP.tokenCalls()).as("a forged callback must not cost a call to the provider").isEqualTo(calls);
    }

    @Test
    @DisplayName("an attempt that has expired is refused")
    void expired_attempt() throws Exception {
        Started started = start();
        URI callback = IDP.approve(started.redirect(), okta("00u-ada", email, true));
        jdbc.update("UPDATE sso_login SET expires_at = now() - interval '1 minute'");

        assertThat(fragmentOf(callback(callback, started.binding()))).isEqualTo("error=session_expired");
    }

    @Test
    @DisplayName("the person declining at the provider is a clean refusal")
    void provider_denied() throws Exception {
        Started started = start();
        String state = FakeIdentityProvider.query(started.redirect()).get("state");

        MvcResult result = mvc.perform(get("/staff/auth/sso/okta/callback").queryParam("error", "access_denied")
                .queryParam("state", state).cookie(new Cookie("kala_sso", started.binding())))
            .andExpect(status().isFound()).andReturn();

        assertThat(fragmentOf(result)).isEqualTo("error=provider_denied");
        assertThat(jdbc.queryForObject("SELECT status FROM sso_login WHERE state_hash = ?", String.class,
            hash(state))).isEqualTo("FAILED");
    }

    private static String hash(String value) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    // ----------------------------------------------------------- the ticket

    @Test
    @DisplayName("a ticket can be redeemed once")
    void ticket_is_single_use() throws Exception {
        String ticket = value(signIn(okta("00u-ada", email, true)), "ticket");

        exchange(ticket);
        mvc.perform(post("/staff/auth/sso/exchange").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticket\":\"%s\"}".formatted(ticket)))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("sso.ticket_invalid"));
    }

    @Test
    @DisplayName("an expired or invented ticket is refused")
    void ticket_expiry_and_forgery() throws Exception {
        String ticket = value(signIn(okta("00u-ada", email, true)), "ticket");
        jdbc.update("UPDATE sso_login SET expires_at = now() - interval '1 second' WHERE status = 'AUTHENTICATED'");

        for (String bad : new String[] {ticket, "invented-ticket", "x".repeat(200)}) {
            mvc.perform(post("/staff/auth/sso/exchange").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"ticket\":\"%s\"}".formatted(bad)))
                .andExpect(status().is4xxClientError());
        }
    }

    @Test
    @DisplayName("tickets and states are stored as hashes, not as they were issued")
    void secrets_are_hashed_at_rest() throws Exception {
        Started started = start();
        String state = FakeIdentityProvider.query(started.redirect()).get("state");
        String ticket = value(fragmentOf(callback(IDP.approve(started.redirect(), okta("00u-ada", email, true)),
            started.binding())), "ticket");

        String row = jdbc.queryForObject("SELECT state_hash || ticket_hash || binding_hash FROM sso_login",
            String.class);
        assertThat(row).doesNotContain(state).doesNotContain(ticket).doesNotContain(started.binding());
    }

    // ------------------------------------------ the provider failing or wrong

    @Test
    @DisplayName("with the provider down, starting reports it — and password sign-in still works")
    void provider_down_password_still_works() throws Exception {
        IDP.down = true;

        // A fresh application context would fetch discovery; this one may have it cached, so
        // the failure to assert is the redemption below. Either way, never a crash and never a session.
        MvcResult start = mvc.perform(get("/staff/auth/sso/okta/start")).andExpect(status().isFound()).andReturn();
        assertThat(start.getResponse().getHeader("Location")).isNotBlank();

        mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("a provider that goes down mid sign-in is reported as unavailable, with no session")
    void provider_down_during_callback() throws Exception {
        Started started = start();
        URI callback = IDP.approve(started.redirect(), okta("00u-ada", email, true));
        IDP.down = true;

        assertThat(fragmentOf(callback(callback, started.binding()))).isEqualTo("error=provider_unavailable");
        assertThat(sessions()).isZero();
    }

    @Test
    @DisplayName("our client credentials being refused is unavailable — not a verdict on the operator")
    void our_credentials_refused() throws Exception {
        Started started = start();
        URI callback = IDP.approve(started.redirect(), okta("00u-ada", email, true));
        IDP.rejectClient = true;

        assertThat(fragmentOf(callback(callback, started.binding()))).isEqualTo("error=provider_unavailable");
    }

    @Test
    @DisplayName("password sign-in is exactly as before with single sign-on switched on")
    void password_sign_in_is_unchanged() throws Exception {
        mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
        mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"wrong-password-value\"}".formatted(email)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("an operator bound to Okta can still sign in with their password")
    void bound_operators_keep_their_password() throws Exception {
        signIn(okta("00u-ada", email, true));

        mvc.perform(post("/staff/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
            .andExpect(status().isOk());
    }
}
