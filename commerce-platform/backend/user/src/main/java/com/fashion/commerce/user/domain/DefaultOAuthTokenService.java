package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.AuthenticationService;
import com.fashion.commerce.user.api.OAuthTokenService;
import com.fashion.commerce.user.persistence.CustomerRepository;
import com.fashion.commerce.user.persistence.OAuthClientRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
class DefaultOAuthTokenService implements OAuthTokenService {

    /** Grants this server implements at all. */
    private static final Set<String> SUPPORTED =
        Set.of("client_credentials", "password", "refresh_token");

    private final OAuthClientRepository clients;
    private final CustomerRepository customers;
    private final PasswordEncoder passwords;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final AuthenticationService authentication;

    DefaultOAuthTokenService(OAuthClientRepository clients, CustomerRepository customers,
                             PasswordEncoder passwords, AccessTokenIssuer accessTokens,
                             RefreshTokenService refreshTokens,
                             AuthenticationService authentication) {
        this.clients = clients;
        this.customers = customers;
        this.passwords = passwords;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.authentication = authentication;
    }

    @Override
    @Transactional
    public OAuthTokens issue(String grantType, String clientId, String clientSecret,
                             String username, String password, String refreshToken) {

        // Checked before the client is, because the two failures mean different
        // things and RFC 6749 names them separately: a grant this server does
        // not implement is unsupported_grant_type whoever asks for it, while a
        // grant a particular client may not use is unauthorized_client.
        // Collapsing them told an integrator to check their credentials when the
        // real answer was that the grant does not exist.
        if (grantType == null || !SUPPORTED.contains(grantType)) {
            throw BusinessException.badRequest("unsupported_grant_type",
                "Unsupported grant type: " + grantType);
        }

        // refresh_token is the one grant that does not re-present client
        // credentials in OOTB, because the token itself is the credential.
        if ("refresh_token".equals(grantType)) return refreshed(refreshToken);

        OAuthClient client = authenticateClient(clientId, clientSecret);
        if (!client.allows(grantType)) {
            // Grants are per client on purpose: a storefront that only browses
            // must not be able to sign users in with a stolen secret.
            throw BusinessException.badRequest("unauthorized_client",
                "This client may not use the " + grantType + " grant");
        }
        client.recordUse(Instant.now());

        return switch (grantType) {
            case "client_credentials" -> new OAuthTokens(
                accessTokens.issueForClient(client.getId(), client.getClientId(),
                    client.getScopes()),
                "bearer", accessTokens.validitySeconds(),
                // No refresh token for a machine grant. The client holds a
                // secret and can simply ask again; issuing one would be a second
                // long-lived credential to leak for no benefit.
                null, String.join(" ", client.getScopes()));

            default -> passwordGrant(client, username, password);
        };
    }

    private OAuthTokens passwordGrant(OAuthClient client, String username, String password) {
        if (username == null || password == null) throw invalidGrant();

        var customer = customers.findRegisteredByEmail(username.trim())
            .filter(c -> c.getPasswordHash() != null)
            .filter(c -> passwords.matches(password, c.getPasswordHash()))
            .filter(Customer::isActive)
            .orElseThrow(DefaultOAuthTokenService::invalidGrant);

        // The scopes come from the client, not from the user: a shopper signing
        // in through a browsing client must not gain more than that client has.
        Set<String> scopes = client.getScopes();
        return new OAuthTokens(
            accessTokens.issueForCustomer(customer.getId(), scopes),
            "bearer", accessTokens.validitySeconds(),
            refreshTokens.issueNewFamily(customer.getId()),
            String.join(" ", scopes));
    }

    private OAuthTokens refreshed(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) throw invalidGrant();
        AuthTokens rotated;
        try {
            rotated = authentication.refresh(refreshToken);
        } catch (BusinessException e) {
            // Rotation failures are told apart in the native API; here they
            // collapse to the one code OAuth2 defines, because an OCC client
            // branches on that and nothing else.
            throw invalidGrant();
        }
        return new OAuthTokens(rotated.accessToken(), "bearer",
            rotated.expiresInSeconds(), rotated.refreshToken(), "basic");
    }

    private OAuthClient authenticateClient(String clientId, String clientSecret) {
        if (clientId == null || clientSecret == null) throw invalidClient();

        OAuthClient client = clients.findByClientId(clientId.trim()).orElse(null);
        // One outcome whether the client is unknown, suspended or the secret is
        // wrong. Distinguishing them turns this into a way to enumerate which
        // integrations exist.
        if (client == null || !client.isActive()
                || !passwords.matches(clientSecret, client.getSecretHash())) {
            throw invalidClient();
        }
        return client;
    }

    private static BusinessException invalidClient() {
        return BusinessException.unauthorized("invalid_client", "Client authentication failed");
    }

    /**
     * RFC 6749 puts token-endpoint errors at 400, with 401 reserved for a client
     * that failed to authenticate. Returning 401 for a wrong password would tell
     * a caller to check their client secret, which is the wrong thing to check.
     */
    private static BusinessException invalidGrant() {
        return BusinessException.badRequest("invalid_grant", "Invalid grant");
    }
}
