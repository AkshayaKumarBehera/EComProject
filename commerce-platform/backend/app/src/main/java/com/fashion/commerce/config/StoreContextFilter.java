package com.fashion.commerce.config;

import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.CommerceContextResolver.RequestSignals;
import com.fashion.commerce.store.api.StoreDirectory;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Locale;

/**
 * Resolves the site a request is addressed to, and binds it for the request's
 * duration.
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

    public static final String STORE_HEADER = "X-Store";
    /** Lets a storefront ask for a market without re-navigating; validated like everything else. */
    public static final String MARKET_HEADER = "X-Market";
    /**
     * The shopper's own currency and language choices.
     *
     * <p>Separate headers rather than a cookie, for the reason the storefront's
     * own context service already gives: a cookie would serve different prices
     * from the same URL, which breaks every shared cache in front of the app.
     * Both are candidates, not commands — the resolver checks each against what
     * the market actually offers and falls back when it does not.
     */
    public static final String CURRENCY_HEADER = "X-Currency";
    public static final String LANGUAGE_HEADER = "X-Language";
    /** Country is URL-scoped and validated against the resolved market. */
    public static final String COUNTRY_HEADER = "X-Country";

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
                try {
                    bind(http);
                } catch (BusinessException refused) {
                    // Written here rather than thrown on. This filter runs ahead
                    // of the DispatcherServlet, so @ControllerAdvice never sees
                    // it — an exception escaping would reach the client as a 500,
                    // reporting a caller's contradictory request as a server
                    // fault. Same shape as RateLimitFilter's own refusal.
                    reject((HttpServletResponse) res, refused);
                    return;
                }
            }
            chain.doFilter(req, res);
        } finally {
            CommerceContextHolder.clear();   // must not leak across pooled threads
        }
    }

    private static void reject(HttpServletResponse response, BusinessException refused)
            throws IOException {
        response.setStatus(refused.getStatus().value());
        response.setContentType("application/problem+json");
        response.getWriter().write(
            "{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\",\"code\":\"%s\"}"
                .formatted(refused.getCode(), refused.getStatus().value(),
                    refused.getMessage(), refused.getCode()));
    }

    /**
     * One resolution for every request, whatever identified the site.
     *
     * <p>The resolver decides the precedence: host, then path prefix, then the
     * {@code X-Store} header. Where a site resolves, {@code X-Store} is checked
     * as a <em>constraint</em> — a header naming a store that does not own the
     * resolved site is refused rather than allowed to switch scope.
     *
     * <p>An unresolvable request binds nothing, so it fails with the same 400 as
     * a missing header rather than proceeding with a guessed store.
     */
    private void bind(HttpServletRequest http) {
        contexts.resolve(new RequestSignals(
                http.getHeader("Host"), firstPathSegment(http.getRequestURI()),
                storeCode(http), http.getHeader(MARKET_HEADER), null,
                http.getHeader(CURRENCY_HEADER), languageSelection(http),
                http.getHeader(COUNTRY_HEADER)))
            .map(context -> context.hasMarket() ? context : negotiateStoreLocale(http, context))
            .ifPresent(CommerceContextHolder::set);
    }

    /**
     * The store this request names: the header, or an OCC URL's own base site.
     *
     * <p>OCC clients identify the site in the path rather than in a header, so
     * without this no context binds for {@code /occ/**} at all — every one of
     * those endpoints resolved a store for itself and no market ever, which left
     * a whole API surface pricing outside the market model.
     *
     * <p>Resolving it here rather than in each OCC controller means they all gain
     * the market together, and {@code X-Market} works on them for free.
     */
    private static String storeCode(HttpServletRequest http) {
        String header = http.getHeader(STORE_HEADER);
        if (header != null && !header.isBlank()) return header;
        return occBaseSite(http.getRequestURI());
    }

    /**
     * The {@code baseSiteId} from {@code /occ/v2/{baseSiteId}/…}.
     *
     * <p>Matched by position and prefix rather than by pattern, because it must
     * agree exactly with what the OCC controllers are mapped on. A looser match
     * would bind one store's context to another store's request.
     */
    private static String occBaseSite(String uri) {
        if (uri == null) return null;
        String[] parts = uri.split("/");
        // ["", "occ", "v2", baseSiteId, …]
        if (parts.length < 4 || !"occ".equals(parts[1]) || !"v2".equals(parts[2])) return null;
        return parts[3].isBlank() ? null : parts[3];
    }

    /**
     * Accept-Language negotiation for the store-only path, exactly as this filter
     * has always done it.
     *
     * <p>Applies only where there is no market: with one, the language is already
     * a resolved value from the configuration chain, and re-negotiating it here
     * would let a browser preference overrule a market's own supported set — the
     * unvalidated locale this filter was written to prevent.
     */
    private CommerceContext negotiateStoreLocale(HttpServletRequest http, CommerceContext context) {
        Locale requested = http.getLocale();
        if (requested == null) return context;
        String tag = requested.toLanguageTag();
        if (!stores.supportsLocale(context.storeId(), tag)) return context;
        return CommerceContext.ofStore(context.storeId(), context.storeCode(), null,
            context.currency(), tag);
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
     * A deliberate choice outranks a browser preference.
     *
     * <p>{@code Accept-Language} is what the shopper's device was configured
     * with; {@code X-Language} is what they picked in the switcher. Letting the
     * device win would make the language selector appear to do nothing on the
     * next request, which is the bug that makes shoppers click it repeatedly.
     */
    private static String languageSelection(HttpServletRequest http) {
        String chosen = http.getHeader(LANGUAGE_HEADER);
        return chosen != null && !chosen.isBlank() ? chosen : acceptLanguage(http);
    }

    /**
     * The browser's preferred language as a suggestion. The resolver validates it
     * against the market's supported set and ignores it when unsupported, so an
     * {@code Accept-Language: fr} cannot write a locale no store offers — the
     * same guarantee {@link #negotiateStoreLocale} gives the store-only path.
     */
    private static String acceptLanguage(HttpServletRequest http) {
        Locale requested = http.getLocale();
        return requested == null ? null : requested.toLanguageTag();
    }
}
