package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.promotion.api.PromotionCatalog;
import com.fashion.commerce.promotion.api.VoucherService;
import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Promotions and vouchers on a cart. Sections 3.9.1–3.9.7.
 *
 * <p>Two halves with very different standing. Vouchers are a customer-facing
 * mechanism: the customer types a code, and the code carries its own validity
 * window, redemption caps and conditions. Promotions are not — they fire when a
 * cart meets their conditions, and nobody chooses them.
 *
 * <p>That is why 3.9.1 and 3.9.4 are refused here rather than implemented. See
 * {@link #enable} for the reasoning; the contract itself notes these were built
 * for the previous promotions engine.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts/{cartId}")
class OccCartPromotionController {

    private final CartService carts;
    private final VoucherService vouchers;
    private final PromotionCatalog promotions;
    private final OccCartResolver resolver;
    private final StoreDirectory stores;

    OccCartPromotionController(CartService carts, VoucherService vouchers,
                               PromotionCatalog promotions, OccCartResolver resolver,
                               StoreDirectory stores) {
        this.carts = carts;
        this.vouchers = vouchers;
        this.promotions = promotions;
        this.resolver = resolver;
        this.stores = stores;
    }

    // ------------------------------------------------------------ 3.9.1/3.9.4

    /**
     * Refused, deliberately.
     *
     * <p>This endpoint lets a caller name any promotion and switch it on for
     * their own cart. There is no parameter that constrains <em>which</em>
     * promotion, and the caller is the customer — so implementing it as written
     * is a self-service discount: anyone could enable a staff or clearance
     * promotion on their own basket, including ones marked
     * {@code exclude_from_display} precisely because they are not public.
     *
     * <p>In this platform a promotion fires because the cart satisfies its
     * conditions, and a customer-supplied discount is a <em>voucher</em> — which
     * carries a code, a window and redemption caps. That is the supported path,
     * and it is what the message points at.
     */
    @PostMapping("/promotions")
    void enable(@PathVariable String baseSiteId, @PathVariable String userId,
                @PathVariable String cartId, @RequestParam String promotionId) {
        resolve(baseSiteId, userId, cartId);
        throw BusinessException.forbidden("promotion.not_customer_selectable",
            "Promotions apply automatically when a cart qualifies. "
          + "To use a discount code, apply it as a voucher.");
    }

    @DeleteMapping("/promotions/{promotionId}")
    void disable(@PathVariable String baseSiteId, @PathVariable String userId,
                 @PathVariable String cartId, @PathVariable String promotionId) {
        resolve(baseSiteId, userId, cartId);
        throw BusinessException.forbidden("promotion.not_customer_selectable",
            "Promotions apply automatically when a cart qualifies. "
          + "To remove a discount code, remove the voucher.");
    }

    // ------------------------------------------------------------ 3.9.2/3.9.3

    @GetMapping("/promotions")
    OccDtos.PromotionResultList applied(@PathVariable String baseSiteId,
                                        @PathVariable String userId,
                                        @PathVariable String cartId,
                                        @RequestParam(defaultValue = "DEFAULT") String fields) {
        return new OccDtos.PromotionResultList(results(baseSiteId, userId, cartId, null));
    }

    @GetMapping("/promotions/{promotionId}")
    OccDtos.PromotionResultList appliedOne(@PathVariable String baseSiteId,
                                           @PathVariable String userId,
                                           @PathVariable String cartId,
                                           @PathVariable String promotionId,
                                           @RequestParam(defaultValue = "DEFAULT") String fields) {
        List<OccDtos.PromotionResult> results = results(baseSiteId, userId, cartId, promotionId);
        if (results.isEmpty()) throw BusinessException.notFound("Promotion", promotionId);
        // A list even for one promotion — the contract returns PromotionResultList
        // from both, because a promotion can fire more than once on a cart.
        return new OccDtos.PromotionResultList(results);
    }

    // ------------------------------------------------------------------ 3.9.5

    @PostMapping("/vouchers")
    @ResponseStatus(HttpStatus.OK)
    void applyVoucher(@PathVariable String baseSiteId, @PathVariable String userId,
                      @PathVariable String cartId, @RequestParam String voucherId) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, site.id());
        CartView cart = carts.get(ref.id());

        vouchers.apply(ref.id(), site.id(), ref.customerId(), voucherId, cart.subtotal());
        // Re-priced immediately: a client that reads the cart next must see the
        // discount, and leaving the totals stale is how a customer is shown a
        // price that is about to change under them.
        carts.touch(ref.id());
    }

    // ------------------------------------------------------------------ 3.9.6

    @GetMapping("/vouchers")
    OccDtos.VoucherList vouchers(@PathVariable String baseSiteId, @PathVariable String userId,
                                 @PathVariable String cartId,
                                 @RequestParam(defaultValue = "DEFAULT") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, site.id());
        CartView cart = carts.get(ref.id());

        return new OccDtos.VoucherList(vouchers.applied(ref.id(), cart.subtotal()).stream()
            .map(v -> OccVoucherMapper.view(v, cart.currency())).toList());
    }

    // ------------------------------------------------------------------ 3.9.7

    @DeleteMapping("/vouchers/{voucherId}")
    @ResponseStatus(HttpStatus.OK)
    void removeVoucher(@PathVariable String baseSiteId, @PathVariable String userId,
                       @PathVariable String cartId, @PathVariable String voucherId) {
        CartDirectory.CartRef ref = resolve(baseSiteId, userId, cartId);
        vouchers.remove(ref.id(), voucherId);
        carts.touch(ref.id());
    }

    // ---------------------------------------------------------------- detail

    private List<OccDtos.PromotionResult> results(String baseSiteId, String userId,
                                                  String cartId, String promotionCode) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, site.id());
        CartView cart = carts.get(ref.id());

        return vouchers.firedFor(ref.id(), site.id(), cart.subtotal()).stream()
            .filter(f -> promotionCode == null || promotionCode.equalsIgnoreCase(f.promotionCode()))
            .map(f -> new OccDtos.PromotionResult(
                f.firedMessage() == null
                    ? "You saved " + com.fashion.commerce.occ.OccProductMapper.formatted(f.amount())
                    : f.firedMessage(),
                0,
                promotions.byCode(site.id(), f.promotionCode(), site.defaultLocale())
                    .map(OccPromotionController::view).orElse(null)))
            .toList();
    }

    private CartDirectory.CartRef resolve(String baseSiteId, String userId, String cartId) {
        return resolver.resolve(userId, cartId, site(baseSiteId).id());
    }

    private StoreDirectory.StoreRef site(String baseSiteId) {
        return stores.resolve(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
