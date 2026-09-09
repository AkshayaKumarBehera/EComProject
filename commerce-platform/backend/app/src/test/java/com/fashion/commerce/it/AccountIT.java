package com.fashion.commerce.it;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Forgot-password, profile and the address book.
 *
 * <p>The address-book tests are ownership tests. A shopping site's address book
 * holds home addresses and phone numbers, so a cross-customer read is not a bug
 * with a workaround — it is a personal-data disclosure, and under the DPDP Act
 * a reportable one.
 */
class AccountIT extends AbstractIntegrationTest {

    @Autowired RegistrationService registration;
    @Autowired AuthenticationService auth;
    @Autowired PasswordService passwords;
    @Autowired AccountService account;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, ananya, rahul;

    @BeforeEach
    void twoCustomers() {
        storeId = fixtures.store("IN-WEB");
        ananya = register("9800000001", "ananya@example.com", "Ananya", "Sen");
        rahul  = register("9800000002", "rahul@example.com",  "Rahul",  "Verma");
    }

    private UUID register(String phone, String email, String first, String last) {
        tx.executeWithoutResult(s -> registration.requestRegistrationOtp(phone));
        String otp = code(phone, "REGISTRATION");
        return tx.execute(s -> registration.register(phone, otp, email, first, last, storeId))
            .customerId();
    }

