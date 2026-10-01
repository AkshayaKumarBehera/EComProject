package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PricingContext;
import com.fashion.commerce.pricing.api.PromotionPolicy;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;
import com.fashion.commerce.pricing.api.PriceListCommand;

/** Commercial scope, precedence and lifecycle for a collection of entries. */
@Entity
@Table(name = "price_list")
public class PriceList extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 100) private String code;
    @Column(name = "name", nullable = false, length = 180) private String name;
    @Column(name = "store_id") private UUID storeId;
    @Column(name = "website_market_id") private UUID websiteMarketId;
    @Column(name = "market_id") private UUID marketId;
    @Column(name = "currency", nullable = false, length = 3) private String currency;
    @Column(name = "price_type", nullable = false, length = 30) private String priceType = "STANDARD";
    @Enumerated(EnumType.STRING)
    @Column(name = "promotion_policy", nullable = false, length = 40)
    private PromotionPolicy promotionPolicy = PromotionPolicy.ALLOW_PROMOTIONS;
    @Column(name = "priority", nullable = false) private int priority;
    @Column(name = "fx_fallback_enabled", nullable = false) private boolean fxFallbackEnabled;
    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to") private Instant validTo;
    @Column(name = "status", nullable = false, length = 20) private String status = "DRAFT";
    @Column(name = "created_by", length = 120) private String createdBy;
    @Column(name = "updated_by", length = 120) private String updatedBy;

    protected PriceList() {}

    public static PriceList create(PriceListCommand command, String actor) {
        PriceList list = new PriceList();
        list.apply(command, actor);
        list.status = "DRAFT";
        list.createdBy = actor;
        return list;
    }

    public void revise(PriceListCommand command, String actor) {
        if ("ARCHIVED".equals(status)) {
            throw new IllegalStateException("An archived Price List cannot be revised");
        }
        apply(command, actor);
    }

    public void changeStatus(String requested, String actor) {
        String next = requested == null ? "" : requested.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("DRAFT", "ACTIVE", "INACTIVE", "EXPIRED", "ARCHIVED").contains(next)) {
            throw new IllegalArgumentException("Unsupported Price List status: " + requested);
        }
        if ("ARCHIVED".equals(status) && !"ARCHIVED".equals(next)) {
            throw new IllegalStateException("An archived Price List cannot be reactivated");
        }
        status = next;
        updatedBy = actor;
    }

    private void apply(PriceListCommand command, String actor) {
        if (command.code() == null || command.code().isBlank()) throw new IllegalArgumentException("code is required");
        if (command.name() == null || command.name().isBlank()) throw new IllegalArgumentException("name is required");
        if (command.currency() == null || command.currency().isBlank()) throw new IllegalArgumentException("currency is required");
        if (command.validFrom() != null && command.validTo() != null
                && !command.validFrom().isBefore(command.validTo())) {
            throw new IllegalArgumentException("validFrom must be before validTo");
        }
        code = command.code().trim().toUpperCase(java.util.Locale.ROOT);
        name = command.name().trim();
        storeId = command.storeId();
        websiteMarketId = command.websiteMarketId();
        marketId = command.marketId();
        currency = command.currency().trim().toUpperCase(java.util.Locale.ROOT);
        priceType = command.priceType() == null || command.priceType().isBlank()
            ? "STANDARD" : command.priceType().trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("STANDARD", "MARKET", "FX_FALLBACK").contains(priceType)) {
            throw new IllegalArgumentException("Unsupported Price List type: " + priceType);
        }
        promotionPolicy = command.promotionPolicy() == null
            ? PromotionPolicy.ALLOW_PROMOTIONS : command.promotionPolicy();
        priority = command.priority();
        fxFallbackEnabled = command.fxFallbackEnabled();
        validFrom = command.validFrom();
        validTo = command.validTo();
        updatedBy = actor;
    }

    static PriceList legacy(String currency) {
        PriceList list = new PriceList();
        list.code = "LEGACY-" + currency;
        list.name = "Migrated " + currency + " prices";
        list.currency = currency;
        list.status = "ACTIVE";
        return list;
    }

    public boolean isValidAt(Instant at) {
        return "ACTIVE".equals(status)
            && (validFrom == null || !at.isBefore(validFrom))
            && (validTo == null || at.isBefore(validTo));
    }

    /**
     * Higher is narrower. Priority is evaluated separately.
     *
     * <p>Only commerce scope remains. A list that names a website-market is a
     * more specific statement than one naming the market it belongs to, which is
     * more specific than one naming only the store.
     */
    int scopeSpecificity(PricingContext context) {
        if (websiteMarketId != null) return 400;
        if (marketId != null) return 300;
        if (storeId != null) return 200;
        return 100;
    }

    /**
     * Whether this list can supply a base price here.
     *
     * <p>No customer dimension. A Price List is a shared price and every buyer
     * in the same market and currency sees the same one; what separates them is
     * applied afterwards, by rules and overrides.
     */
    boolean applies(PricingContext context) {
        return isValidAt(context.at())
            && currency.equalsIgnoreCase(context.currencyCode())
            && (storeId == null || storeId.equals(context.storeId()))
            && (websiteMarketId == null || websiteMarketId.equals(context.websiteMarketId()))
            && (marketId == null || marketId.equals(context.marketId()));
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public UUID getStoreId() { return storeId; }
    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getMarketId() { return marketId; }
    public String getCurrency() { return currency; }
    public String getPriceType() { return priceType; }
    public PromotionPolicy getPromotionPolicy() { return promotionPolicy; }
    public int getPriority() { return priority; }
    public boolean isFxFallbackEnabled() { return fxFallbackEnabled; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public String getStatus() { return status; }
}
