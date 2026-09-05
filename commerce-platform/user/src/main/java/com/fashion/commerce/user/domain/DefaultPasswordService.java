package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.PasswordService;
import com.fashion.commerce.user.persistence.CustomerRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class DefaultPasswordService implements PasswordService {

    private static final int MIN_LENGTH = 8;

    private final CustomerRepository customers;
    private final OtpIssuer otps;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwords;

    DefaultPasswordService(CustomerRepository customers, OtpIssuer otps,
                           RefreshTokenService refreshTokens, PasswordEncoder passwords) {
        this.customers = customers;
        this.otps = otps;
        this.refreshTokens = refreshTokens;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void requestReset(String email) {
        customers.findRegisteredByEmail(email).ifPresent(customer -> {
            // Only to a VERIFIED address. Sending a reset to an unverified email
            // would let anyone who could set an email on an account take it over.
            if (customer.isEmailVerified()) {
                otps.issue(email, "PASSWORD_RESET", customer.getId(), "EMAIL");
            }
        });
        // Returns normally regardless — see the interface note on enumeration.
    }

    @Override
    @Transactional
    public void resetPassword(String email, String token, String newPassword) {
        validateStrength(newPassword);
        var consumed = otps.verify(email, "PASSWORD_RESET", token);

        Customer customer = customers.findById(consumed.getCustomerId())
            .orElseThrow(() -> BusinessException.unauthorized("reset.invalid",
                "The reset link is not valid"));

        customer.setPasswordHash(passwords.encode(newPassword));
        // Every existing session dies. If the reset was triggered because the
        // account was compromised, leaving the attacker's session alive would
        // defeat the entire exercise.
        refreshTokens.revokeAll(customer.getId(), "PASSWORD_CHANGED");
    }

    @Override
    @Transactional
    public void changePassword(UUID customerId, String currentPassword, String newPassword) {
        validateStrength(newPassword);

        Customer customer = customers.findById(customerId)
            .orElseThrow(() -> BusinessException.notFound("Customer", customerId));

        // A customer who signed up by OTP has no password; for them this is a
        // first-time set rather than a change, and there is nothing to verify.
        if (customer.hasPassword() && !passwords.matches(currentPassword, customer.getPasswordHash())) {
            throw BusinessException.unauthorized("password.incorrect",
                "The current password is incorrect");
        }

        customer.setPasswordHash(passwords.encode(newPassword));
        refreshTokens.revokeAll(customerId, "PASSWORD_CHANGED");
    }

    private void validateStrength(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw BusinessException.unprocessable("password.too_short",
                "Password must be at least %d characters".formatted(MIN_LENGTH));
        }
    }
}
