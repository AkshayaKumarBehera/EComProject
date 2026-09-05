package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.RegistrationService;
import com.fashion.commerce.user.persistence.CustomerRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
class DefaultRegistrationService implements RegistrationService {

    /** Matches DefaultPasswordService; a second, looser rule here would be a hole. */
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final CustomerRepository customers;
    private final OtpIssuer otps;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final OutboxWriter outbox;
    private final org.springframework.security.crypto.password.PasswordEncoder passwords;

    DefaultRegistrationService(CustomerRepository customers, OtpIssuer otps,
                               AccessTokenIssuer accessTokens,
                               RefreshTokenService refreshTokens, OutboxWriter outbox,
                               org.springframework.security.crypto.password.PasswordEncoder passwords) {
        this.passwords = passwords;
        this.customers = customers;
        this.otps = otps;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public void requestRegistrationOtp(String phone) {
        // Sent whether or not the number is already registered, for the same
        // enumeration reason as login. An already-registered number simply cannot
        // complete registration afterwards.
        otps.issue(phone, "REGISTRATION", null, "SMS");
    }

    @Override
    @Transactional
    public AuthTokens register(String phone, String otp, String email,
                               String firstName, String lastName, UUID storeId) {
        otps.verify(phone, "REGISTRATION", otp);

        customers.findRegisteredByPhone(phone).ifPresent(c -> {
            throw BusinessException.conflict("registration.phone_taken",
                "This number is already registered. Please log in instead.");
        });
        customers.findRegisteredByEmail(email).ifPresent(c -> {
            throw BusinessException.conflict("registration.email_taken",
                "This email is already registered. Please log in instead.");
        });

        Customer customer = new Customer(email, phone, storeId);
        customer.setName(firstName, lastName);
        customer.markPhoneVerified();    // proven by the OTP just consumed
        customer.recordLogin();
        Customer saved = customers.save(customer);

        outbox.publish("CUSTOMER", saved.getId(), "CustomerRegistered", Map.of(
            "customerId", saved.getId().toString(),
            "phone", phone,
            "email", email));

        // Logged in immediately: making a customer who just proved their number
        // authenticate again is a step that loses conversions and proves nothing.
        return new AuthTokens(saved.getId(), accessTokens.issue(saved.getId()),
            accessTokens.validitySeconds(), refreshTokens.issueNewFamily(saved.getId()));
    }

    @Override
    @Transactional
    public AuthTokens registerWithPassword(String login, String password, String firstName,
                                           String lastName, UUID storeId) {
        if (login == null || login.isBlank()) {
            throw BusinessException.badRequest("registration.login_required",
                "An email address is required");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw BusinessException.unprocessable("password.too_short",
                "Password must be at least %d characters".formatted(MIN_PASSWORD_LENGTH));
        }

        String email = login.trim();
        customers.findRegisteredByEmail(email).ifPresent(c -> {
            throw BusinessException.conflict("registration.email_taken",
                "This email is already registered. Please log in instead.");
        });

        Customer customer = new Customer(email, null, storeId);
        customer.setName(firstName, lastName);
        customer.setPasswordHash(passwords.encode(password));
        // Nothing has been proven at this point — no OTP, no click-through. The
        // address stays unverified so it cannot yet serve as a reset route.
        customer.recordLogin();
        Customer saved = customers.save(customer);

        outbox.publish("CUSTOMER", saved.getId(), "CustomerRegistered", Map.of(
            "customerId", saved.getId().toString(),
            "email", email));

        return new AuthTokens(saved.getId(), accessTokens.issue(saved.getId()),
            accessTokens.validitySeconds(), refreshTokens.issueNewFamily(saved.getId()));
    }
}
