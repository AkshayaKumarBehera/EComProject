package com.fashion.commerce.admin;

import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketAdminService.MarketCommand;
import com.fashion.commerce.store.api.MarketAdminService.MarketView;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.Assignment;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.ConfigurationKind;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.PaymentOptionAssignment;
import com.fashion.commerce.store.api.WebsiteMarketAdminService.Configuration;
import com.fashion.commerce.store.api.WebsiteMarketAdminService.WebsiteMarketView;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Market and WebsiteMarket writes, each audited in the same transaction.
 *
 * <p>Same shape as {@code StoreOperationsService}: the domain services do not
 * know about auditing, and the audit row commits or rolls back with the change
 * it describes. An audit written in a separate transaction records edits that
 * never happened and misses ones that did.
 *
 * <p>Market configuration is worth auditing more than most: a currency change
 * or a market deactivation alters what every shopper in a country sees, and
 * "who turned the UK off on Friday" has to be answerable.
 */
@Service
public class MarketOperationsService {

    private final MarketAdminService markets;
    private final WebsiteMarketAdminService websiteMarkets;
    private final WebsiteMarketConfigurationService configuration;
    private final com.fashion.commerce.catalog.api.MarketAssortmentService assortment;
    private final com.fashion.commerce.catalog.api.ProductQueryService products;
    private final StaffAudit audit;

