package com.fashion.commerce.it;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Back-office identity, and its separation from shoppers.
 *
 * <p>Both principals are signed by the same key, so the property that matters is
 * that their tokens are not interchangeable. A staff token acting as a customer
 * or — far worse — a customer token satisfying a role check would each be
 * invisible in normal use.
 */
@AutoConfigureMockMvc
class StaffIdentityIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired RegistrationService registration;
    @Autowired AuthenticationService customers;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.core.env.Environment environment;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
    }

    private AuthTokens operator(String email, String... roles) {
        tx.executeWithoutResult(s ->
            staff.create(email, PASSWORD, "Test", "Operator", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD));
    }

    private AuthTokens shopper() {
        tx.executeWithoutResult(s -> registration.requestRegistrationOtp("9800000001"));
        String otp = jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested' ORDER BY created_at DESC LIMIT 1
            """, String.class);
        return tx.execute(s -> registration.register("9800000001", otp,
            "ananya@example.com", "Ananya", "Sen", storeId));
    }

    // ---------------------------------------------------------------- sign-in

    @Test
    @DisplayName("an operator signs in with a password and gets their roles")
    void login_issues_a_staff_token() throws Exception {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);

        assertThat(tokens.accessToken()).isNotBlank();
        mvc.perform(get("/staff/me").header("Authorization", "Bearer " + tokens.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("merch@example.com"))
            .andExpect(jsonPath("$.roles[0]").value("MERCHANDISER"));
    }

    @Test
    @DisplayName("a wrong password and an unknown account fail identically")
    void failures_do_not_enumerate() {
        operator("merch@example.com", StaffRoles.MERCHANDISER);

        // Distinguishing these turns the endpoint into a way to learn who works
        // here, which is the first step of a targeted phishing campaign.
        assertThatThrownBy(() -> tx.execute(s -> staff.login("merch@example.com", "wrong")))
            .isInstanceOf(BusinessException.class).hasMessageContaining("Sign-in failed");
        assertThatThrownBy(() -> tx.execute(s -> staff.login("nobody@example.com", PASSWORD)))
            .isInstanceOf(BusinessException.class).hasMessageContaining("Sign-in failed");
    }

    @Test
    @DisplayName("repeated wrong passwords lock an operator's account out, scoped to that account alone")
    void repeated_failures_lock_out() {
        operator("merch2@example.com", StaffRoles.MERCHANDISER);
        operator("merch3@example.com", StaffRoles.MERCHANDISER);

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> tx.execute(s -> staff.login("merch2@example.com", "wrong")))
                .isInstanceOf(BusinessException.class);
        }

        // Refused before the password is even checked now — the correct
        // password no longer matters until the window passes.
        assertThatThrownBy(() -> tx.execute(s -> staff.login("merch2@example.com", PASSWORD)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Too many failed sign-in attempts");

        // A different operator is unaffected by merch2's lockout.
        assertThat(tx.execute(s -> staff.login("merch3@example.com", PASSWORD)).accessToken())
            .isNotBlank();
    }

    @Test
    @DisplayName("a suspended operator cannot sign in")
    void suspended_cannot_sign_in() {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);
        tx.executeWithoutResult(s -> staff.suspend(tokens.customerId()));

        assertThatThrownBy(() -> tx.execute(s -> staff.login("merch@example.com", PASSWORD)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("suspending ends the sessions already open")
    void suspending_ends_open_sessions() {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);
        tx.executeWithoutResult(s -> staff.suspend(tokens.customerId()));

        // Otherwise a dismissal takes effect whenever the access token happens to
        // expire, which is not what "revoked" means to the person doing it.
        assertThatThrownBy(() -> tx.execute(s -> staff.refresh(tokens.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("changing roles ends the sessions so the change takes effect now")
    void role_change_ends_sessions() {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);
        tx.executeWithoutResult(s ->
            staff.setRoles(tokens.customerId(), Set.of(StaffRoles.CUSTOMER_SERVICE)));

        // The issued token still carries MERCHANDISER until it expires; ending
        // the session is what stops a removed permission lingering.
        assertThatThrownBy(() -> tx.execute(s -> staff.refresh(tokens.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an operator with no roles cannot be created")
    void roles_are_required() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            staff.create("nobody@example.com", PASSWORD, "No", "Roles", Set.of())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a short password is refused")
    void weak_password_is_refused() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            staff.create("weak@example.com", "short", "Weak", "Password",
                Set.of(StaffRoles.MERCHANDISER))))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("the password is never stored in plaintext")
    void password_is_hashed() {
        operator("merch@example.com", StaffRoles.MERCHANDISER);

        String hash = jdbc.queryForObject(
            "SELECT password_hash FROM staff_user WHERE email = 'merch@example.com'", String.class);
        assertThat(hash).isNotEqualTo(PASSWORD).doesNotContain(PASSWORD).startsWith("$2");
    }

    // ------------------------------------------------- the two must not cross

    @Test
    @DisplayName("a shopper's token satisfies no role check")
    void customer_token_is_not_staff() throws Exception {
        AuthTokens customer = shopper();

        // Signed by the same key and perfectly valid — it simply carries no roles
        // and is not a staff principal, so every guarded route refuses it. That
        // is a 403, not a 401: the caller is authenticated, just not as staff.
        mvc.perform(get("/staff/me")
                .header("Authorization", "Bearer " + customer.accessToken()))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/v1/catalog/products/X/publish")
                .header("Authorization", "Bearer " + customer.accessToken())
                .contentType(MediaType.APPLICATION_JSON).content("{\"storeCode\":\"IN-WEB\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an operator's token is not read as a shopper")
    void staff_token_is_not_a_customer() throws Exception {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);

        // Without the typ claim this would resolve as a shopper whose id happens
        // to be the operator's, and every ownership check downstream would then
        // be comparing the wrong thing.
        mvc.perform(get("/account/profile")
                .header("Authorization", "Bearer " + tokens.accessToken()))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a shopper's refresh token cannot become a staff session")
    void customer_refresh_is_refused_by_staff() {
        AuthTokens customer = shopper();

        assertThatThrownBy(() -> tx.execute(s -> staff.refresh(customer.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an operator's refresh token cannot become a shopper session")
    void staff_refresh_is_refused_by_customers() {
        AuthTokens tokens = operator("merch@example.com", StaffRoles.MERCHANDISER);

        assertThatThrownBy(() -> tx.execute(s -> customers.refresh(tokens.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("staff sessions rotate and detect replay like shopper sessions do")
    void staff_sessions_rotate() {
        AuthTokens first = operator("merch@example.com", StaffRoles.MERCHANDISER);
        AuthTokens second = tx.execute(s -> staff.refresh(first.refreshToken()));

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());

        // Replaying the rotated token revokes the family — the same machinery,
        // not a second copy of it.
        assertThatThrownBy(() -> tx.execute(s -> staff.refresh(first.refreshToken())))
            .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> tx.execute(s -> staff.refresh(second.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    // ------------------------------------------------------------------ roles

    @Test
    @DisplayName("only an administrator can create operators")
    void operator_management_is_admin_only() throws Exception {
        AuthTokens merch = operator("merch@example.com", StaffRoles.MERCHANDISER);
        String body = json.writeValueAsString(java.util.Map.of(
            "email", "new@example.com", "password", PASSWORD,
            "firstName", "New", "roles", Set.of(StaffRoles.MERCHANDISER)));

        mvc.perform(post("/staff/operators")
                .header("Authorization", "Bearer " + merch.accessToken())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());

        AuthTokens admin = operator("admin@example.com", StaffRoles.ADMIN);
        mvc.perform(post("/staff/operators")
                .header("Authorization", "Bearer " + admin.accessToken())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an unauthenticated call is challenged, not merely refused")
    void anonymous_is_challenged() throws Exception {
        mvc.perform(get("/staff/me"))
            .andExpect(status().isUnauthorized())
            // Asserting the header rather than just the status: a 401 can also
            // come from application code, and then this test would pass while
            // the filter chain was wide open.
            .andExpect(header().exists("WWW-Authenticate"));
    }

    @Test
    @DisplayName("an operator creating another is named in the audit trail")
    void creation_names_the_actor() throws Exception {
        AuthTokens admin = operator("admin@example.com", StaffRoles.ADMIN);
        String body = json.writeValueAsString(java.util.Map.of(
            "email", "new@example.com", "password", PASSWORD,
            "firstName", "New", "roles", Set.of(StaffRoles.MERCHANDISER)));

        mvc.perform(post("/staff/operators")
                .header("Authorization", "Bearer " + admin.accessToken())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForList("""
            SELECT staff_email FROM staff_audit
             WHERE action = 'STAFF_CREATED' AND entity_id <> ?
            """, admin.customerId().toString()))
            .extracting(row -> row.get("staff_email"))
            .contains("admin@example.com");
    }

    @Test
    @DisplayName("a creation with no signed-in operator is attributed to the system, not lost")
    void unattributed_creation_is_still_audited() {
        operator("merch@example.com", StaffRoles.MERCHANDISER);

        // The bootstrap administrator is created exactly this way. Recording
        // nothing would leave the most powerful account in the system with no
        // creation record at all.
        assertThat(jdbc.queryForList("""
            SELECT staff_email FROM staff_audit WHERE action = 'STAFF_CREATED'
            """)).extracting(row -> row.get("staff_email")).contains("system");
    }

    @Test
    @DisplayName("a roles claim on a shopper's token grants nothing")
    void roles_are_only_honoured_on_staff_tokens() throws Exception {
        // Forged the way a future change would produce it by accident: loyalty
        // tiers are an obvious thing to put in a `roles` claim on a customer
        // token, and the day someone does, this must not become an authorization
        // bypass. Signed with the real key, so it is a genuinely valid token —
        // only its principal type says it is not staff.
        String secret = environment.getRequiredProperty("commerce.user.jwt-secret");
        var claims = new com.nimbusds.jwt.JWTClaimsSet.Builder()
            .subject(UUID.randomUUID().toString())
            .claim("typ", "customer")
            .claim("roles", List.of(StaffRoles.ADMIN, StaffRoles.MERCHANDISER))
            .issueTime(new java.util.Date())
            .expirationTime(new java.util.Date(System.currentTimeMillis() + 600_000))
            .build();
        var jwt = new com.nimbusds.jwt.SignedJWT(
            new com.nimbusds.jose.JWSHeader(com.nimbusds.jose.JWSAlgorithm.HS256), claims);
        jwt.sign(new com.nimbusds.jose.crypto.MACSigner(
            secret.getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/publish")
                .header("Authorization", "Bearer " + jwt.serialize())
                .contentType(MediaType.APPLICATION_JSON).content("{\"storeCode\":\"IN-WEB\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/staff/operators"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a shopper's token cannot reach routes open to every operator")
    void any_operator_routes_refuse_a_shopper_token() throws Exception {
        // The dashboard and /staff/me need no particular role, only a staff
        // principal. A customer token is signed with the same key and is just as
        // "authenticated", so being signed in must not be enough on its own.
        String secret = environment.getRequiredProperty("commerce.user.jwt-secret");
        var claims = new com.nimbusds.jwt.JWTClaimsSet.Builder()
            .subject(UUID.randomUUID().toString())
            .claim("typ", "customer")
            .issueTime(new java.util.Date())
            .expirationTime(new java.util.Date(System.currentTimeMillis() + 600_000))
            .build();
        var jwt = new com.nimbusds.jwt.SignedJWT(
            new com.nimbusds.jose.JWSHeader(com.nimbusds.jose.JWSAlgorithm.HS256), claims);
        jwt.sign(new com.nimbusds.jose.crypto.MACSigner(
            secret.getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        mvc.perform(get("/admin/v1/dashboard").header("Authorization", "Bearer " + jwt.serialize()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/admin/v1/environment").header("Authorization", "Bearer " + jwt.serialize()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/staff/me").header("Authorization", "Bearer " + jwt.serialize()))
            .andExpect(status().isForbidden());
    }
}
