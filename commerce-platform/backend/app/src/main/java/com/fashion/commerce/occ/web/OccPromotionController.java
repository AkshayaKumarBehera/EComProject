package com.fashion.commerce.occ.web;

import com.fashion.commerce.promotion.api.PromotionCatalog;
import com.fashion.commerce.promotion.api.VoucherService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

/**
 * The promotion and voucher catalogue. Sections 3.24.1, 3.24.2 and 3.30.1.
 *
 * <p>Read-only, and scoped to the base site: a promotion published to one market
 * is not visible from another, which is what {@code promotion_store} is for.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}")
class OccPromotionController {

    private final PromotionCatalog promotions;
    private final VoucherService vouchers;
    private final StoreDirectory stores;

    OccPromotionController(PromotionCatalog promotions, VoucherService vouchers,
                           StoreDirectory stores) {
        this.promotions = promotions;
        this.vouchers = vouchers;
        this.stores = stores;
    }

    // ---------------------------------------------------------------- 3.24.1

    @GetMapping("/promotions")
    OccDtos.PromotionList list(@PathVariable String baseSiteId,
                               @RequestParam String type,
                               @RequestParam(required = false) String promotionGroup,
                               @RequestParam(defaultValue = "BASIC") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        if (!List.of("all", "product", "order").contains(type.toLowerCase(Locale.ROOT))) {
            throw BusinessException.badRequest("promotion.type_unknown",
                "type must be all, product or order");
        }
        return new OccDtos.PromotionList(
            promotions.published(site.id(), type, site.defaultLocale()).stream()
                .map(OccPromotionController::view).toList());
    }

    // ---------------------------------------------------------------- 3.24.2

    @GetMapping("/promotions/{code}")
    OccDtos.Promotion one(@PathVariable String baseSiteId, @PathVariable String code,
                          @RequestParam(defaultValue = "BASIC") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        return promotions.byCode(site.id(), code, site.defaultLocale())
            .map(OccPromotionController::view)
            .orElseThrow(() -> BusinessException.notFound("Promotion", code));
    }

    // ---------------------------------------------------------------- 3.30.1

    @GetMapping("/vouchers/{code}")
    OccDtos.Voucher voucher(@PathVariable String baseSiteId, @PathVariable String code,
                            @RequestParam(defaultValue = "BASIC") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        return vouchers.describe(site.id(), code)
            .map(v -> OccVoucherMapper.view(v, site.defaultCurrency()))
            .orElseThrow(() -> BusinessException.notFound("Voucher", code));
    }

    // ---------------------------------------------------------------- detail

    static OccDtos.Promotion view(PromotionCatalog.PromotionView p) {
        return new OccDtos.Promotion(p.code(), p.title(), p.description(),
            p.promotionType(), p.firedMessage(), p.couldFireMessage(), p.priority(),
            p.startDate() == null ? null : p.startDate().toString(),
            p.endDate() == null ? null : p.endDate().toString(),
            p.enabled());
    }

    private StoreDirectory.StoreRef site(String baseSiteId) {
        return stores.resolve(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
