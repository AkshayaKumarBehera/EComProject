package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.PlatformCommerceDefaults;
import com.fashion.commerce.store.domain.CommerceConfigurationSnapshots.Chain;
import com.fashion.commerce.store.domain.CommerceConfigurationSnapshots.Snapshot;
import com.fashion.commerce.store.domain.CommerceConfigurationSnapshots.SupportedSet;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Walks Platform → Store → Website → WebsiteMarket → customer selection once per
 * property, and reports which level answered.
 *
 * <p>JDBC rather than JPA because this is a read that joins four levels and two
 * support sets in one request; loading four aggregates to pick six scalars off
 * them would be slower and would say less about what is actually being read.
 */
@Service
@EnableConfigurationProperties(PlatformCommerceDefaults.class)
class DefaultEffectiveCommerceConfigurationResolver implements EffectiveCommerceConfigurationResolver {

    private final CommerceConfigurationSnapshots snapshots;
    private final PlatformCommerceDefaults platform;

    DefaultEffectiveCommerceConfigurationResolver(CommerceConfigurationSnapshots snapshots,
                                                  PlatformCommerceDefaults platform) {
        this.snapshots = snapshots;
        this.platform = platform;
    }

    @Override
    @Transactional(readOnly = true)
    public EffectiveConfiguration resolve(UUID websiteMarketId, CustomerSelection selection) {
        Snapshot snapshot = snapshots.load(websiteMarketId);
        requireLive(snapshot.chain());
        return build(snapshot, selection, true);
    }

    @Override
    @Transactional(readOnly = true)
    public EffectiveConfiguration resolveForConfiguration(UUID websiteMarketId) {
        // No requireLive and no throwing: this is the diagnostic view. A market
        // that supports no currency is exactly what readiness and the back-office
        // screen exist to report, so describing it is the job — refusing to
        // describe it leaves an operator with a 422 and no idea which of a dozen
        // settings is missing.
        //
        // Throwing here also broke the caller in a way worth remembering: the
        // exception escaped an inner @Transactional method, marking the shared
        // transaction rollback-only, so readiness catching it still failed at
        // commit with UnexpectedRollbackException.
        return build(snapshots.load(websiteMarketId), CustomerSelection.NONE, false);
    }

    /**
     * Every level of the chain must be live before a shopper may reach it.
     *
     * <p>409 rather than 404: the market exists and the caller may well be
     * allowed to configure it — it is simply not open for business, which is a
     * state conflict, not a missing thing.
     */
    private void requireLive(Chain chain) {
        if (!"ACTIVE".equals(chain.websiteStatus())) {
            throw BusinessException.conflict("website.not_active",
                "This Website is not active");
        }
        if (!"ACTIVE".equals(chain.marketStatus())) {
            throw BusinessException.conflict("market.not_active",
                "This Market is not active");
        }
        if (!"ACTIVE".equals(chain.websiteMarketStatus())) {
            throw BusinessException.conflict("website_market.not_active",
                "This Market is not active on this Website");
        }
    }

    /**
     * @param strict true on the runtime path, where a market that cannot quote a
     *               price must fail loudly rather than serve a broken context;
     *               false on the diagnostic path, which has to describe a broken
     *               market rather than refuse to look at it.
     */
    private EffectiveConfiguration build(Snapshot snapshot, CustomerSelection selection, boolean strict) {
        CustomerSelection choice = selection == null ? CustomerSelection.NONE : selection;

        Chain chain = snapshot.chain();
        SupportedSet currencies = snapshot.currencies();
        SupportedSet languages = snapshot.languages();
        List<String> countries = snapshot.countries();

        // A market that supports no currency cannot transact. Saying so here is
        // more useful than returning a context that fails at the first price.
        if (strict && currencies.values().isEmpty()) {
            throw BusinessException.unprocessable("website_market.no_currency",
                "This Website Market supports no currency at any level");
        }
        if (strict && languages.values().isEmpty()) {
            throw BusinessException.unprocessable("website_market.no_language",
                "This Website Market supports no language at any level");
        }

        Resolved<String> currency = resolveString(currencies,
            choice.currency(), chain.wmCurrency(), snapshot.wmDefaultCurrency(),
            chain.websiteCurrency(), chain.storeCurrency(), platform.getCurrency());

        Resolved<String> language = resolveString(languages,
            choice.language(), chain.wmLanguage(), snapshot.wmDefaultLanguage(),
            chain.websiteLanguage(), chain.storeLanguage(), platform.getLanguage());

        // Country has no website or store level: a country is a property of the
        // Market, and inheriting one from the store would let a market resolve
        // to a country it does not cover.
        Resolved<String> country = resolveCountry(countries, choice.country(),
            chain.marketDefaultCountry());

        return new EffectiveConfiguration(
            chain.storeId(), chain.websiteId(), chain.websiteMarketId(),
            chain.marketId(), chain.marketCode(),
            currency, language, country,
            inherited(chain.websiteGuestCheckout(), platform.isGuestCheckout()),
            inherited(chain.websiteRegistration(), platform.isCustomerRegistration()),
            inherited(chain.websiteCheckout(), platform.isCheckoutEnabled()),
            chain.storeReturnWindow() == null
                ? new Resolved<>(platform.getReturnWindowDays(), ConfigurationSource.PLATFORM)
                : new Resolved<>(chain.storeReturnWindow(), ConfigurationSource.STORE),
            currencies.values(), languages.values(), countries);
    }

