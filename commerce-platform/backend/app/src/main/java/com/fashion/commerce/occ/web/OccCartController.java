package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentCustomer;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Carts themselves. Sections 3.10.1–3.10.5 and 3.10.11.
 *
 * <p>The interesting endpoint is the first: creating a cart is also how an
 * anonymous basket becomes a customer's at sign-in, and that transition is where
 * a shopper either keeps what they chose or silently loses it.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts")
class OccCartController {

    private final CartService carts;
    private final CartDirectory directory;
    private final CheckoutOptionsService options;
    private final OccCartResolver resolver;
    private final OccCartMapper mapper;
    private final OccAddressMapper addressMapper;
    private final StoreDirectory stores;
    private final JdbcTemplate jdbc;

    OccCartController(CartService carts, CartDirectory directory,
                      CheckoutOptionsService options, OccCartResolver resolver,
                      OccCartMapper mapper, OccAddressMapper addressMapper,
                      StoreDirectory stores, JdbcTemplate jdbc) {
        this.carts = carts;
        this.directory = directory;
        this.options = options;
        this.resolver = resolver;
        this.mapper = mapper;
        this.addressMapper = addressMapper;
        this.stores = stores;
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- 3.10.1

    /**
     * Creates a cart, or adopts an anonymous one.
     *
     * <p>{@code oldCartId} is the guest token of a basket filled before signing
     * in. Handling it here is the whole point of the endpoint: a shopper who
     * adds three things, then logs in, must not find an empty cart. When they
     * also had a cart from a previous visit, {@code toMergeCartGuid} names it
     * and the two are combined rather than one replacing the other.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OccDtos.Cart create(@PathVariable String baseSiteId, @PathVariable String userId,
                        @RequestParam(required = false) String oldCartId,
                        @RequestParam(required = false) String toMergeCartGuid,
                        @RequestParam(defaultValue = "DEFAULT") String fields) {
        StoreDirectory.StoreRef store = site(baseSiteId);

        if ("anonymous".equalsIgnoreCase(userId)) {
            if (oldCartId != null || toMergeCartGuid != null) {
                // There is nobody to restore a cart to. Accepting it would mean
                // handing one anonymous holder another's basket.
                throw BusinessException.forbidden("cart.restore_requires_user",
                    "Restoring a cart requires a signed-in customer");
            }
            return view(carts.createGuest(store.id(), store.defaultCurrency(),
                store.defaultLocale()));
        }

        UUID customerId = authenticatedCustomer(userId);
        CartView cart = adopt(oldCartId, customerId, store)
            .orElseGet(() -> carts.createFor(store.id(), store.defaultCurrency(),
                store.defaultLocale(), customerId));

        if (toMergeCartGuid != null && !toMergeCartGuid.isBlank()) {
            CartView target = ownCart(customerId, toMergeCartGuid, store.id());
            cart = carts.merge(cart.id(), target.id());
        }
        return view(cart);
    }

    // ---------------------------------------------------------------- 3.10.2

    @GetMapping
    OccDtos.CartList list(@PathVariable String baseSiteId, @PathVariable String userId,
                          @RequestParam(defaultValue = "false") boolean savedCartsOnly,
                          @RequestParam(defaultValue = "0") int currentPage,
                          @RequestParam(defaultValue = "20") int pageSize,
                          @RequestParam(required = false) String sort,
                          @RequestParam(defaultValue = "DEFAULT") String fields) {
        if ("anonymous".equalsIgnoreCase(userId)) {
            // A guest holds one token for one cart; there is no list to draw.
            throw BusinessException.forbidden("access.denied",
                "An anonymous user has no cart list");
        }
        UUID customerId = authenticatedCustomer(userId);
        UUID storeId = site(baseSiteId).id();

        if (savedCartsOnly) {
            // Paged, because this is the one cart list that genuinely grows —
            // a customer accumulates saved baskets and never tidies them up.
            return new OccDtos.CartList(
                carts.savedCarts(customerId, storeId, currentPage, pageSize)
                    .stream().map(this::view).toList());
        }

        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM cart
             WHERE customer_id = ? AND store_id = ? AND status = 'ACTIVE'
             ORDER BY updated_at DESC
             LIMIT ? OFFSET ?
            """, UUID.class, customerId, storeId,
            Math.max(pageSize, 1), Math.max(currentPage, 0) * Math.max(pageSize, 1));

        return new OccDtos.CartList(ids.stream().map(carts::get).map(this::view).toList());
    }

    // ---------------------------------------------------------------- 3.10.3

    @GetMapping("/{cartId}")
    OccDtos.Cart one(@PathVariable String baseSiteId, @PathVariable String userId,
                     @PathVariable String cartId,
                     @RequestParam(defaultValue = "DEFAULT") String fields) {
        return view(carts.get(resolve(baseSiteId, userId, cartId).id()));
    }

    // ---------------------------------------------------------------- 3.10.4

    @DeleteMapping("/{cartId}")
    @ResponseStatus(HttpStatus.OK)
    void discard(@PathVariable String baseSiteId, @PathVariable String userId,
                 @PathVariable String cartId) {
        carts.discard(resolve(baseSiteId, userId, cartId).id());
    }

    // ---------------------------------------------------------------- 3.10.5

    @PutMapping("/{cartId}/email")
    @ResponseStatus(HttpStatus.OK)
    void setEmail(@PathVariable String baseSiteId, @PathVariable String userId,
                  @PathVariable String cartId, @RequestParam String email) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        if (!email.matches("^[^@\\s]+@[^@\\s.]+\\.[^@\\s]+$")) {
            // The order confirmation and every dispatch notice go here. A typo
            // accepted now is a customer who never hears what happened to it.
            throw BusinessException.badRequest("cart.email_invalid",
                "Enter a valid email address");
        }
        carts.setEmail(ref.id(), email);
    }

    // --------------------------------------------------------------- 3.10.11

    /**
     * Re-checks the cart against current stock.
     *
     * <p>An empty list means everything is still purchasable. Anything else is a
     * line whose quantity is no longer available, reported before payment rather
     * than discovered at fulfilment.
     */
    @PostMapping("/{cartId}/validate")
    OccDtos.CartModificationList validate(@PathVariable String baseSiteId,
                                          @PathVariable String userId,
                                          @PathVariable String cartId,
                                          @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        return new OccDtos.CartModificationList(carts.validate(ref.id()).stream()
            .map(mapper::modification).toList());
    }

    // ---------------------------------------------------------------- detail

    /** Claims the anonymous cart named by {@code oldCartId}, if there is one. */
    private Optional<CartView> adopt(String oldCartId, UUID customerId,
                                     StoreDirectory.StoreRef store) {
        if (oldCartId == null || oldCartId.isBlank()) return Optional.empty();

        return directory.byGuestToken(oldCartId)
            .filter(CartDirectory.CartRef::isAnonymous)
            .filter(ref -> ref.storeId().equals(store.id()))
            .filter(ref -> "ACTIVE".equals(ref.status()))
            .map(ref -> carts.claim(ref.id(), customerId));
    }

    private CartView ownCart(UUID customerId, String cartId, UUID storeId) {
        UUID id;
        try {
            id = UUID.fromString(cartId);
        } catch (IllegalArgumentException e) {
            throw BusinessException.notFound("Cart", cartId);
        }
        CartDirectory.CartRef ref = directory.byId(id)
            .filter(c -> customerId.equals(c.customerId()))
            .filter(c -> c.storeId().equals(storeId))
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
        return carts.get(ref.id());
    }

    private UUID authenticatedCustomer(String userId) {
        UUID authenticated = CurrentCustomer.find().orElseThrow(() ->
            BusinessException.unauthorized("auth.required",
                "This endpoint acts for a customer and needs a customer token"));
        if ("current".equalsIgnoreCase(userId)) return authenticated;

        try {
            if (!UUID.fromString(userId).equals(authenticated)) {
                throw BusinessException.forbidden("access.denied", "Not your cart");
            }
        } catch (IllegalArgumentException e) {
            throw BusinessException.forbidden("access.denied", "Not your cart");
        }
        return authenticated;
    }

    private OccDtos.Cart view(CartView cart) {
        return mapper.cart(cart, deliveryMode(cart), addressMapper);
    }

    private OccDtos.DeliveryMode deliveryMode(CartView cart) {
        if (cart.deliveryModeCode() == null) return null;
        return options.deliveryOptions(cart.id()).stream()
            .filter(o -> o.code().equalsIgnoreCase(cart.deliveryModeCode()))
            .findFirst()
            .map(o -> new OccDtos.DeliveryMode(o.code(), o.code(), null,
                OccCartMapper.price(o.cost(), cart.currency())))
            .orElse(new OccDtos.DeliveryMode(cart.deliveryModeCode(), cart.deliveryModeCode(),
                null, OccCartMapper.price(cart.deliveryCost(), cart.currency())));
    }

    private CartDirectory.CartRef resolve(String baseSiteId, String userId, String cartId) {
        return resolver.resolve(userId, cartId, site(baseSiteId).id());
    }

    private StoreDirectory.StoreRef site(String baseSiteId) {
        return stores.resolve(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