    MarketOperationsService(MarketAdminService markets, WebsiteMarketAdminService websiteMarkets,
                            WebsiteMarketConfigurationService configuration,
                            com.fashion.commerce.catalog.api.MarketAssortmentService assortment,
                            com.fashion.commerce.catalog.api.ProductQueryService products,
                            StaffAudit audit) {
        this.markets = markets;
        this.websiteMarkets = websiteMarkets;
        this.configuration = configuration;
        this.assortment = assortment;
        this.products = products;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- market

    @Transactional
    public MarketView createMarket(String code, MarketCommand command) {
        MarketView created = markets.create(code, command);
        audit.record("MARKET_CREATED", "MARKET", created.id().toString(),
            Map.of("code", created.code(), "name", command.name()));
        return created;
    }

    @Transactional
    public MarketView updateMarket(UUID marketId, MarketCommand command) {
        MarketView updated = markets.update(marketId, command);
        audit.record("MARKET_UPDATED", "MARKET", marketId.toString(),
            Map.of("name", command.name()));
        return updated;
    }

    @Transactional
    public MarketView changeMarketStatus(UUID marketId, MarketStatus status) {
        MarketView updated = markets.changeStatus(marketId, status);
        audit.record("MARKET_STATUS_CHANGED", "MARKET", marketId.toString(),
            Map.of("status", status.name()));
        return updated;
    }

    @Transactional
    public MarketView addCountry(UUID marketId, String countryCode, boolean isDefault) {
        MarketView updated = markets.addCountry(marketId, countryCode, isDefault);
        audit.record("MARKET_COUNTRY_ADDED", "MARKET", marketId.toString(),
            Map.of("country", countryCode, "isDefault", isDefault));
        return updated;
    }

    @Transactional
    public MarketView setDefaultCountry(UUID marketId, String countryCode) {
        MarketView updated = markets.setDefaultCountry(marketId, countryCode);
        audit.record("MARKET_DEFAULT_COUNTRY_SET", "MARKET", marketId.toString(),
            Map.of("country", countryCode));
        return updated;
    }

    @Transactional
    public MarketView removeCountry(UUID marketId, String countryCode) {
        MarketView updated = markets.removeCountry(marketId, countryCode);
        audit.record("MARKET_COUNTRY_REMOVED", "MARKET", marketId.toString(),
            Map.of("country", countryCode));
        return updated;
    }

    // -------------------------------------------------------- website market

    @Transactional
    public WebsiteMarketView assign(UUID websiteId, UUID marketId) {
        WebsiteMarketView assigned = websiteMarkets.assign(websiteId, marketId);
        audit.record("WEBSITE_MARKET_ASSIGNED", "WEBSITE_MARKET", assigned.id().toString(),
            Map.of("websiteId", websiteId.toString(), "marketCode", assigned.marketCode()));
        return assigned;
    }

    @Transactional
    public WebsiteMarketView configure(UUID websiteId, UUID websiteMarketId,
                                       Configuration configuration) {
        WebsiteMarketView updated = websiteMarkets.configure(websiteId, websiteMarketId, configuration);
        // Null means "inherit" and is as much a decision as a value, so both are
        // recorded rather than only the non-null case.
        audit.record("WEBSITE_MARKET_CONFIGURED", "WEBSITE_MARKET", websiteMarketId.toString(),
            Map.of("currency", String.valueOf(configuration.defaultCurrency()),
                   "language", String.valueOf(configuration.defaultLanguage())));
        return updated;
    }

    @Transactional
    public WebsiteMarketView changeStatus(UUID websiteId, UUID websiteMarketId,
                                          WebsiteMarketStatus status) {
        WebsiteMarketView updated = websiteMarkets.changeStatus(websiteId, websiteMarketId, status);
        audit.record("WEBSITE_MARKET_STATUS_CHANGED", "WEBSITE_MARKET", websiteMarketId.toString(),
            Map.of("status", status.name()));
        return updated;
    }

    @Transactional
    public WebsiteMarketView setDefault(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarketView updated = websiteMarkets.setDefault(websiteId, websiteMarketId);
        audit.record("WEBSITE_MARKET_DEFAULT_SET", "WEBSITE_MARKET", websiteMarketId.toString(),
            Map.of("websiteId", websiteId.toString()));
        return updated;
    }

    @Transactional
    public void remove(UUID websiteId, UUID websiteMarketId) {
        websiteMarkets.remove(websiteId, websiteMarketId);
        audit.record("WEBSITE_MARKET_REMOVED", "WEBSITE_MARKET", websiteMarketId.toString(),
            Map.of("websiteId", websiteId.toString()));
    }

    // ------------------------------------------------- collection overrides

    /**
     * Narrows what a market offers, and records what it now offers.
     *
     * <p>The audit detail carries the enabled targets rather than a count. "Who
     * turned off card payments in the UK on Friday" is the question this trail
     * exists to answer, and a count of three cannot answer it.
     */
    @Transactional
    public void setConfiguration(UUID websiteId, UUID websiteMarketId, ConfigurationKind kind,
                                 List<Assignment> assignments) {
        switch (kind) {
            case PAYMENT_METHOD -> configuration.setPaymentMethods(websiteId, websiteMarketId, assignments);
            case DELIVERY_METHOD -> configuration.setDeliveryMethods(websiteId, websiteMarketId, assignments);
            case WAREHOUSE -> configuration.setWarehouses(websiteId, websiteMarketId, assignments);
            case PROMOTION -> configuration.setPromotions(websiteId, websiteMarketId, assignments);
        }
        audit.record("WEBSITE_MARKET_CONFIGURATION_SET", "WEBSITE_MARKET", websiteMarketId.toString(),
            Map.of("kind", kind.name(),
                   "enabled", assignments.stream().filter(Assignment::enabled)
                       .map(a -> a.targetId().toString()).toList().toString(),
                   "disabled", assignments.stream().filter(a -> !a.enabled())
                       .map(a -> a.targetId().toString()).toList().toString()));
    }

    /**
     * Drops the override so the market inherits the website again.
     *
     * <p>Audited as its own action rather than as an empty {@code SET}, because
     * "inherits the website" and "deliberately offers nothing" are different
     * decisions and the trail has to tell them apart afterwards.
     */
    @Transactional
    public void resetConfiguration(UUID websiteId, UUID websiteMarketId, ConfigurationKind kind) {
        configuration.resetToWebsiteDefault(websiteId, websiteMarketId, kind);
        audit.record("WEBSITE_MARKET_CONFIGURATION_RESET", "WEBSITE_MARKET",
            websiteMarketId.toString(), Map.of("kind", kind.name()));
    }

    @Transactional
    public void setPaymentOptions(UUID websiteId, UUID websiteMarketId,
                                  List<PaymentOptionAssignment> assignments) {
        configuration.setPaymentOptions(websiteId, websiteMarketId, assignments);
        audit.record("WEBSITE_MARKET_PAYMENT_OPTIONS_SET", "WEBSITE_MARKET",
            websiteMarketId.toString(), Map.of("methods", assignments.stream()
                .map(PaymentOptionAssignment::method).toList().toString()));
    }

    @Transactional
    public void resetPaymentOptions(UUID websiteId, UUID websiteMarketId) {
        configuration.resetPaymentOptions(websiteId, websiteMarketId);
        audit.record("WEBSITE_MARKET_PAYMENT_OPTIONS_RESET", "WEBSITE_MARKET",
            websiteMarketId.toString(), Map.of());
    }

    // ------------------------------------------------------------ assortment

    public com.fashion.commerce.catalog.api.ProductQueryService.AdminPublicationPage
            listAssortment(UUID marketId, int page, int size, String q) {
        return products.assortmentInMarket(marketId, page, size, q);
    }

    /**
     * Takes a product out of one market.
     *
     * <p>Audited against the MARKET rather than the product: the question this
     * answers later is "what is missing in the UK and who took it out", which is
     * asked market-first.
     */
    @Transactional
    public void withdrawFromMarket(UUID marketId, String productCode) {
        String actor = com.fashion.commerce.shared.security.CurrentStaff.require().email();
        assortment.withdraw(productCode, marketId, actor);
        audit.record("MARKET_PRODUCT_WITHDRAWN", "MARKET", marketId.toString(),
            Map.of("productCode", productCode));
    }

    @Transactional
    public void restoreToMarket(UUID marketId, String productCode) {
        assortment.restore(productCode, marketId);
        audit.record("MARKET_PRODUCT_RESTORED", "MARKET", marketId.toString(),
            Map.of("productCode", productCode));
    }
}
