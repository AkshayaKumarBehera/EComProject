package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import com.fashion.commerce.store.persistence.MarketCountryRepository;
import com.fashion.commerce.store.persistence.MarketRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketCurrencyRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketLanguageRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultWebsiteMarketAdminService implements WebsiteMarketAdminService {

    private final WebsiteMarketRepository websiteMarkets;
    private final WebsiteRepository websites;
    private final MarketRepository markets;
    private final MarketCountryRepository countries;
    private final WebsiteMarketCurrencyRepository currencies;
    private final WebsiteMarketLanguageRepository languages;

    DefaultWebsiteMarketAdminService(WebsiteMarketRepository websiteMarkets,
                                     WebsiteRepository websites, MarketRepository markets,
                                     MarketCountryRepository countries,
                                     WebsiteMarketCurrencyRepository currencies,
                                     WebsiteMarketLanguageRepository languages) {
        this.websiteMarkets = websiteMarkets;
        this.websites = websites;
        this.markets = markets;
        this.countries = countries;
        this.currencies = currencies;
        this.languages = languages;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebsiteMarketView> list(UUID websiteId) {
        requireWebsite(websiteId);
        return websiteMarkets.findByWebsiteIdOrderByCreatedAtAsc(websiteId).stream().map(this::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebsiteMarketView> find(UUID websiteId, UUID websiteMarketId) {
        return websiteMarkets.findById(websiteMarketId)
            .filter(wm -> wm.getWebsiteId().equals(websiteId)).map(this::view);
    }

    @Override
    @Transactional
    public WebsiteMarketView assign(UUID websiteId, UUID marketId) {
        requireWebsite(websiteId);
        requireMarket(marketId);
        if (websiteMarkets.existsByWebsiteIdAndMarketId(websiteId, marketId)) {
            throw BusinessException.conflict("website_market.exists",
                "This Market is already assigned to the Website");
        }
        WebsiteMarket assigned = websiteMarkets.save(new WebsiteMarket(websiteId, marketId));
        return view(assigned);
    }

    @Override
    @Transactional
    public WebsiteMarketView configure(UUID websiteId, UUID websiteMarketId, Configuration configuration) {
        WebsiteMarket websiteMarket = requireOwned(websiteId, websiteMarketId);
        if (websiteMarket.getRowVersion() != configuration.expectedVersion()) {
            throw BusinessException.conflict("website_market.conflict",
                "This Website Market was changed by someone else — reload and reapply your changes");
        }
        websiteMarket.configure(configuration.defaultCurrency(), configuration.defaultLanguage());
        validateExplicitDefaults(websiteMarket);
        return view(websiteMarket);
    }

    @Override
    @Transactional
    public WebsiteMarketView changeStatus(UUID websiteId, UUID websiteMarketId, WebsiteMarketStatus status) {
        WebsiteMarket websiteMarket = requireOwned(websiteId, websiteMarketId);
        if (status == WebsiteMarketStatus.ACTIVE) validateActivation(websiteMarket);
        websiteMarket.changeStatus(status);
        if (status == WebsiteMarketStatus.ARCHIVED && websiteMarket.isPrimary()) {
            websiteMarket.setPrimary(false);
            // The website must not keep pointing at a market it can no longer
            // resolve; a dangling default is worse than no default, because
            // resolution fails at request time rather than at configuration time.
            pointWebsiteAt(websiteId, null);
        }
        return view(websiteMarket);
    }

    @Override
    @Transactional
    public WebsiteMarketView setDefault(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket selected = requireOwned(websiteId, websiteMarketId);
        if (selected.getStatus() != WebsiteMarketStatus.ACTIVE) {
            throw BusinessException.unprocessable("website_market.default_requires_active",
                "Only an active Website Market can be the default");
        }
        websiteMarkets.findByWebsiteIdAndPrimaryTrue(websiteId).ifPresent(current -> {
            if (!current.getId().equals(websiteMarketId)) current.setPrimary(false);
        });
        // Flushed before promoting: uq_website_market_default is a partial unique
        // index and is not deferrable, so two rows briefly holding is_default in
        // one flush batch would violate it — the same ordering WebsiteDomain
        // already needs for its own primary index.
        websiteMarkets.flush();
        selected.setPrimary(true);
        pointWebsiteAt(websiteId, selected.getMarketId());
        return view(selected);
    }

    @Override
    @Transactional
    public void remove(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket websiteMarket = requireOwned(websiteId, websiteMarketId);
        if (websiteMarket.isPrimary()) {
            throw BusinessException.unprocessable("website_market.default_required",
                "Select another default Market before removing this assignment");
        }
        if (websiteMarket.getStatus() != WebsiteMarketStatus.DRAFT) {
            throw BusinessException.conflict("website_market.remove_requires_draft",
                "Only a draft Website Market can be removed; archive configured assignments instead");
        }
        websiteMarkets.delete(websiteMarket);
    }

    /** Keeps website.default_market_id in step; this service is the only writer of either side. */
    private void pointWebsiteAt(UUID websiteId, UUID marketId) {
        websites.findById(websiteId).ifPresent(website -> website.setDefaultMarketId(marketId));
    }

    private void validateActivation(WebsiteMarket websiteMarket) {
        Market market = requireMarket(websiteMarket.getMarketId());
        if (market.getStatus() != MarketStatus.ACTIVE) {
            throw BusinessException.unprocessable("website_market.activation_incomplete",
                "The assigned Market must be active");
        }
        if (countries.countByIdMarketId(market.getId()) == 0 || market.getDefaultCountry() == null
                || !countries.existsByIdMarketIdAndIdCountryCode(market.getId(), market.getDefaultCountry())) {
            throw BusinessException.unprocessable("website_market.activation_incomplete",
                "The Market requires a supported default country");
        }
        validateExplicitDefaults(websiteMarket);
    }

    /** Phase 1 validates explicit overrides only; Phase 2 resolves inherited defaults centrally. */
    private void validateExplicitDefaults(WebsiteMarket websiteMarket) {
        if (websiteMarket.getDefaultCurrency() != null
                && !currencies.findByIdWebsiteMarketIdOrderByIdCurrency(websiteMarket.getId()).isEmpty()
                && !currencies.existsByIdWebsiteMarketIdAndIdCurrencyAndEnabledTrue(
                    websiteMarket.getId(), websiteMarket.getDefaultCurrency())) {
            throw BusinessException.unprocessable("website_market.default_currency_unsupported",
                "The explicit default currency must be enabled for this Website Market");
        }
        if (websiteMarket.getDefaultLanguage() != null
                && !languages.findByIdWebsiteMarketIdOrderByIdLocale(websiteMarket.getId()).isEmpty()
                && !languages.existsByIdWebsiteMarketIdAndIdLocaleAndEnabledTrue(
                    websiteMarket.getId(), websiteMarket.getDefaultLanguage())) {
            throw BusinessException.unprocessable("website_market.default_language_unsupported",
                "The explicit default language must be enabled for this Website Market");
        }
    }

    private WebsiteMarket requireOwned(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket websiteMarket = websiteMarkets.findById(websiteMarketId)
            .orElseThrow(() -> BusinessException.notFound("WebsiteMarket", websiteMarketId.toString()));
        if (!websiteMarket.getWebsiteId().equals(websiteId)) {
            throw BusinessException.notFound("WebsiteMarket", websiteMarketId.toString());
        }
        return websiteMarket;
    }

    private void requireWebsite(UUID websiteId) {
        if (!websites.existsById(websiteId)) {
            throw BusinessException.notFound("Website", websiteId.toString());
        }
    }

    private Market requireMarket(UUID marketId) {
        return markets.findById(marketId)
            .orElseThrow(() -> BusinessException.notFound("Market", marketId.toString()));
    }

    private WebsiteMarketView view(WebsiteMarket websiteMarket) {
        Market market = requireMarket(websiteMarket.getMarketId());
        return new WebsiteMarketView(websiteMarket.getId(), websiteMarket.getWebsiteId(), market.getId(),
            market.getCode(), market.getName(), websiteMarket.getStatus(), websiteMarket.isPrimary(),
            websiteMarket.getDefaultCurrency(), websiteMarket.getDefaultLanguage(),
            websiteMarket.getRowVersion(), websiteMarket.getCreatedAt(), websiteMarket.getUpdatedAt());
    }
}
