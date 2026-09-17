package com.fashion.commerce.storefront.web;

import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * What the storefront needs to know about the store it is rendering, before it
 * renders anything.
 *
 * <p>The storefront has until now held this as a hard-coded {@code MARKETS}
 * array, which meant a new store could not be added without a frontend build.
 * This is the read that replaces it, and it is the first endpoint a page calls:
 * the theme has to be resolved before first paint, or the shopper watches one
 * brand's colours repaint into another's.
 *
 * <p>Public and unauthenticated, under {@code /storefront/**} — the whole guest
 * browsing path is open, and a shopper needs the site's own identity strictly
 * before they could have obtained any token.
 */
@RestController
@RequestMapping("/storefront/v1/store-context")
class StoreContextController {

    private final StoreDirectory stores;

    StoreContextController(StoreDirectory stores) { this.stores = stores; }

    /**
     * Identity and presentation only. Deliberately not the store's commercial
     * configuration: tax mode, order process and merchant routing are decided
     * server-side, and a storefront that could read them would invite a
     * storefront that branches on them.
     */
    record StoreContextView(String storeCode, String name, String themeCode, String urlPath,
                            String country, String defaultLocale, String defaultCurrency,
                            List<LocaleOption> locales, List<CurrencyOption> currencies) {}

    record LocaleOption(String code, String name, String nativeName) {}
    record CurrencyOption(String code, String name, String symbol) {}

    record SiteOption(String storeCode, String name, String urlPath,
                      String defaultCurrency, boolean isDefault) {}

    /**
     * Every storefront a shopper can switch to. Read alongside the context at
     * bootstrap, because the site switcher is in the header of the first page.
     */
    @GetMapping("/sites")
    List<SiteOption> sites() {
        return stores.sites().stream()
            .map(s -> new SiteOption(s.storeCode(), s.name(), s.urlPath(),
                s.defaultCurrency(), s.isDefault()))
            .toList();
    }

    /**
     * @param path the URL's first segment — {@code /electronics/c/laptops} sends
     *        {@code electronics}. Optional, and resolution falls back to the
     *        default store, because this is the one call a storefront makes
     *        before it knows which store it is: requiring {@code X-Store} here
     *        would be circular.
     *
     *        <p>{@code X-Store} still wins when present, so an operator or a
     *        test can ask for a specific store directly without inventing a URL
     *        for it.
     */
    @GetMapping
    StoreContextView current(@RequestParam(required = false) String path) {
        StoreDirectory.StoreRef ref = StoreContextHolder.find()
            .map(StoreContext::storeCode)
            .flatMap(stores::resolve)
            .or(() -> stores.resolveByUrlPath(path))
            .orElseThrow(() -> BusinessException.notFound("Store", path == null ? "default" : path));

        StoreDirectory.StoreProfile profile = stores.profile(ref.id())
            .orElseThrow(() -> BusinessException.notFound("Store", ref.code()));

        return new StoreContextView(profile.code(), profile.name(), profile.themeCode(),
            profile.urlPath(), profile.country(), profile.defaultLocale(), profile.defaultCurrency(),
            profile.locales().stream()
                .map(l -> new LocaleOption(l.isocode(), l.name(), l.nativeName())).toList(),
            profile.currencies().stream()
                .map(c -> new CurrencyOption(c.isocode(), c.name(), c.symbol())).toList());
    }
}