    private String code(String identifier, String purpose) {
        return jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested'
               AND payload ->> 'identifier' = ? AND payload ->> 'purpose' = ?
             ORDER BY created_at DESC LIMIT 1
            """, String.class, identifier, purpose);
    }

    private AddressCommand parkStreet() {
        return new AddressCommand("Home", "Ananya Sen", "9800000001",
            "12 Park Street", "Flat 4B", "Near Park Circus", "Kolkata", "West Bengal", "700016");
    }

    // ------------------------------------------------------- forgot password

    @Test
    @DisplayName("a reset is not sent to an unverified email address")
    void reset_requires_a_verified_email() {
        tx.executeWithoutResult(s -> passwords.requestReset("ananya@example.com"));

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM verification_token
             WHERE identifier = ? AND purpose = 'PASSWORD_RESET'
            """, Integer.class, "ananya@example.com"))
            .as("an unverified address is an account-takeover route, not a reset channel")
            .isZero();
    }

    @Test
    @DisplayName("forgot-password reveals nothing about whether the account exists")
    void reset_does_not_enumerate() {
        // Identical outcome for a registered and an unregistered address.
        assertThatNoException().isThrownBy(() ->
            tx.executeWithoutResult(s -> passwords.requestReset("ananya@example.com")));
        assertThatNoException().isThrownBy(() ->
            tx.executeWithoutResult(s -> passwords.requestReset("nobody@example.com")));
    }

    @Test
    @DisplayName("a verified address can reset, and the new password works")
    void reset_sets_a_working_password() {
        jdbc.update("UPDATE customer SET email_verified = true WHERE id = ?", ananya);
        tx.executeWithoutResult(s -> passwords.requestReset("ananya@example.com"));

        String token = code("ananya@example.com", "PASSWORD_RESET");
        tx.executeWithoutResult(s ->
            passwords.resetPassword("ananya@example.com", token, "correct-horse-battery"));

        AuthTokens tokens = tx.execute(s ->
            auth.loginWithPassword("ananya@example.com", "correct-horse-battery"));
        assertThat(tokens.customerId()).isEqualTo(ananya);
    }

    @Test
    @DisplayName("resetting a password ends every existing session")
    void reset_revokes_sessions() {
        tx.executeWithoutResult(s -> auth.requestLoginOtp("9800000001"));
        AuthTokens session = tx.execute(s ->
            auth.loginWithOtp("9800000001", code("9800000001", "LOGIN")));

        jdbc.update("UPDATE customer SET email_verified = true WHERE id = ?", ananya);
        tx.executeWithoutResult(s -> passwords.requestReset("ananya@example.com"));
        tx.executeWithoutResult(s -> passwords.resetPassword("ananya@example.com",
            code("ananya@example.com", "PASSWORD_RESET"), "correct-horse-battery"));

        // If the reset happened because the account was compromised, leaving the
        // attacker's session alive would defeat the whole exercise.
        assertThatThrownBy(() -> tx.execute(s -> auth.refresh(session.refreshToken())))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a reset token works once")
    void reset_token_is_single_use() {
        jdbc.update("UPDATE customer SET email_verified = true WHERE id = ?", ananya);
        tx.executeWithoutResult(s -> passwords.requestReset("ananya@example.com"));
        String token = code("ananya@example.com", "PASSWORD_RESET");

        tx.executeWithoutResult(s -> passwords.resetPassword("ananya@example.com", token, "first-password-x"));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            passwords.resetPassword("ananya@example.com", token, "second-password-x")))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a too-short password is refused")
    void password_strength_is_enforced() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            passwords.changePassword(ananya, null, "short")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("at least 8");
    }

    @Test
    @DisplayName("an OTP-registered customer can set a first password without a current one")
    void first_password_needs_no_current() {
        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            passwords.changePassword(ananya, null, "first-password-x")));

        assertThat(tx.execute(s -> auth.loginWithPassword("ananya@example.com", "first-password-x"))
            .customerId()).isEqualTo(ananya);
    }

    @Test
    @DisplayName("password login fails identically for a wrong password and an unknown email")
    void login_failure_is_indistinguishable() {
        tx.executeWithoutResult(s -> passwords.changePassword(ananya, null, "first-password-x"));

        String wrongPassword = catchThrowable(() -> tx.execute(s ->
            auth.loginWithPassword("ananya@example.com", "not-the-password"))).getMessage();
        String unknownEmail = catchThrowable(() -> tx.execute(s ->
            auth.loginWithPassword("nobody@example.com", "not-the-password"))).getMessage();

        assertThat(wrongPassword)
            .as("a different message would turn login into an account-existence oracle")
            .isEqualTo(unknownEmail);
    }

    @Test
    @DisplayName("repeated wrong passwords lock the identifier out, even for the right password")
    void repeated_failures_lock_out() {
        tx.executeWithoutResult(s -> passwords.changePassword(ananya, null, "first-password-x"));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> tx.execute(s ->
                auth.loginWithPassword("ananya@example.com", "wrong-password")))
                .isInstanceOf(BusinessException.class);
        }

        assertThatThrownBy(() -> tx.execute(s ->
            auth.loginWithPassword("ananya@example.com", "first-password-x")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Too many failed sign-in attempts");

        // A different customer's identifier is untouched — one account under
        // attack must not lock out everyone else.
        tx.executeWithoutResult(s -> passwords.changePassword(rahul, null, "another-password-x"));
        assertThat(tx.execute(s -> auth.loginWithPassword("rahul@example.com", "another-password-x"))
            .customerId()).isEqualTo(rahul);
    }

    // ----------------------------------------------------------- address book

    @Test
    @DisplayName("the first address becomes the default for shipping and billing")
    void first_address_becomes_default() {
        AddressView saved = tx.execute(s -> account.addAddress(ananya, parkStreet()));

        assertThat(saved.defaultShipping()).isTrue();
        assertThat(saved.defaultBilling()).isTrue();
        assertThat(saved.landmark()).isEqualTo("Near Park Circus");
    }

    @Test
    @DisplayName("a customer sees only their own addresses")
    void addresses_are_isolated() {
        tx.execute(s -> account.addAddress(ananya, parkStreet()));
        tx.execute(s -> account.addAddress(rahul, new AddressCommand("Home", "Rahul Verma",
            "9800000002", "8 Saheed Nagar", null, null, "Bhubaneswar", "Odisha", "751007")));

        List<AddressView> ananyas = tx.execute(s -> account.addresses(ananya));
        List<AddressView> rahuls   = tx.execute(s -> account.addresses(rahul));
        assertThat(ananyas).singleElement().extracting(AddressView::city).isEqualTo("Kolkata");
        assertThat(rahuls).singleElement().extracting(AddressView::city).isEqualTo("Bhubaneswar");
    }

    @Test
    @DisplayName("another customer's address id behaves exactly like a missing one")
    void cannot_read_or_edit_another_customers_address() {
        UUID ananyasAddress = tx.execute(s -> account.addAddress(ananya, parkStreet())).id();

        assertThatThrownBy(() -> tx.execute(s ->
            account.updateAddress(rahul, ananyasAddress, parkStreet())))
            .as("ownership is part of the lookup, so this is indistinguishable from not-found")
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Address");

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            account.deleteAddress(rahul, ananyasAddress)))
            .isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            account.setDefaultShipping(rahul, ananyasAddress)))
            .isInstanceOf(BusinessException.class);

        List<AddressView> unchanged = tx.execute(s -> account.addresses(ananya));
        assertThat(unchanged)
            .as("and nothing was changed")
            .singleElement().extracting(AddressView::line1).isEqualTo("12 Park Street");
    }

    @Test
    @DisplayName("deleting a default address clears the default rather than dangling")
    void deleting_a_default_clears_it() {
        UUID first = tx.execute(s -> account.addAddress(ananya, parkStreet())).id();
        tx.executeWithoutResult(s -> account.deleteAddress(ananya, first));

        List<AddressView> remaining = tx.execute(s -> account.addresses(ananya));
        assertThat(remaining).isEmpty();
        assertThat(jdbc.queryForObject(
            "SELECT default_shipping_address_id FROM customer WHERE id = ?", UUID.class, ananya))
            .as("a default pointing at a deleted row breaks the next checkout")
            .isNull();
    }

    @Test
    @DisplayName("an invalid PIN code is refused")
    void pin_code_is_validated() {
        assertThatThrownBy(() -> new AddressCommand("Home", "Ananya Sen", "9800000001",
            "12 Park Street", null, null, "Kolkata", "West Bengal", "07001"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("6-digit PIN");
    }

    // ---------------------------------------------------------------- profile

    @Test
    @DisplayName("changing the email un-verifies it")
    void changing_email_clears_verification() {
        jdbc.update("UPDATE customer SET email_verified = true WHERE id = ?", ananya);

        CustomerProfile updated = tx.execute(s ->
            account.updateProfile(ananya, "Ananya", "Sen", "ananya.new@example.com", "en-IN"));

        assertThat(updated.email()).isEqualTo("ananya.new@example.com");
        assertThat(updated.emailVerified())
            .as("carrying verification across would make the new address a reset route")
            .isFalse();
    }

    @Test
    @DisplayName("an email already used by someone else is refused")
    void email_must_stay_unique() {
        assertThatThrownBy(() -> tx.execute(s ->
            account.updateProfile(ananya, "Ananya", "Sen", "rahul@example.com", "en-IN")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already in use");
    }

    @Test
    @DisplayName("the profile reports whether a password has been set")
    void profile_reports_password_state() {
        assertThat(tx.execute(s -> account.profile(ananya)).hasPassword())
            .as("registered by OTP, so no password yet")
            .isFalse();

        tx.executeWithoutResult(s -> passwords.changePassword(ananya, null, "first-password-x"));

        assertThat(tx.execute(s -> account.profile(ananya)).hasPassword()).isTrue();
    }
}
