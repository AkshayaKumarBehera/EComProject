package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.AuthenticationService;
import com.fashion.commerce.user.persistence.CustomerRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultAuthenticationService implements AuthenticationService {

    private final CustomerRepository customers;
    private final OtpIssuer otps;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwords;
    private final LoginThrottle throttle;
    private final SecurityStateWriter securityState;

    DefaultAuthenticationService(CustomerRepository customers, OtpIssuer otps,
                                 AccessTokenIssuer accessTokens,
                                 RefreshTokenService refreshTokens,
                                 PasswordEncoder passwords,
                                 LoginThrottle throttle, SecurityStateWriter securityState) {
        this.customers = customers;
        this.otps = otps;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.passwords = passwords;
        this.throttle = throttle;
        this.securityState = securityState;
    }

    @Override
    @Transactional
    public void requestLoginOtp(String phone) {
        Optional<Customer> customer = customers.findRegisteredByPhone(phone);
        // Issued only for a real account, but the caller is told nothing either
        // way. A response that differed would let anyone test whether a phone
        // number shops here — which for some customers is itself sensitive.
        customer.ifPresent(c -> otps.issue(phone, "LOGIN", c.getId(), "SMS"));
    }

    @Override
    @Transactional
    public AuthTokens loginWithOtp(String phone, String otp) {
        // Verify the code first, so a wrong code costs the same whether or not
        // the number is registered.
        var token = otps.verify(phone, "LOGIN", otp);

        Customer customer = customers.findById(token.getCustomerId())
            .orElseThrow(() -> BusinessException.unauthorized("auth.failed", "Login failed"));
        requireActive(customer);

        customer.markPhoneVerified();     // a delivered OTP proves the number
        customer.recordLogin();
        return issue(customer);
    }

    @Override
    @Transactional
    public AuthTokens loginWithPassword(String email, String password) {
        String identifier = email.trim().toLowerCase(Locale.ROOT);
        throttle.requireNotLockedOut(identifier, "CUSTOMER");

        Optional<Customer> found = customers.findRegisteredByEmail(email);

        // Hash a dummy value when the account does not exist, so the response
        // time does not reveal which emails are registered. BCrypt is slow enough
        // that skipping it would be measurable.
        if (found.isEmpty() || !found.get().hasPassword()) {
            passwords.matches(password, "$2a$10$ZZZZZZZZZZZZZZZZZZZZZuZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ");
            securityState.recordLoginFailure(identifier, "CUSTOMER");
            throw BusinessException.unauthorized("auth.failed", "Email or password is incorrect");
        }

        Customer customer = found.get();
        if (!passwords.matches(password, customer.getPasswordHash())) {
            securityState.recordLoginFailure(identifier, "CUSTOMER");
            throw BusinessException.unauthorized("auth.failed", "Email or password is incorrect");
        }
        requireActive(customer);

        customer.recordLogin();
        return issue(customer);
    }

    @Override
    @Transactional
    public AuthTokens refresh(String refreshToken) {
        var rotation = refreshTokens.rotate(refreshToken);
        if (rotation.staff()) {
            // A staff refresh token presented on the shopper endpoint. Refusing
            // here rather than looking the id up in `customer` and finding
            // nothing keeps the two principals from ever crossing over.
            throw BusinessException.unauthorized("auth.failed", "Login failed");
        }
        Customer customer = customers.findById(rotation.principalId())
            .orElseThrow(() -> BusinessException.unauthorized("auth.failed", "Login failed"));
        requireActive(customer);

        return new AuthTokens(customer.getId(), accessTokens.issue(customer.getId()),
            accessTokens.validitySeconds(), rotation.refreshToken());
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken, "LOGOUT");
    }

    @Override
    @Transactional
    public void logoutEverywhere(UUID customerId) {
        refreshTokens.revokeAll(customerId, "LOGOUT_ALL");
    }

    private AuthTokens issue(Customer customer) {
        return new AuthTokens(customer.getId(), accessTokens.issue(customer.getId()),
            accessTokens.validitySeconds(), refreshTokens.issueNewFamily(customer.getId()));
    }

    private void requireActive(Customer customer) {
        if (!customer.isActive()) {
            throw BusinessException.unauthorized("auth.account_disabled",
                "This account is not active");
        }
    }
}
