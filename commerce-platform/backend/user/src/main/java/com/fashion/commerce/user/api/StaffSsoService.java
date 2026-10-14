package com.fashion.commerce.user.api;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Staff sign-in through an external identity provider, as an addition to
 * password sign-in — never a replacement for it.
 *
 * <p>The flow, in the order it happens:
 * <ol>
 *   <li>{@link #begin}: the Backoffice sends the browser here; it is redirected to the provider.</li>
 *   <li>The provider authenticates the person and redirects to {@link #complete}.</li>
 *   <li>{@code complete} redeems the code, finds the operator, and hands the browser
 *       back to the Backoffice with a one-time <em>ticket</em> — never a token, which
 *       must not appear in a URL.</li>
 *   <li>{@link #exchange}: the Backoffice posts the ticket and receives the same session
 *       a password sign-in gives.</li>
 * </ol>
 *
 * <p><b>It never creates an operator.</b> Someone the provider vouches for but an
 * administrator has not set up is refused; roles stay managed here.
 */
public interface StaffSsoService {

    /** The providers a sign-in button can be shown for. Empty when none is switched on. */
    List<ProviderInfo> providers();

    record ProviderInfo(String code, String name) {}

    /**
     * Where to send the browser, and the value to bind to it — or, when the
     * provider could not even be asked, the reason instead.
     */
    record Started(URI redirect, String browserBinding, Error error) {
        public static Started to(URI redirect, String browserBinding) {
            return new Started(redirect, browserBinding, null);
        }
        public static Started failed(Error error) { return new Started(null, null, error); }
    }

    /** @throws com.fashion.commerce.shared.error.BusinessException 404 for a provider that is not switched on */
    Started begin(String providerCode);

    /** Where the Backoffice picks the outcome up: a ticket, or the reason it failed, in the URL fragment. */
    URI landing(Completed result);

    /** The same, for a sign-in that failed before the provider was reached. */
    URI landing(Error error);

    /** Whether the binding cookie must be {@code Secure}: it must, wherever the platform is on https. */
    boolean useSecureCookie();

    /**
     * The callback. Never throws for something the person did or the provider
     * said: every outcome is a {@link Completed}, because the browser has to be
     * sent somewhere sensible either way.
     *
     * @param providerError the {@code error} the provider reported, if any
     */
    Completed complete(String providerCode, String code, String state, String browserBinding,
                       String providerError);

    /** Exactly one of {@code ticket} and {@code error} is set. */
    record Completed(String ticket, Error error) {
        public static Completed ticket(String ticket) { return new Completed(ticket, null); }
        public static Completed failed(Error error) { return new Completed(null, error); }
    }

    /** What the Backoffice is told, by name. */
    enum Error {
        /** The person declined, or the provider refused. */
        PROVIDER_DENIED,
        /** The attempt is unknown, expired, already used, or not from this browser. */
        SESSION_EXPIRED,
        /** The provider has not verified this email address. */
        EMAIL_NOT_VERIFIED,
        /** Authenticated at the provider, but no operator account is set up for them. */
        NOT_PROVISIONED,
        /** This operator is already linked to a different identity at this provider. */
        IDENTITY_MISMATCH,
        /** The provider could not be reached, or rejected our configuration. */
        PROVIDER_UNAVAILABLE
    }

    /**
     * Redeems a ticket for a session, once.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 401 {@code sso.ticket_invalid}
     *         for a ticket that is unknown, expired or already used
     */
    AuthTokens exchange(String ticket);

    // ----------------------------------------------------------------- admin

    record Link(String provider, String email, Instant linkedAt, Instant lastLoginAt) {}

    /** The provider identities an operator is bound to. */
    List<Link> linksFor(UUID staffUserId);

    /**
     * Removes an operator's binding at a provider, so a different identity can be
     * linked at their next sign-in — the recovery for {@code IDENTITY_MISMATCH}.
     * Also ends their sessions.
     */
    void unlink(UUID staffUserId, String providerCode);
}
