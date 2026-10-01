package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketReadinessService;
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
    private final WebsiteMarketReadinessService readiness;

    DefaultWebsiteMarketAdminService(WebsiteMarketRepository websiteMarkets,
                                     WebsiteRepository websites, MarketRepository markets,
                                     MarketCountryRepository countries,
                                     WebsiteMarketCurrencyRepository currencies,
                                     WebsiteMarketLanguageRepository languages,
                                     WebsiteMarketReadinessService readiness) {
        this.websiteMarkets = websiteMarkets;
        this.websites = websites;
        this.markets = markets;
        this.countries = countries;
        this.currencies = currencies;
        this.languages = languages;
        this.readiness = readiness;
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
    @EvictsCommerceConfiguration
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
    @EvictsCommerceConfiguration
    public WebsiteMarketView configure(UUID websiteId, UUID websiteMarketId, Configuration configuration) {
        WebsiteMarket websiteMarket = requireOwned(websiteId, websiteMarketId);
        if (websiteMarket.getRowVersion() != configuration.expectedVersion()) {
            throw BusinessException.conflict("website_market.conflict",
                "This Website Market was changed by someone else — reload and reapply your changes");
        }
        websiteMarket.configure(configuration.defaultCurrency(), configuration.defaultLanguage());
        // Flushed so readiness reads what was just set rather than the previous
        // row, then asked for this one field. Re-checking through the same
        // evaluator keeps the rule in one place while still refusing a bad value
        // at the moment it is typed rather than later at activation.
        websiteMarkets.flush();
        readiness.evaluate(websiteMarketId).issues().stream()
            .filter(issue -> "website_market.default_currency_unsupported".equals(issue.check()))
            .findFirst()
            .ifPresent(issue -> {
                throw BusinessException.unprocessable(
                    "website_market.default_currency_unsupported", issue.detail());
            });
        return view(websiteMarket);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public WebsiteMarketView changeStatus(UUID websiteId, UUID websiteMarketId, WebsiteMarketStatus status) {
        WebsiteMarket websiteMarket = requireOwned(websiteId, websiteMarketId);
        if (status == WebsiteMarketStatus.ACTIVE) requireReady(websiteMarketId);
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
    @EvictsCommerceConfiguration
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
    @EvictsCommerceConfiguration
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

    /**
     * Activation asks readiness, and asks it alone.
     *
     * <p>This used to run its own copy of the rules — market active, countries,
     * default country, explicit default currency — while
     * {@code WebsiteMarketReadinessService} ran another. Two implementations of
     * "is this market usable" drift, and the drift shows up in front of an
     * operator as a screen reporting a market ready and an activation refusing
     * it, with nothing to say which is right.
     *
     * <p>Warnings do not block. They are the things an operator should see and
     * may legitimately accept — no promotions configured, no products assigned
     * yet — and treating them as refusals would make the report useless by
     * making every field mandatory.
     */
    private void requireReady(UUID websiteMarketId) {
        WebsiteMarketReadinessService.ReadinessReport report = readiness.evaluate(websiteMarketId);
        if (report.ready()) return;
        throw BusinessException.unprocessable("website_market.not_ready",
            report.blockers().stream()
                .map(WebsiteMarketReadinessService.ReadinessIssue::detail)
                .collect(java.util.stream.Collectors.joining("; ")));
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
