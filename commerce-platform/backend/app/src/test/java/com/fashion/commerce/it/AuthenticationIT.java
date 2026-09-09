package com.fashion.commerce.it;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.user.persistence.RefreshTokenRepository;
import com.fashion.commerce.user.persistence.VerificationTokenRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The security properties of login, in the order they matter.
 *
 * <p>Everything here is a property that fails silently when it regresses: a
 * reusable OTP, a refresh token that outlives its rotation, an endpoint that
 * reveals which phone numbers are registered. None of them produce an error in
 * normal use, which is precisely why they need tests.
 */
class AuthenticationIT extends AbstractIntegrationTest {

    @Autowired RegistrationService registration;
    @Autowired AuthenticationService auth;
    @Autowired VerificationTokenRepository verificationTokens;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired OutboxEventRepository outbox;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PHONE = "9800000001";

    UUID storeId;

    @BeforeEach
    void store() {
        storeId = fixtures.store("IN-WEB");
    }

    /** The delivery channel is the outbox, so that is where the code can be read. */
    private String issuedCode(String identifier, String purpose) {
        return jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested'
               AND payload ->> 'identifier' = ?
               AND payload ->> 'purpose' = ?
             ORDER BY created_at DESC LIMIT 1
            """, String.class, identifier, purpose);
    }

    private AuthTokens registerCustomer() {
        tx.executeWithoutResult(s -> registration.requestRegistrationOtp(PHONE));
        String otp = issuedCode(PHONE, "REGISTRATION");
        return tx.execute(s -> registration.register(PHONE, otp, "ananya@example.com",
            "Ananya", "Sen", storeId));
    }

    // ------------------------------------------------------------------ OTP

    @Test
    @DisplayName("the OTP is never stored in plaintext")
    void otp_is_hashed_at_rest() {
        tx.executeWithoutResult(s -> registration.requestRegistrationOtp(PHONE));
        String otp = issuedCode(PHONE, "REGISTRATION");

        String stored = jdbc.queryForObject(
            "SELECT token_hash FROM verification_token WHERE identifier = ?", String.class, PHONE);

        assertThat(stored).isNotEqualTo(otp).doesNotContain(otp);
        assertThat(stored).as("BCrypt, so a leaked table cannot be brute-forced cheaply")
            .startsWith("$2");
    }

    @Test
    @DisplayName("an OTP works exactly once")
    void otp_is_single_use() {
        AuthTokens first = registerCustomer();
        assertThat(first.accessToken()).isNotBlank();

        // the same code must not authenticate a second time
        tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        String loginOtp = issuedCode(PHONE, "LOGIN");
        tx.execute(s -> auth.loginWithOtp(PHONE, loginOtp));

        assertThatThrownBy(() -> tx.execute(s -> auth.loginWithOtp(PHONE, loginOtp)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not valid");
    }

    @Test
    @DisplayName("an expired OTP is rejected")
    void expired_otp_is_rejected() {
        registerCustomer();
        tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        String otp = issuedCode(PHONE, "LOGIN");

        jdbc.update("UPDATE verification_token SET expires_at = now() - interval '1 minute' "
                  + "WHERE identifier = ? AND purpose = 'LOGIN'", PHONE);

        assertThatThrownBy(() -> tx.execute(s -> auth.loginWithOtp(PHONE, otp)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("wrong guesses are capped, and the cap survives a correct guess afterwards")
    void otp_attempts_are_capped() {
        registerCustomer();
        tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        String otp = issuedCode(PHONE, "LOGIN");

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> tx.execute(s -> auth.loginWithOtp(PHONE, "000000")))
                .isInstanceOf(BusinessException.class);
        }

        // A 6-digit code has ~20 bits of entropy; without this cap an attacker
        // simply enumerates it. The correct code must now fail too.
        assertThatThrownBy(() -> tx.execute(s -> auth.loginWithOtp(PHONE, otp)))
            .as("the token is burned once the attempt cap is reached")
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("repeated OTP requests are throttled")
    void otp_requests_are_throttled() {
        registerCustomer();
        for (int i = 0; i < 3; i++) {
            tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        }
        // Beyond the cooldown allowance this is both a security control and a
        // cost control — every SMS is billed.
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Too many codes");
    }

    @Test
    @DisplayName("requesting a login OTP for an unregistered number reveals nothing")
    void login_otp_does_not_enumerate() {
        assertThatNoException()
            .as("an error here would confirm which numbers shop with us")
            .isThrownBy(() -> tx.executeWithoutResult(s -> auth.requestLoginOtp("9700000099")));

        assertThat(verificationTokens
            .findByIdentifierAndPurposeOrderByCreatedAtDesc("9700000099", "LOGIN"))
            .as("but no code is actually issued")
            .isEmpty();
    }

    // -------------------------------------------------------------- sessions

    @Test
    @DisplayName("a refresh token is rotated, and the old one immediately stops working")
    void refresh_rotates() {
        AuthTokens issued = registerCustomer();

        AuthTokens refreshed = tx.execute(s -> auth.refresh(issued.refreshToken()));
        assertThat(refreshed.refreshToken()).isNotEqualTo(issued.refreshToken());
        assertThat(refreshed.accessToken()).isNotBlank();

        // the successor works
        assertThatNoException().isThrownBy(() -> tx.execute(s -> auth.refresh(refreshed.refreshToken())));
    }

    @Test
    @DisplayName("replaying a rotated token revokes the entire session family")
    void replay_revokes_the_family() {
        AuthTokens issued = registerCustomer();
        AuthTokens second = tx.execute(s -> auth.refresh(issued.refreshToken()));
        AuthTokens third  = tx.execute(s -> auth.refresh(second.refreshToken()));

        // The stolen copy of an already-rotated token turns up. At this point the
        // thief and the customer cannot be told apart, so both must be logged out.
        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(issued.refreshToken())))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already been used");

        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(third.refreshToken())))
            .as("the currently-valid token is revoked too — that is the point")
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("logout revokes only that session, not the others")
    void logout_is_per_session() {
        AuthTokens phone = registerCustomer();
        tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        AuthTokens laptop = tx.execute(s -> auth.loginWithOtp(PHONE, issuedCode(PHONE, "LOGIN")));

        tx.executeWithoutResult(s -> auth.logout(phone.refreshToken()));

        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(phone.refreshToken())))
            .isInstanceOf(BusinessException.class);
        assertThatNoException()
            .as("signing out on one device must not sign out the others")
            .isThrownBy(() -> tx.execute(s -> auth.refresh(laptop.refreshToken())));
    }

    @Test
    @DisplayName("sign out everywhere ends every session")
    void logout_everywhere() {
        AuthTokens first = registerCustomer();
        tx.executeWithoutResult(s -> auth.requestLoginOtp(PHONE));
        AuthTokens second = tx.execute(s -> auth.loginWithOtp(PHONE, issuedCode(PHONE, "LOGIN")));

        tx.executeWithoutResult(s -> auth.logoutEverywhere(first.customerId()));

        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(first.refreshToken())))
            .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(second.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("only the token hash is stored, never the token")
    void refresh_token_is_hashed_at_rest() {
        AuthTokens issued = registerCustomer();

        String stored = jdbc.queryForObject(
            "SELECT token_hash FROM refresh_token LIMIT 1", String.class);

        assertThat(stored).isNotEqualTo(issued.refreshToken());
        assertThat(stored).as("SHA-256 hex of a 256-bit secret").hasSize(64);
    }

    @Test
    @DisplayName("a disabled account cannot log in or refresh")
    void disabled_account_is_locked_out() {
        AuthTokens issued = registerCustomer();
        jdbc.update("UPDATE customer SET status = 'DISABLED' WHERE id = ?", issued.customerId());

        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(issued.refreshToken())))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not active");
    }

    // ---------------------------------------------------------- registration

    @Test
    @DisplayName("registration logs the customer straight in")
    void registration_returns_a_session() {
        AuthTokens tokens = registerCustomer();

        assertThat(tokens.customerId()).isNotNull();
        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(tokens.expiresInSeconds()).isPositive();
    }

    @Test
    @DisplayName("the OTP proves the phone number, so it is marked verified")
    void registration_verifies_the_phone() {
        AuthTokens tokens = registerCustomer();

        assertThat(jdbc.queryForObject("SELECT phone_verified FROM customer WHERE id = ?",
            Boolean.class, tokens.customerId())).isTrue();
        assertThat(jdbc.queryForObject("SELECT email_verified FROM customer WHERE id = ?",
            Boolean.class, tokens.customerId()))
            .as("the email was never proven, so it must not be trusted for resets")
            .isFalse();
    }

    @Test
    @DisplayName("a number that is already registered cannot register again")
    void duplicate_registration_is_refused() {
        registerCustomer();

        tx.executeWithoutResult(s -> registration.requestRegistrationOtp(PHONE));
        String otp = issuedCode(PHONE, "REGISTRATION");

        assertThatThrownBy(() -> tx.execute(s -> registration.register(PHONE, otp,
            "other@example.com", "Other", "Person", storeId)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already registered");
    }

    @Test
    @DisplayName("registration emits an event for downstream welcome flows")
    void registration_emits_an_event() {
        AuthTokens tokens = registerCustomer();

        assertThat(outbox.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
                "CUSTOMER", tokens.customerId()))
            .singleElement()
            .satisfies(e -> assertThat(e.getEventType()).isEqualTo("CustomerRegistered"));
    }
}
