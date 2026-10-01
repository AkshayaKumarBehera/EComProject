package com.fashion.commerce.storefront.web;

import com.fashion.commerce.config.StoreContextFilter;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.store.api.WebsiteDirectory;
import com.fashion.commerce.store.api.WebsiteResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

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
    private final WebsiteDirectory websiteThemes;
    private final WebsiteResolver websites;

    StoreContextController(StoreDirectory stores, WebsiteDirectory websiteThemes,
                           WebsiteResolver websites) {
        this.stores = stores;
        this.websiteThemes = websiteThemes;
        this.websites = websites;
    }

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
    StoreContextView current(@RequestParam(required = false) String path,
                             @RequestHeader(value = "Host", required = false) String host,
                             @RequestHeader(value = StoreContextFilter.STORE_HEADER,
                                            required = false) String storeHeader) {
        // Precedence, most explicit claim first:
        //
        //   1. X-Store   an operator or test naming a store outright
        //   2. ?path=    the segment the storefront is rendering, when it names
        //                a real store
        //   3. the request's resolved context — a site addressed by its own
        //      hostname
        //   4. the default site
        //
        // Path has to beat the resolved context, not follow it. On a
        // single-domain deployment the path is the selector: /us/electronics
        // and /us/apparel arrive on the same host, resolve the same website,
        // and differ only there. Context-first made every path answer as
        // whichever store that host happened to resolve.
        //
        // Note StoreContextHolder is a *view* over CommerceContextHolder rather
        // than a holder of its own, so reading both would be reading one thing
        // twice — hence X-Store is taken from the header directly.
        StoreDirectory.StoreRef ref = Optional.ofNullable(storeHeader)
            .filter(code -> !code.isBlank())
            .flatMap(stores::resolve)
            .or(() -> stores.resolveByUrlPathExactly(path))
            .or(() -> StoreContextHolder.find().map(StoreContext::storeCode).flatMap(stores::resolve))
            .or(() -> stores.resolveByUrlPath(path))
            .orElseThrow(() -> BusinessException.notFound("Store", path == null ? "default" : path));

        StoreDirectory.StoreProfile profile = stores.profile(ref.id())
            .orElseThrow(() -> BusinessException.notFound("Store", ref.code()));

        // A website may override its store's theme; most do not, and an absent
        // override inherits rather than blanking. One store can serve several
        // sites that should deliberately not look alike, which is the whole
        // reason to run a second one.
        //
        // Resolved from the host directly, not from CommerceContext. That
        // context needs a market, and market resolution can legitimately fail —
        // which is exactly why this endpoint is separate from the commerce one
        // (see the class comment). Hanging the theme off it would put the
        // pre-paint read behind a commercial lookup and leave a site with no
        // markets configured rendering somebody else's brand.
        String themeCode = CommerceContextHolder.find()
            .map(com.fashion.commerce.shared.context.CommerceContext::websiteId)
            .or(() -> websites.resolveByHost(host).map(WebsiteResolver.WebsiteRef::id))
            .flatMap(websiteThemes::themeCode)
            .orElse(profile.themeCode());

        return new StoreContextView(profile.code(), profile.name(), themeCode,
            profile.urlPath(), profile.country(), profile.defaultLocale(), profile.defaultCurrency(),
            profile.locales().stream()
                .map(l -> new LocaleOption(l.isocode(), l.name(), l.nativeName())).toList(),
            profile.currencies().stream()
                .map(c -> new CurrencyOption(c.isocode(), c.name(), c.symbol())).toList());
    }
}
