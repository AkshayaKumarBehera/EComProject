package com.fashion.commerce.integration.identity;

import java.util.List;

/**
 * How to talk to one OpenID Connect provider.
 *
 * <p>{@code issuer} is used exactly as the provider publishes it — Okta's has no
 * trailing slash, Auth0's has one — because it is compared character for
 * character against the {@code iss} of every ID token.
 */
record OidcSettings(String code, String displayName, String issuer, String clientId,
                    String clientSecret, List<String> scopes, TokenAuth tokenAuth) {

    /** How the client proves itself at the token endpoint. Okta's default is BASIC, Auth0's POST. */
    enum TokenAuth { BASIC, POST }

    OidcSettings {
        if (issuer == null || issuer.isBlank() || clientId == null || clientId.isBlank()
                || clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalStateException(code + " single sign-on needs an issuer, a client id "
                + "and a client secret — set the COMMERCE_" + code.toUpperCase() + "_* variables");
        }
        if (!scopes.contains("openid")) {
            throw new IllegalStateException(code + " scopes must include openid");
        }
    }

    /** Never prints the secret: records print every component by default. */
    @Override public String toString() {
        return "OidcSettings[" + code + ", issuer=" + issuer + ", clientId=" + clientId + ", secret=redacted]";
    }
}
