package com.fashion.commerce.storefront.web;

import com.fashion.commerce.config.StoreContextFilter;
import com.fashion.commerce.sales.api.CartMarketChangeService;
import com.fashion.commerce.sales.api.CartMarketChangeService.LineChange;
import com.fashion.commerce.sales.api.CartMarketChangeService.MarketChangeResult;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.CustomerSelection;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import com.fashion.commerce.store.api.MarketResolver;
import com.fashion.commerce.store.api.MarketResolver.MarketRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * The commerce context the storefront renders in, and the one place a shopper
 * changes it.
 *
 * <p>Distinct from {@code StoreContextController}, which answers "which brand is
 * this" — theme, logo, site switcher. This answers "what am I buying under":
 * market, country, currency, language, and what else is on offer. The two are
 * separate because the first is presentation resolved before first paint and the
 * second is commercial configuration that changes prices; merging them would put
 * the theme behind a market resolution that can legitimately fail.
 *
 * <h2>Nothing here is trusted (§43)</h2>
 *
 * The request names a market, a currency and a language; none of them is
 * adopted because it was asked for. The market must be a live market of the
 * website the <em>host</em> resolved — not one named in the body — and the
 * currency and language must be in that market's supported sets. A selection
 * that fails is refused with the supported set, never silently applied and never
 * silently ignored.
 *
 * <p>Public and unauthenticated: a guest picks their market before they could
 * hold any token.
 */
@RestController
@RequestMapping("/storefront/v1/context")
class CommerceContextController {

    private final MarketResolver markets;
    private final EffectiveCommerceConfigurationResolver configuration;
    private final CartMarketChangeService cartMarkets;

    CommerceContextController(MarketResolver markets,
                              EffectiveCommerceConfigurationResolver configuration,
                              CartMarketChangeService cartMarkets) {
        this.markets = markets;
        this.configuration = configuration;
        this.cartMarkets = cartMarkets;
    }

    /** One option in the market switcher, with what picking it would mean. */
    record MarketOption(String code, String name, String urlPrefix, boolean isDefault, String country,
                        String currency, List<String> countries) {}

    /**
     * @param headers what the storefront must send on subsequent requests for
     *        this context to stick. Returned explicitly rather than left for the
     *        client to infer, because a client that guesses the header names is
     *        a client that silently drops the shopper's selection.
     */
    record ContextView(String storeCode, String marketCode, String marketUrlPrefix,
                       String country, String currency,
                       String language, List<String> supportedCurrencies,
                       List<String> supportedLanguages, List<String> supportedCountries,
                       List<MarketOption> markets, SelectionHeaders headers) {}

    record SelectionHeaders(String market, String currency, String language, String country) {
        static final SelectionHeaders NAMES = new SelectionHeaders(
            StoreContextFilter.MARKET_HEADER, StoreContextFilter.CURRENCY_HEADER,
            StoreContextFilter.LANGUAGE_HEADER, StoreContextFilter.COUNTRY_HEADER);
    }

    /** What a shopper asked to change. Any field may be null, meaning "leave it". */
    record ContextSelection(@Size(max = 40) String marketCode,
                            @Size(max = 8) String currency,
                            @Size(max = 16) String language,
                            @Size(max = 2) String country,
                            UUID cartId) {}

    /** What the switch did to the cart, when there was one and the market moved. */
    record CartImpact(UUID cartId, String fromCurrency, String toCurrency,
                      boolean requiresConfirmation, List<CartLine> lines) {}

    record CartLine(UUID cartEntryId, String sku, String outcome,
                    BigDecimal previousAmount, BigDecimal newAmount, int availableQuantity) {}

    record ContextChanged(ContextView context, CartImpact cart) {}

    @GetMapping
    ContextView current() {
        return view(require(), CustomerSelection.NONE);
    }

    /**
     * Applies a selection and reports what it changed.
     *
     * <p>A PUT rather than a GET with parameters because of the cart: moving
     * market reprices an existing cart, and that is a write the shopper has to
     * be shown. Without a cart the call is a validation — it tells the storefront
     * whether the selection is real before the storefront starts sending it.
     */
    @PutMapping
    ContextChanged select(@RequestBody @Valid ContextSelection selection) {
        CommerceContext context = require();
        if (!context.hasMarket()) {
            // The legacy X-Store path can read a context but cannot change one:
            // there is no website to validate a market against, and inventing one
            // here would be exactly the unvalidated selection §43 forbids.
            throw BusinessException.unprocessable("context.not_market_aware",
                "This site is not market-aware; there is nothing to select");
        }
        ContextSelection asked = selection == null
            ? new ContextSelection(null, null, null, null, null) : selection;

        MarketRef target = resolveTarget(context, asked.marketCode());
        CustomerSelection customer =
            new CustomerSelection(blankToNull(asked.currency()), blankToNull(asked.language()),
                blankToNull(asked.country()));

        EffectiveConfiguration effective = configuration.resolve(target.websiteMarketId(), customer);
        reject(customer.currency(), effective.currency().value(), effective.supportedCurrencies(),
            "currency");
        reject(customer.language(), effective.language().value(), effective.supportedLanguages(),
            "language");
        reject(customer.country(), effective.country().value(), effective.supportedCountries(),
            "country");

        // Market id alone is not the pricing context: one market may serve
        // several countries and currencies. Reprice whenever any commercial
        // dimension changed, while avoiding a no-op confirmation prompt.
        CartImpact impact = null;
        boolean contextChanged = !target.websiteMarketId().equals(context.websiteMarketId())
            || !effective.country().value().equalsIgnoreCase(context.country())
            || !effective.currency().value().equalsIgnoreCase(context.currency());
        if (asked.cartId() != null && contextChanged) {
            impact = impactOf(cartMarkets.changeMarket(asked.cartId(), target.websiteMarketId(),
                effective.country().value(), effective.currency().value()));
        }

        return new ContextChanged(view(context, target, effective), impact);
    }

