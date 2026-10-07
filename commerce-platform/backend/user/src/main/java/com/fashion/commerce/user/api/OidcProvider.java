package com.fashion.commerce.user.api;

import java.net.URI;

/**
 * An external OpenID Connect provider that staff can sign in with (Okta, today).
 *
 * <p>User owns what a sign-in <em>means</em> — which operator it is, whether they
 * may come in — and none of the protocol. Discovery, endpoints, client
 * credentials and the ID token's cryptographic checks are the 3PIntegration
 * module's, behind this port, so changing or adding a provider is configuration
 * and an adapter, never a change to who is allowed in.
 *
 * <p>The authorization-code flow with PKCE: the platform makes the verifier,
 * keeps it, and sends only its hash out; the provider will only redeem the
 * code for whoever holds the verifier.
 */
public interface OidcProvider {

    /** The path segment and the identity's provider key: {@code okta}. */
    String code();

    /** What the sign-in button says. */
    String displayName();

    /** Where to send the browser to sign in. */
    URI authorizationUri(String redirectUri, String state, String nonce, String codeChallenge);

    /**
     * Redeems the authorization code and returns who signed in, <b>after</b> the
     * provider's ID token has been fully verified — signature, issuer, audience,
     * expiry and the nonce this sign-in started with.
     *
     * @throws OidcFailure {@link OidcFailure.Kind#REJECTED} if the provider refused the
     *         code or the token did not verify; {@link OidcFailure.Kind#UNAVAILABLE}
     *         if the provider could not be reached or refused our own credentials
     */
    Identity exchange(String code, String redirectUri, String codeVerifier, String expectedNonce);

    /**
     * Who the provider vouches for. {@code subject} is stable for a person at
     * that provider; {@code email} is not, and is only usable when
     * {@code emailVerified}.
     */
    record Identity(String subject, String email, boolean emailVerified, String name) {}
}
