package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

/**
 * Saved carts. Sections 3.27.1–3.27.5.
 *
 * <p>A saved cart is a basket the customer deliberately parked. It is modelled
 * as its own status rather than a flag, because the distinction that matters is
 * whether the cart can still answer to {@code current}: a basket set aside in
 * March must not turn up as the session cart in June.
 *
 * <p>Every endpoint here requires a signed-in customer. There is no anonymous
 * form of this feature — saving a cart means being able to come back to it, and
 * a guest token cannot survive the browser it was issued to.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts/{cartId}")
class OccSaveCartController {

    /** These endpoints reach parked carts as well as the active one. */
    private static final Set<String> ACTIVE_OR_SAVED = Set.of("ACTIVE", "SAVED");
    private static final Set<String> SAVED_ONLY = Set.of("SAVED");

    private final CartService carts;
    private final CheckoutOptionsService options;
    private final OccCartResolver resolver;
    private final OccCartMapper mapper;
    private final OccAddressMapper addressMapper;
    private final StoreDirectory stores;

    OccSaveCartController(CartService carts, CheckoutOptionsService options,
                          OccCartResolver resolver, OccCartMapper mapper,
                          OccAddressMapper addressMapper, StoreDirectory stores) {
        this.carts = carts;
        this.options = options;
        this.resolver = resolver;
        this.mapper = mapper;
        this.addressMapper = addressMapper;
        this.stores = stores;
    }

    // ---------------------------------------------------------------- 3.27.4

    @PatchMapping("/save")
    OccDtos.SaveCartResult save(@PathVariable String baseSiteId, @PathVariable String userId,
                                @PathVariable String cartId,
                                @RequestParam(required = false) String saveCartName,
                                @RequestParam(required = false) String saveCartDescription,
                                @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId, ACTIVE_OR_SAVED);
        return result(carts.save(ref.id(), saveCartName, saveCartDescription));
    }

    // ---------------------------------------------------------------- 3.27.5

    @GetMapping("/savedcart")
    OccDtos.SaveCartResult one(@PathVariable String baseSiteId, @PathVariable String userId,
                               @PathVariable String cartId,
                               @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId, SAVED_ONLY);
        return result(carts.get(ref.id()));
    }

    // ---------------------------------------------------------------- 3.27.3

    @PatchMapping("/restoresavedcart")
    OccDtos.SaveCartResult restore(@PathVariable String baseSiteId, @PathVariable String userId,
                                   @PathVariable String cartId,
                                   @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId, SAVED_ONLY);
        return result(carts.restore(ref.id()));
    }

    // ---------------------------------------------------------------- 3.27.2

    @PatchMapping("/flagForDeletion")
    OccDtos.SaveCartResult flagForDeletion(@PathVariable String baseSiteId,
                                           @PathVariable String userId,
                                           @PathVariable String cartId,
                                           @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId, SAVED_ONLY);
        // Nothing is deleted here, per the contract — the save attributes are
        // stripped and the sweeper treats it like any other stale cart.
        return result(carts.flagForDeletion(ref.id()));
    }

    // ---------------------------------------------------------------- 3.27.1

    @PostMapping("/clonesavedcart")
    @ResponseStatus(HttpStatus.OK)
    OccDtos.SaveCartResult clone(@PathVariable String baseSiteId, @PathVariable String userId,
                                 @PathVariable String cartId,
                                 @RequestParam(required = false) String name,
                                 @RequestParam(required = false) String description,
                                 @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId, SAVED_ONLY);
        return result(carts.cloneSaved(ref.id(), name, description));
    }

    // ---------------------------------------------------------------- detail

    private OccDtos.SaveCartResult result(CartView cart) {
        return new OccDtos.SaveCartResult(mapper.cart(cart, deliveryMode(cart), addressMapper));
    }

    private OccDtos.DeliveryMode deliveryMode(CartView cart) {
        if (cart.deliveryModeCode() == null) return null;
        return options.deliveryOptions(cart.id()).stream()
            .filter(o -> o.code().equalsIgnoreCase(cart.deliveryModeCode())).findFirst()
            .map(o -> new OccDtos.DeliveryMode(o.code(), o.code(), null,
                OccCartMapper.price(o.cost(), cart.currency())))
            .orElse(null);
    }

    private CartDirectory.CartRef resolve(String baseSiteId, String userId, String cartId,
                                          Set<String> allowed) {
        if ("anonymous".equalsIgnoreCase(userId)) {
            // A saved cart has to be findable again, and a guest token does not
            // outlive the browser it was issued to.
            throw BusinessException.forbidden("access.denied",
                "Saving a cart requires a signed-in customer");
        }
        UUID storeId = stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
        return resolver.resolve(userId, cartId, storeId, allowed);
    }
}
