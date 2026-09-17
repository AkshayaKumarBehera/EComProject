package com.fashion.commerce.config;

import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.CommerceContextResolver.RequestSignals;
import com.fashion.commerce.store.api.StoreDirectory;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Currency;
import java.util.Locale;

/**
 * Resolves the store from the {@code X-Store} header (subdomain resolution is a
 * later refinement) and binds it for the duration of the request.
 *
 * <p>Lives in {@code app}, not {@code shared}, because it depends on
 * {@link StoreDirectory} (the {@code store} module's own read API) — and
 * {@code shared} must depend on nobody (see {@code ModuleBoundaryTest}'s
 * {@code shared_depends_on_no_business_module} rule). {@link StoreContextHolder}/
 * {@link StoreContext} themselves have no such dependency and stay in
 * {@code shared}, since the nine other call sites across the codebase that read
 * them have no reason to know a store module exists at all.
 *
 * <p>Locale and currency come from the <em>store record</em>, not from the
 * request. A browser's {@code Accept-Language} is honoured only when the store
 * actually offers that locale; otherwise the store default wins. Taking the
 * browser's word for it would write arbitrary locales onto carts and orders,
 * which fails against the locale foreign key the moment a non-configured
 * language arrives.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class StoreContextFilter implements Filter {

    static final String STORE_HEADER = "X-Store";
    /** Lets a storefront ask for a market without re-navigating; validated like everything else. */
    static final String MARKET_HEADER = "X-Market";

    private final StoreDirectory stores;
    private final CommerceContextResolver contexts;

    public StoreContextFilter(StoreDirectory stores, CommerceContextResolver contexts) {
        this.stores = stores;
        this.contexts = contexts;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        try {
            if (req instanceof HttpServletRequest http) {
                bind(http);
            }
            chain.doFilter(req, res);
        } finally {
            CommerceContextHolder.clear();   // must not leak across pooled threads
        }
    }

    private void bind(HttpServletRequest http) {
        String storeCode = http.getHeader(STORE_HEADER);

        // The explicit header keeps its existing meaning and its existing
        // precedence. Every current client sends it, and the locale it resolves
        // is still negotiated against Accept-Language exactly as before — this
        // path must not start behaving differently just because markets exist.
        if (storeCode != null && !storeCode.isBlank()) {
            stores.resolve(storeCode).ifPresent(store -> {
                Locale locale = negotiateLocale(http, store);
                CommerceContextHolder.set(CommerceContext.ofStore(store.id(), store.code(), null,
                    store.defaultCurrency(), locale.toLanguageTag()));
            });
            // An unknown code binds nothing, so the request fails with the same
            // 400 as a missing header rather than proceeding with a guessed store.
            return;
        }

        // No header: resolve the site the request was actually addressed to.
        contexts.resolve(new RequestSignals(
                http.getHeader("Host"), firstPathSegment(http.getRequestURI()), null,
                http.getHeader(MARKET_HEADER), null, null, acceptLanguage(http)))
            .ifPresent(CommerceContextHolder::set);
    }

    /** The first path segment, which selects a store on single-host deployments. */
    private static String firstPathSegment(String uri) {
        if (uri == null) return null;
        String[] parts = uri.split("/");
        for (String part : parts) {
            if (!part.isBlank()) return part;
        }
        return null;
    }

    /**
     * The browser's preferred language as a suggestion. The resolver validates it
     * against the market's supported set and ignores it when unsupported, so an
     * {@code Accept-Language: fr} cannot write a locale no store offers — the
     * same guarantee {@link #negotiateLocale} gives the header path.
     */
    private static String acceptLanguage(HttpServletRequest http) {
        Locale requested = http.getLocale();
        return requested == null ? null : requested.toLanguageTag();
    }

    private Locale negotiateLocale(HttpServletRequest http, StoreDirectory.StoreRef store) {
        Locale requested = http.getLocale();
        if (requested != null) {
            String tag = requested.toLanguageTag();
            if (stores.supportsLocale(store.id(), tag)) return Locale.forLanguageTag(tag);
        }
        return Locale.forLanguageTag(store.defaultLocale());
    }
}
