package com.fashion.commerce.sales.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.sales.api.CartMarketChangeService;
import com.fashion.commerce.sales.persistence.CartRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultCartMarketChangeService implements CartMarketChangeService {

    private final CartRepository carts;
    private final ProductQueryService products;
    private final PricingService prices;
    private final InventoryService inventory;
    private final EffectiveCommerceConfigurationResolver configuration;
    private final JdbcTemplate jdbc;
    private final PricingContextFactory pricingContexts;
    private final CartCalculationService calculation;

    DefaultCartMarketChangeService(CartRepository carts, ProductQueryService products,
                                   PricingService prices, InventoryService inventory,
                                   EffectiveCommerceConfigurationResolver configuration,
                                   JdbcTemplate jdbc,
                                   PricingContextFactory pricingContexts,
                                   CartCalculationService calculation) {
        this.carts = carts;
        this.products = products;
        this.prices = prices;
        this.inventory = inventory;
        this.configuration = configuration;
        this.jdbc = jdbc;
        this.pricingContexts = pricingContexts;
        this.calculation = calculation;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean needsMarketChange(UUID cartId, UUID websiteMarketId) {
        Cart cart = require(cartId);
        // Both null is the legacy path and matches; one null is a genuine change.
        return !java.util.Objects.equals(cart.getWebsiteMarketId(), websiteMarketId);
    }

    @Override
    @Transactional
    public MarketChangeResult changeMarket(UUID cartId, UUID websiteMarketId) {
        return changeMarketInsideTransaction(cartId, websiteMarketId, null, null);
    }

    @Override
    @Transactional
    public MarketChangeResult changeMarket(UUID cartId, UUID websiteMarketId,
                                           String country, String currency) {
        return changeMarketInsideTransaction(cartId, websiteMarketId, country, currency);
    }

    private MarketChangeResult changeMarketInsideTransaction(UUID cartId, UUID websiteMarketId,
                                                              String country, String currency) {
        Cart cart = require(cartId);
        EffectiveConfiguration target = configuration.resolve(websiteMarketId,
            new EffectiveCommerceConfigurationResolver.CustomerSelection(currency, null, country));

        // The cart's own website decides which markets it may move to. Without
        // this a cart could be carried to another website's market and priced
        // against an assortment its own site never sold.
        if (cart.getWebsiteId() != null && !cart.getWebsiteId().equals(target.websiteId())) {
            throw BusinessException.unprocessable("cart.market_not_on_website",
                "That market is not served by this cart's website");
        }

        String fromMarket = marketCodeOf(cart.getWebsiteMarketId());
        String fromCurrency = cart.getCurrency();

        List<LineChange> changes = new ArrayList<>();
        // Built once for the whole cart, not per line: every line is priced for
        // the same customer in the same target market, and resolving the
        // customer's identity per entry would be an N+1 that says nothing new.
        PricingContext pricingContext = pricingContexts.forCart(cart.getStoreId(),
            target.websiteId(), target.websiteMarketId(), target.marketId(), cart.getChannelId(),
            target.country().value(), target.currency().value(), cart.getCustomerId(),
            cart.getOrganizationId(), Instant.now());

        for (CartEntry entry : cart.getEntries()) {
            changes.add(assess(entry, cart, target, pricingContext));
        }

        // Moved first, then repriced by the normal calculation path: this service
        // decides what survives the move, not what anything costs. Two places
        // computing a price is how they come to disagree.
        cart.moveToMarket(target.websiteId(), target.marketId(), websiteMarketId,
            target.country().value(), target.currency().value());

        // Then actually repriced, which the line above only prepared for.
        //
        // moveToMarket swaps the currency and clears the calculated flag; until
        // something recalculates, the cart holds the previous market's amounts
        // under the new market's currency symbol — a USD 35.99 line reading as
        // GBP 35.99 when the UK price is 27.99. Order placement refuses an
        // uncalculated cart, so nobody could buy at that figure, but the shopper
        // was shown it, and a bag that lies about its own total is the thing
        // this whole flow exists to prevent.
        //
        // Only when every line survives: CartLinePricingStage refuses a line it
        // cannot price, so recalculating a cart that carries something unsold in
        // the target market would throw and roll the entire move back. Those
        // carts stay uncalculated and are reported line by line, for the shopper
        // to resolve.
        if (changes.stream().allMatch(c -> c.newAmount() != null)) {
            CartCalculationService.CalculatedTotals totals = calculation.calculate(cart);
            // Pending confirmation, so the amounts are honest while placement
            // still waits for the shopper to acknowledge the change.
            cart.applyTotalsPendingConfirmation(totals.subtotal(), totals.discountTotal(),
                totals.taxTotal(), totals.deliveryCost(), totals.codSurcharge());
        }

        boolean confirm = changes.stream().anyMatch(c -> c.outcome() != LineOutcome.KEPT);
        return new MarketChangeResult(cartId, fromMarket, target.marketCode(),
            fromCurrency, target.currency().value(), List.copyOf(changes), confirm);
    }

    /**
     * What happens to one line in the target market.
     *
     * <p>Order matters: assortment, then price, then stock. A product not sold
     * in the market cannot be repriced, and a price that does not exist makes
     * the stock question moot — reporting the first real problem is more useful
     * than reporting the last one.
     */
    private LineChange assess(CartEntry entry, Cart cart, EffectiveConfiguration target,
                              PricingContext context) {
        UUID storeId = cart.getStoreId();
        Optional<VariantSummary> variant = products.findVariant(entry.getVariantId());
        String sku = variant.map(VariantSummary::sku).orElse(null);

        if (variant.isEmpty() || !availableInMarket(variant.get(), storeId, target)) {
            return new LineChange(entry.getId(), entry.getVariantId(), sku,
                LineOutcome.UNAVAILABLE, entry.getBaseUnitPrice(), null, 0);
        }

        Optional<ContextualPrice> price = prices.resolvePrice(context,
            PriceRequest.sku(entry.getVariantId(), variant.get().productId(),
                BigDecimal.valueOf(entry.getQuantity())));

        if (price.isEmpty()) {
            // Sold here but unpriced in this currency is a configuration gap, and
            // it fails the line for the same reason an unavailable product does:
            // there is no figure the customer could be charged.
            return new LineChange(entry.getId(), entry.getVariantId(), sku,
                LineOutcome.UNAVAILABLE, entry.getBaseUnitPrice(), null, 0);
        }

        int available = inventory.availableInMarket(entry.getVariantId(), storeId,
            target.websiteMarketId());
        if (available < entry.getQuantity()) {
            return new LineChange(entry.getId(), entry.getVariantId(), sku,
                LineOutcome.OUT_OF_STOCK, entry.getBaseUnitPrice(),
                price.get().sellingPrice().amount(), available);
        }

        BigDecimal now = price.get().sellingPrice().amount();
        LineOutcome outcome = now.compareTo(entry.getBaseUnitPrice()) == 0
            ? LineOutcome.KEPT : LineOutcome.REPRICED;
        return new LineChange(entry.getId(), entry.getVariantId(), sku, outcome,
            entry.getBaseUnitPrice(), now, available);
    }

    private boolean availableInMarket(VariantSummary variant, UUID storeId,
                                      EffectiveConfiguration target) {
        return products.findByCodeInMarket(variant.productCode(), storeId, target.marketId())
            .isPresent();
    }

    private String marketCodeOf(UUID websiteMarketId) {
        if (websiteMarketId == null) return null;
        return jdbc.query("""
            SELECT m.code FROM website_market wm JOIN market m ON m.id = wm.market_id
             WHERE wm.id = ?
            """, (rs, n) -> rs.getString(1), websiteMarketId).stream().findFirst().orElse(null);
    }

    private Cart require(UUID cartId) {
        return carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId.toString()));
    }
}
