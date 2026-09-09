package com.fashion.commerce.occ.web;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * The lines in a cart. Sections 3.6.1 and 3.10.6–3.10.10.
 *
 * <p>Entry numbers are positions, counted from zero and reassigned whenever a
 * line is removed — OOTB behaves the same way. That makes them safe to render
 * and unsafe to store: a client that holds one across a mutation is holding a
 * reference to whatever line moved into that slot.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts/{cartId}/entries")
class OccCartEntryController {

    private final CartService carts;
    private final OccCartResolver resolver;
    private final OccCartMapper mapper;
    private final ProductQueryService products;
    private final StoreDirectory stores;

    OccCartEntryController(CartService carts, OccCartResolver resolver, OccCartMapper mapper,
                           ProductQueryService products, StoreDirectory stores) {
        this.carts = carts;
        this.resolver = resolver;
        this.mapper = mapper;
        this.products = products;
        this.stores = stores;
    }

    // ----------------------------------------------------------------- 3.6.1

    @GetMapping
    OccDtos.OrderEntryList list(@PathVariable String baseSiteId, @PathVariable String userId,
                                @PathVariable String cartId,
                                @RequestParam(defaultValue = "DEFAULT") String fields) {
        return new OccDtos.OrderEntryList(mapper.entries(cart(baseSiteId, userId, cartId)));
    }

    // ---------------------------------------------------------------- 3.10.6

    @PostMapping
    OccDtos.CartModification add(@PathVariable String baseSiteId, @PathVariable String userId,
                                 @PathVariable String cartId,
                                 @RequestBody OccDtos.OrderEntry entry,
                                 @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        UUID variantId = requireVariant(entry);
        int requested = quantity(entry, 1);

        CartView updated = carts.addEntry(ref.id(), variantId, requested);
        return applied(updated, variantId, requested);
    }

    // ---------------------------------------------------------------- 3.10.7

    @GetMapping("/{entryNumber}")
    OccDtos.OrderEntry one(@PathVariable String baseSiteId, @PathVariable String userId,
                           @PathVariable String cartId, @PathVariable int entryNumber,
                           @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartView cart = cart(baseSiteId, userId, cartId);
        return mapper.entry(entryNumber, lineAt(cart, entryNumber), cart.currency());
    }

    // ---------------------------------------------------------------- 3.10.8

    /**
     * Full replacement of the line, per the contract: what is not sent is reset.
     *
     * <p>An omitted quantity therefore means one, not "leave it as it was" —
     * which is the difference from PATCH below and the reason both exist.
     */
    @PutMapping("/{entryNumber}")
    OccDtos.CartModification replace(@PathVariable String baseSiteId, @PathVariable String userId,
                                     @PathVariable String cartId, @PathVariable int entryNumber,
                                     @RequestBody OccDtos.OrderEntry entry,
                                     @RequestParam(defaultValue = "DEFAULT") String fields) {
        return update(baseSiteId, userId, cartId, entryNumber, quantity(entry, 1));
    }

    // --------------------------------------------------------------- 3.10.10

    /** Partial update: an omitted quantity leaves the line's quantity alone. */
    @PatchMapping("/{entryNumber}")
    OccDtos.CartModification patch(@PathVariable String baseSiteId, @PathVariable String userId,
                                   @PathVariable String cartId, @PathVariable int entryNumber,
                                   @RequestBody OccDtos.OrderEntry entry,
                                   @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        CartView cart = carts.get(ref.id());
        int current = lineAt(cart, entryNumber).quantity();
        return update(baseSiteId, userId, cartId, entryNumber, quantity(entry, current));
    }

    // ---------------------------------------------------------------- 3.10.9

    @DeleteMapping("/{entryNumber}")
    @ResponseStatus(HttpStatus.OK)
    void remove(@PathVariable String baseSiteId, @PathVariable String userId,
                @PathVariable String cartId, @PathVariable int entryNumber) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        CartView cart = carts.get(ref.id());
        carts.removeEntry(ref.id(), lineAt(cart, entryNumber).variantId());
    }

    // ---------------------------------------------------------------- detail

    private OccDtos.CartModification update(String baseSiteId, String userId, String cartId,
                                            int entryNumber, int quantity) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        CartView cart = carts.get(ref.id());
        UUID variantId = lineAt(cart, entryNumber).variantId();

        CartView updated = carts.updateQuantity(ref.id(), variantId, quantity);
        if (quantity <= 0) {
            // The line is gone, so there is no entry to describe. OOTB reports
            // the removal as a successful modification of quantity zero.
            return mapper.modification("success", 0, 0, null, "Entry removed");
        }
        return applied(updated, variantId, quantity);
    }

    /**
     * Reports what the cart actually holds, not what was asked for.
     *
     * <p>The two differ whenever a line was already present — adding two of
     * something that is already there leaves three, and a client that assumed
     * its request was applied verbatim would render the wrong number.
     */
    private OccDtos.CartModification applied(CartView cart, UUID variantId, int requested) {
        List<CartView.CartLine> lines = cart.lines();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).variantId().equals(variantId)) {
                return mapper.modification("success", requested, lines.get(i).quantity(),
                    mapper.entry(i, lines.get(i), cart.currency()), null);
            }
        }
        return mapper.modification("unavailable", requested, 0, null,
            "This item could not be added");
    }

    private CartView.CartLine lineAt(CartView cart, int entryNumber) {
        List<CartView.CartLine> lines = cart.lines();
        if (entryNumber < 0 || entryNumber >= lines.size()) {
            throw BusinessException.notFound("CartEntry", entryNumber);
        }
        return lines.get(entryNumber);
    }

    /**
     * OOTB names a SKU by {@code product.code}. This platform sells variants, so
     * the code may name either a variant or a style; a style is only accepted
     * when it has exactly one variant, because picking a size on the customer's
     * behalf is not something an API should do quietly.
     */
    private UUID requireVariant(OccDtos.OrderEntry entry) {
        String code = entry == null || entry.product() == null ? null : entry.product().code();
        if (code == null || code.isBlank()) {
            throw BusinessException.badRequest("cart.product_required",
                "product.code is required");
        }
        return products.findVariantByCode(code)
            .map(VariantSummary::id)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    private int quantity(OccDtos.OrderEntry entry, int fallback) {
        if (entry == null || entry.quantity() == null) return fallback;
        return entry.quantity().intValue();
    }

    private CartView cart(String baseSiteId, String userId, String cartId) {
        return carts.get(resolve(baseSiteId, userId, cartId).id());
    }

    private CartDirectory.CartRef resolve(String baseSiteId, String userId, String cartId) {
        return resolver.resolve(userId, cartId, stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId)));
    }
}