    /**
     * The chain walk, in precedence order, skipping anything the market does not
     * support.
     *
     * <p>Skipping rather than adopting is the point: inheriting a store default
     * the market does not offer produces a context the market cannot transact
     * in. When nothing in the chain is supported, the market's own first
     * supported value applies — reported with the set's real source, not with
     * WEBSITE_MARKET regardless.
     *
     * <p>Matching is case-insensitive and returns the <em>stored</em> spelling, so
     * a storefront sending {@code "inr"} or {@code "en-in"} is honoured rather
     * than silently falling back to the market default. Silently ignoring a
     * preference because of letter case is the worst kind of bug here: the
     * customer sees the wrong currency and nothing anywhere reports why.
     */
    private Resolved<String> resolveString(SupportedSet supported,
                                           String customer, String websiteMarket,
                                           String wmSetDefault,
                                           String website, String store, String platformValue) {
        List<String> values = supported.values();
        return canonical(values, customer).map(v -> new Resolved<>(v, ConfigurationSource.CUSTOMER_SELECTION))
            .or(() -> canonical(values, websiteMarket).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .or(() -> canonical(values, wmSetDefault).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .or(() -> canonical(values, website).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE)))
            .or(() -> canonical(values, store).map(v -> new Resolved<>(v, ConfigurationSource.STORE)))
            .or(() -> canonical(values, platformValue).map(v -> new Resolved<>(v, ConfigurationSource.PLATFORM)))
            // An empty supported set only reaches here on the diagnostic path;
            // a null value is the honest answer to "what currency does this
            // market use" when it has none.
            .orElseGet(() -> values.isEmpty()
                ? new Resolved<>(null, supported.source())
                : new Resolved<>(values.get(0), supported.source()));
    }

    /**
     * The stored spelling of a candidate, if the set supports it.
     *
     * <p>Returns what the database holds rather than what the caller sent, so
     * everything downstream compares equal to the reference tables.
     */
    private static Optional<String> canonical(List<String> supported, String candidate) {
        if (candidate == null || candidate.isBlank()) return Optional.empty();
        String trimmed = candidate.trim();
        return supported.stream().filter(value -> value.equalsIgnoreCase(trimmed)).findFirst();
    }

    /**
     * Country belongs to the Market, so there is no website or store level to
     * fall through to — only the customer's choice, the market's default, and
     * then the first country the market covers.
     */
    private Resolved<String> resolveCountry(List<String> supported, String customer, String marketDefault) {
        return canonical(supported, customer).map(v -> new Resolved<>(v, ConfigurationSource.CUSTOMER_SELECTION))
            .or(() -> canonical(supported, marketDefault).map(v -> new Resolved<>(v, ConfigurationSource.WEBSITE_MARKET)))
            .orElseGet(() -> supported.isEmpty()
                ? new Resolved<>(platform.getCountry(), ConfigurationSource.PLATFORM)
                : new Resolved<>(supported.get(0), ConfigurationSource.WEBSITE_MARKET));
    }

    private static Resolved<Boolean> inherited(Boolean website, boolean platformValue) {
        return website == null
            ? new Resolved<>(platformValue, ConfigurationSource.PLATFORM)
            : new Resolved<>(website, ConfigurationSource.WEBSITE);
    }

}
