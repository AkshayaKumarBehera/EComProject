package com.fashion.commerce.user.api;

/**
 * An OpenID Connect sign-in that did not produce an identity.
 *
 * <p>Carries a kind and a short reason only — never the code, the token or a
 * response body, any of which could hold a credential.
 */
public class OidcFailure extends RuntimeException {

    public enum Kind {
        /** The provider said no, or what it sent did not verify. The person may try again. */
        REJECTED,
        /** We could not get an answer, or the provider refused <em>our</em> credentials. */
        UNAVAILABLE
    }

    private final Kind kind;

    public OidcFailure(Kind kind, String reason) {
        super(reason);
        this.kind = kind;
    }

    public OidcFailure(Kind kind, String reason, Throwable cause) {
        super(reason, cause);
        this.kind = kind;
    }

    public Kind kind() { return kind; }
}
