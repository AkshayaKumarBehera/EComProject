package com.fashion.commerce.shared.context;

import com.fashion.commerce.shared.store.StoreDirectory;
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

    private final StoreDirectory stores;

    public StoreContextFilter(StoreDirectory stores) { this.stores = stores; }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        try {
            if (req instanceof HttpServletRequest http) {
                bind(http);
            }
            chain.doFilter(req, res);
        } finally {
            StoreContextHolder.clear();   // must not leak across pooled threads
        }
    }

    private void bind(HttpServletRequest http) {
        String storeCode = http.getHeader(STORE_HEADER);
        if (storeCode == null || storeCode.isBlank()) return;

        // An unknown code binds nothing, so the request fails with the same
        // 400 as a missing header rather than proceeding with a guessed store.
        stores.resolve(storeCode).ifPresent(store -> {
            Locale locale = negotiateLocale(http, store);
            StoreContextHolder.set(new StoreContext(store.code(), locale,
                Currency.getInstance(store.defaultCurrency())));
        });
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
