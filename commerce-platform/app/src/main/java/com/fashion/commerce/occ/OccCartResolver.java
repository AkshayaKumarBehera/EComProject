package com.fashion.commerce.occ;

import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Turns OCC's {@code userId} and {@code cartId} into a cart the caller may act on.
 *
 * <p>The sibling of {@link OccUserResolver}, and deliberately <em>not</em> the
 * same rule. The address book requires a token that identifies a person; the
 * cart contract explicitly permits {@code client_credentials} and an
 * {@code anonymous} user, because a guest fills a cart before they are anybody.
 * Reusing the stricter rule here would refuse the guest checkout the contract
 * describes; reusing the looser one on the address book would hand a machine
 * token somebody's saved addresses. They are two boundaries, not one.
 *
 * <p>What replaces identity for a guest is the cart token: 256 unguessable bits
 * that the holder must present. That makes the ownership rules:
 *
 * <ul>
 *   <li>{@code anonymous} reaches a cart only by its guest token, and only a
 *       cart that has no customer. Passing a signed-in customer's cart id here
 *       is the obvious attack, and it is refused.</li>
 *   <li>{@code current} or an explicit id requires a customer token, and reaches
 *       only that customer's own carts.</li>
 *   <li>A cart belonging to another store is not found, whoever asks.</li>
 * </ul>
 */
@Component
public class OccCartResolver {

    private final CartDirectory carts;

    public OccCartResolver(CartDirectory carts) {
        this.carts = carts;
    }

    /**
     * @param userId {@code current}, {@code anonymous}, or a customer id
     * @param cartId a cart id, a guest token, or {@code current}
     * @param storeId the base site's store — a cart from another market is not
     *                this site's to modify
     */
    public CartDirectory.CartRef resolve(String userId, String cartId, UUID storeId) {
        return resolve(userId, cartId, storeId, Set.of("ACTIVE"));
    }

    /**
     * Resolves a cart the caller may act on, restricted to the given statuses.
     *
     * <p>The save-cart endpoints pass {@code SAVED} as well, because a parked
     * basket is precisely what they operate on; everything else wants ACTIVE
     * only, so that an ordered cart cannot be edited after the fact.
     */
    public CartDirectory.CartRef resolve(String userId, String cartId, UUID storeId,
                                         Set<String> allowedStatuses) {
        CartDirectory.CartRef cart = "anonymous".equalsIgnoreCase(userId)
            ? anonymousCart(cartId)
            : ownedCart(userId, cartId, allowedStatuses);

        if (!cart.storeId().equals(storeId)) {
            // Indistinguishable from a cart that does not exist, on purpose: the
            // alternative tells a caller that an id is real but belongs elsewhere.
            throw BusinessException.notFound("Cart", cartId);
        }
        if (!allowedStatuses.contains(cart.status())) {
            throw BusinessException.conflict("cart.not_active",
                "This cart is %s and can no longer be changed"
                    .formatted(cart.status().toLowerCase()));
        }
        return cart;
    }

    private CartDirectory.CartRef anonymousCart(String cartId) {
        if ("current".equalsIgnoreCase(cartId)) {
            // 'current' means "the cart this session is showing", and a guest has
            // no session — only a token. There is nothing to resolve it against.
            throw BusinessException.notFound("Cart", cartId);
        }

        CartDirectory.CartRef cart = carts.byGuestToken(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));

        if (!cart.isAnonymous()) {
            // Belt and braces: a cart that has been claimed by a customer keeps
            // its old token, and that token must stop working the moment it does.
            throw BusinessException.notFound("Cart", cartId);
        }
        return cart;
    }

    private CartDirectory.CartRef ownedCart(String userId, String cartId,
                                            Set<String> allowedStatuses) {
        UUID customerId = authenticatedCustomer(userId);

        CartDirectory.CartRef cart = "current".equalsIgnoreCase(cartId)
            // 'current' is always the session cart, never a saved one — a basket
            // parked months ago must not answer to it.
            ? carts.latestActiveFor(customerId)
                .orElseThrow(() -> BusinessException.notFound("Cart", "current"))
            : parse(cartId)
                .flatMap(carts::byId)
                .orElseThrow(() -> BusinessException.notFound("Cart", cartId));

        if (cart.isClaimable() || !customerId.equals(cart.customerId())) {
            // Another customer's cart, or one with no owner at all. Both are 404
            // rather than 403 — a caller has no business learning that an id
            // exists but is somebody else's.
            throw BusinessException.notFound("Cart", cartId);
        }
        return cart;
    }

    private UUID authenticatedCustomer(String userId) {
        UUID authenticated = CurrentCustomer.find().orElseThrow(() ->
            BusinessException.unauthorized("auth.required",
                "This cart belongs to a customer and needs a customer token"));

        if ("current".equalsIgnoreCase(userId)) return authenticated;

        UUID requested = parse(userId).orElseThrow(() ->
            BusinessException.forbidden("access.denied", "Not your cart"));
        if (!requested.equals(authenticated)) {
            throw BusinessException.forbidden("access.denied", "Not your cart");
        }
        return authenticated;
    }

    private static Optional<UUID> parse(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
