package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.context.CommerceContext;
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

        // The explicit header wins while it exists. It is the contract every
        // current client speaks, and a request that names a store outright is
        // not ambiguous — there is nothing for host resolution to improve.
        Optional<CommerceContext> byStore = resolveByStoreCode(signals);
        if (byStore.isPresent()) return byStore;

        return website(signals).flatMap(site -> resolveMarket(site, signals));
    }

    private Optional<WebsiteResolver.WebsiteRef> website(RequestSignals signals) {
        // Host is authoritative; the path prefix is the single-host fallback.
        // Letting both answer would eventually let them disagree, and the host is
        // what the customer and the search engine actually saw.
        return websites.resolveByHost(signals.host())
            .or(() -> websites.resolveByPathPrefix(signals.pathPrefix()));
    }

    private Optional<CommerceContext> resolveMarket(WebsiteResolver.WebsiteRef site,
                                                    RequestSignals signals) {
        Optional<MarketResolver.MarketRef> market = markets.resolve(site.id(),
            new MarketCandidates(signals.marketSelection(), signals.customerMarketPreference(), null));

        if (market.isEmpty()) {
            // A live website with no live market is a configuration gap, not a
            // request error — worth a log line, because nobody will notice it
            // from the 400 the customer receives.
            log.warn("Website {} resolved from host but has no active market", site.code());
            return Optional.empty();
        }

        EffectiveConfiguration effective = configuration.resolve(market.get().websiteMarketId(),
            new CustomerSelection(signals.currencySelection(), signals.languageSelection(), null));

        return Optional.of(new CommerceContext(
            site.storeId(), site.id(), market.get().marketId(),
            market.get().websiteMarketId(), null, null, null,
            storeCodeOf(site), market.get().marketCode(),
            effective.country().value(), effective.currency().value(), effective.language().value()));
    }

    /**
     * The legacy path: a store code names a store and resolves no market.
     *
     * <p>Locale and currency come from the store record rather than the request,
     * exactly as {@code StoreContextFilter} has always done — this path exists to
     * keep existing clients working unchanged, so it must not quietly start
     * behaving differently.
     */
    private Optional<CommerceContext> resolveByStoreCode(RequestSignals signals) {
        if (signals.storeCode() == null || signals.storeCode().isBlank()) return Optional.empty();
        return stores.resolve(signals.storeCode())
            .map(store -> CommerceContext.ofStore(store.id(), store.code(), null,
                store.defaultCurrency(), store.defaultLocale()));
    }

    private String storeCodeOf(WebsiteResolver.WebsiteRef site) {
        return stores.byId(site.storeId())
            .map(StoreDirectory.StoreRef::code)
            // The website's FK guarantees the store row exists; the website code
            // is a usable label if it somehow does not, and is never null.
            .orElse(site.code());
    }
}
