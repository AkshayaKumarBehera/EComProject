package com.fashion.commerce.user.api;

/**
 * The OAuth2 token endpoint's business logic.
 *
 * <p>Exists for the OCC compatibility surface, whose contract secures every
 * endpoint with {@code oauth2_password} and {@code oauth2_client_credentials}.
 * The native storefront keeps its own simpler auth — this is the shape an
 * existing SAP client already knows how to speak, not a replacement for it.
 */
public interface OAuthTokenService {

    /**
     * @param grantType client_credentials, password or refresh_token
     * @return the token response, in OAuth2's own field names
     */
    OAuthTokens issue(String grantType, String clientId, String clientSecret,
                      String username, String password, String refreshToken);

    /**
     * An OAuth2 token response.
     *
     * <p>Snake-cased on the wire because RFC 6749 says so and every OCC client
     * reads those exact names.
     */
    record OAuthTokens(String access_token, String token_type, long expires_in,
                       String refresh_token, String scope) {}
}
