package com.fashion.commerce.occ;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Turns OCC's {@code userId} path segment into an authenticated customer.
 *
 * <p>This is the security boundary for every personal-data endpoint on the OCC
 * surface, and it is the reason it exists as its own class rather than a helper
 * repeated in each controller.
 *
 * <p>Three things have to hold at once, and missing any one of them is the
 * classic insecure-direct-object-reference:
 *
 * <ol>
 *   <li>the caller must hold a token that identifies a <em>person</em> — a
 *       {@code client_credentials} token identifies software and must never
 *       reach somebody's address book;</li>
 *   <li>{@code current} means the authenticated customer and nobody else;</li>
 *   <li>an explicit id must equal the authenticated customer. Accepting it
 *       because it parses is how one account reads another's addresses.</li>
 * </ol>
 */
@Component
public class OccUserResolver {

    /**
     * @param userId {@code current}, {@code anonymous}, or a customer id
     * @return the authenticated customer this request may act for
     */
    public UUID resolve(String userId) {
        // A client token satisfies SCOPE_basic and is perfectly valid — it simply
        // is not a person. CurrentCustomer refuses it, and this endpoint is the
        // reason that refusal has to be an allowlist rather than a blocklist.
        UUID authenticated = CurrentCustomer.find().orElseThrow(() ->
            BusinessException.unauthorized("auth.required",
                "This endpoint acts on a customer's own data and needs a customer token"));

        if ("anonymous".equalsIgnoreCase(userId)) {
            // OOTB uses this literal for guest carts. An address book has no
            // anonymous equivalent — there is nobody to own it.
            throw BusinessException.forbidden("access.denied",
                "An anonymous user has no address book");
        }
        if ("current".equalsIgnoreCase(userId)) return authenticated;

        UUID requested;
        try {
            requested = UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            // Not a parseable id, and not a literal. Refused as a denial rather
            // than a 404, which would confirm the format of ids that do exist.
            throw BusinessException.forbidden("access.denied", "Not your data");
        }
        if (!requested.equals(authenticated)) {
            throw BusinessException.forbidden("access.denied", "Not your data");
        }
        return authenticated;
    }
}