    /**
     * The market the shopper asked for, checked against <em>this website's</em>
     * live markets.
     *
     * <p>The website comes from the resolved context — the host — never from the
     * body. That is what stops a market code belonging to another website from
     * being reached by naming it.
     */
    private MarketRef resolveTarget(CommerceContext context, String marketCode) {
        List<MarketRef> available = markets.availableMarkets(context.websiteId());
        if (marketCode == null || marketCode.isBlank()) {
            return available.stream()
                .filter(m -> m.websiteMarketId().equals(context.websiteMarketId()))
                .findFirst()
                // The context's own market is normally in the list; if it is not,
                // the market was archived mid-session and the default is the
                // honest answer rather than an error the shopper cannot act on.
                .orElseGet(() -> available.stream().findFirst().orElseThrow(
                    () -> BusinessException.unprocessable("context.no_market",
                        "This site has no market available")));
        }
        return available.stream()
            .filter(m -> m.marketCode().equalsIgnoreCase(marketCode.trim()))
            .findFirst()
            .orElseThrow(() -> BusinessException.unprocessable("context.market_unavailable",
                "'" + marketCode + "' is not a market of this site"));
    }

    /**
     * A selection that did not survive resolution is an error, not a silent
     * fallback.
     *
     * <p>The resolver's own rule — skip an unsupported preference and inherit —
     * is right for a stale preference arriving on an ordinary page request. It is
     * wrong here: the shopper just clicked the thing. Telling them it worked
     * while showing them a different currency is how a customer ends up
     * convinced the site is broken.
     */
    private static void reject(String asked, String resolved, List<String> supported, String what) {
        if (asked == null || asked.equalsIgnoreCase(resolved)) return;
        throw BusinessException.unprocessable("context." + what + "_unsupported",
            "This market does not offer " + what + " '" + asked + "'. Available: "
                + String.join(", ", supported));
    }

    private ContextView view(CommerceContext context, CustomerSelection selection) {
        if (!context.hasMarket()) {
            // The legacy X-Store path resolves a store and no market. It gets a
            // context it can render rather than a 404: those clients predate
            // markets and must keep working exactly as they did.
            return new ContextView(context.storeCode(), null, null, context.country(), context.currency(),
                context.language(), List.of(), List.of(), List.of(), List.of(),
                SelectionHeaders.NAMES);
        }
        return view(context, null, configuration.resolve(context.websiteMarketId(), selection));
    }

    private ContextView view(CommerceContext context, MarketRef market,
                             EffectiveConfiguration effective) {
        MarketRef resolvedMarket = market != null ? market : markets.availableMarkets(context.websiteId())
            .stream().filter(candidate -> candidate.marketCode().equalsIgnoreCase(effective.marketCode()))
            .findFirst().orElse(null);
        return new ContextView(context.storeCode(), effective.marketCode(),
            resolvedMarket == null ? effective.marketCode().toLowerCase() : resolvedMarket.urlPrefix(),
            effective.country().value(), effective.currency().value(), effective.language().value(),
            effective.supportedCurrencies(), effective.supportedLanguages(),
            effective.supportedCountries(), options(context.websiteId()), SelectionHeaders.NAMES);
    }

    /**
     * The switcher's options, each resolved so the shopper sees the currency they
     * would be quoted in before they commit to the switch.
     *
     * <p>One resolution per market. Markets per website are few, and §38's cache
     * sits under the resolver rather than here — a cache in the controller would
     * be a second place where stale configuration could be served.
     */
    private List<MarketOption> options(UUID websiteId) {
        return markets.availableMarkets(websiteId).stream()
            .map(market -> {
                EffectiveConfiguration effective = configuration.resolve(market.websiteMarketId());
                return new MarketOption(market.marketCode(), market.marketName(), market.urlPrefix(),
                    market.isDefault(),
                    effective.country().value(), effective.currency().value(),
                    effective.supportedCountries());
            })
            .toList();
    }

    private static CartImpact impactOf(MarketChangeResult result) {
        return new CartImpact(result.cartId(), result.fromCurrency(), result.toCurrency(),
            result.requiresConfirmation(),
            result.changes().stream().map(CommerceContextController::line).toList());
    }

    private static CartLine line(LineChange change) {
        return new CartLine(change.cartEntryId(), change.sku(), change.outcome().name(),
            change.previousAmount(), change.newAmount(), change.availableQuantity());
    }

    /**
     * @throws BusinessException 400 when nothing identified a site. Refusing is
     *         the point: serving a guessed store's prices is worse than an error.
     */
    private static CommerceContext require() {
        return CommerceContextHolder.find().orElseThrow(() -> BusinessException.badRequest(
            "context.unresolved", "No site could be resolved for this request"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
