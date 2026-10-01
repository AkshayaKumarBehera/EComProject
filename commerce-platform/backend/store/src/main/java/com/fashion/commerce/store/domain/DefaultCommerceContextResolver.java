package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.CustomerSelection;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import com.fashion.commerce.store.api.MarketResolver;
import com.fashion.commerce.store.api.MarketResolver.MarketCandidates;
import com.fashion.commerce.store.api.StoreDirectory;
import com.fashion.commerce.store.api.WebsiteResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
class DefaultCommerceContextResolver implements CommerceContextResolver {

    private static final Logger log = LoggerFactory.getLogger(DefaultCommerceContextResolver.class);

    private final WebsiteResolver websites;
    private final MarketResolver markets;
    private final EffectiveCommerceConfigurationResolver configuration;
    private final StoreDirectory stores;

    DefaultCommerceContextResolver(WebsiteResolver websites, MarketResolver markets,
                                   EffectiveCommerceConfigurationResolver configuration,
                                   StoreDirectory stores) {
        this.websites = websites;
        this.markets = markets;
        this.configuration = configuration;
        this.stores = stores;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CommerceContext> resolve(RequestSignals signals) {
        if (signals == null) return Optional.empty();

        // Host first, then path, then the legacy header.
        //
        // X-Store used to win outright, which meant a store owning several
        // websites resolved no website at all — the header names a store, and
        // nothing below it could be chosen. The domain the customer actually
        // typed is the better evidence, and making it authoritative is what
        // lets one store run several sites without losing its markets.
        Optional<WebsiteResolver.WebsiteRef> site = websites.resolveByHost(signals.host())
            .or(() -> websites.resolveByPathPrefix(signals.pathPrefix()));

        if (site.isPresent()) {
            // X-Store is now a constraint, not a selector. A request whose host
            // resolves one store while its header names another is not a request
            // to reinterpret — it is a client and a deployment disagreeing about
            // scope, and quietly picking either one is how a shopper ends up
            // reading another brand's catalogue.
            requireStoreMatches(site.get(), signals.storeCode());
            return resolveMarket(site.get(), signals);
        }
        return resolveByStoreCode(signals);
    }

    /**
     * @throws BusinessException 400 when {@code X-Store} names a different store
     *         from the one the host resolved. Deliberately a refusal rather than
     *         a precedence rule: both values came from the caller, and there is
     *         no way to tell which one is the mistake.
     */
    private void requireStoreMatches(WebsiteResolver.WebsiteRef site, String storeCode) {
        if (storeCode == null || storeCode.isBlank()) return;
        boolean matches = stores.byId(site.storeId())
            .map(StoreDirectory.StoreRef::code)
            .filter(code -> code.equalsIgnoreCase(storeCode.trim()))
            .isPresent();
        if (!matches) {
            log.warn("X-Store '{}' does not own website {}; refusing rather than switching scope",
                storeCode, site.code());
            throw BusinessException.badRequest("context.store_mismatch",
                "The requested store does not own this site");
        }
    }


    private Optional<CommerceContext> resolveMarket(WebsiteResolver.WebsiteRef site,
                                                    RequestSignals signals) {
        Optional<MarketResolver.MarketRef> market = marketFor(site, signals);

        if (market.isEmpty()) {
            // A live website with no live market is a configuration gap, not a
            // request error — worth a log line, because nobody will notice it
            // from the 400 the customer receives.
            log.warn("Website {} resolved from host but has no active market", site.code());
            return Optional.empty();
        }

        EffectiveConfiguration effective = configuration.resolve(market.get().websiteMarketId(),
            new CustomerSelection(signals.currencySelection(), signals.languageSelection(),
                signals.countrySelection()));

        return Optional.of(new CommerceContext(
            site.storeId(), site.id(), market.get().marketId(),
            market.get().websiteMarketId(), site.channelId(), null, null,
            storeCodeOf(site), site.code(), market.get().marketCode(),
            effective.country().value(), effective.currency().value(), effective.language().value()));
    }

    /**
     * A country in the public URL chooses the WebsiteMarket that serves it.
     * This intentionally outranks a stored market header: following a shared
     * {@code /us/apparel} link must not remain in INDIA because that happened to
     * be the shopper's previous selection.
     */
    private Optional<MarketResolver.MarketRef> marketFor(WebsiteResolver.WebsiteRef site,
                                                          RequestSignals signals) {
        String country = signals.countrySelection();
        if (country != null && !country.isBlank()) {
            String requested = country.trim();
            java.util.List<MarketResolver.MarketRef> byCountry = markets.availableMarkets(site.id()).stream()
                .filter(candidate -> candidate.countries().stream()
                    .anyMatch(supported -> supported.equalsIgnoreCase(requested)))
                .toList();
            // Preserve an explicit/saved market only inside the country named by
            // the URL. This supports two markets serving one country without
            // allowing an INDIA preference to override /us/apparel.
            for (String preference : java.util.stream.Stream.of(
                    signals.marketSelection(), signals.customerMarketPreference())
                    .filter(value -> value != null && !value.isBlank()).toList()) {
                Optional<MarketResolver.MarketRef> preferred = byCountry.stream()
                    .filter(candidate -> candidate.marketCode().equalsIgnoreCase(preference.trim())
                        || candidate.urlPrefix().equalsIgnoreCase(preference.trim()))
                    .findFirst();
                if (preferred.isPresent()) return preferred;
            }
            if (!byCountry.isEmpty()) return Optional.of(byCountry.get(0));
        }
        return markets.resolve(site.id(),
            new MarketCandidates(signals.marketSelection(), signals.customerMarketPreference(), null));
    }

    /**
     * A store code names a store; the market below it is resolved when there is
     * one to resolve.
     *
     * <p>The header keeps its meaning — it selects a store and nothing else picks
     * a website — but stopping here would make every {@code X-Store} client
     * permanently market-blind, and the storefront sends this header on every
     * call. So the store's own website continues into normal market resolution,
     * and only a store without an unambiguous website falls back to the
     * store-only context.
     *
     * <p>That fallback is the pre-market behaviour verbatim: locale and currency
     * from the store record rather than from the request, exactly as
     * {@code StoreContextFilter} has always done. A deployment that has not
     * configured websites therefore behaves exactly as it did before.
     */
    private Optional<CommerceContext> resolveByStoreCode(RequestSignals signals) {
        if (signals.storeCode() == null || signals.storeCode().isBlank()) return Optional.empty();
        return stores.resolve(signals.storeCode()).map(store -> websites.resolveByStore(store.id())
            .flatMap(site -> resolveMarket(site, signals))
            .orElseGet(() -> CommerceContext.ofStore(store.id(), store.code(), null,
                store.defaultCurrency(), store.defaultLocale())));
    }

    private String storeCodeOf(WebsiteResolver.WebsiteRef site) {
        return stores.byId(site.storeId())
            .map(StoreDirectory.StoreRef::code)
            // The website's FK guarantees the store row exists; the website code
            // is a usable label if it somehow does not, and is never null.
            .orElse(site.code());
    }
}
