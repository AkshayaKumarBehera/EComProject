package com.fashion.commerce.sales.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.shared.money.Money;
import com.fashion.commerce.tax.api.TaxBreakdown;
import com.fashion.commerce.tax.api.TaxCalculator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Prices each line in the cart's own market, and taxes it.
 *
 * <p>Price and tax are one stage because tax is computed from the line's gross:
 * splitting them would mean resolving the price twice or passing it between two
 * stages, and neither is clearer than keeping the two lines of arithmetic that
 * depend on each other together.
 */
@Component
class CartLinePricingStage {

    private final ProductQueryService products;
    private final PricingService prices;
    private final PricingContextFactory pricingContexts;
    private final TaxCalculator tax;
    private final JdbcTemplate jdbc;
    private final RegionDirectory regions;

    CartLinePricingStage(ProductQueryService products, PricingService prices,
                         PricingContextFactory pricingContexts, TaxCalculator tax,
                         JdbcTemplate jdbc, RegionDirectory regions) {
        this.products = products;
        this.prices = prices;
        this.pricingContexts = pricingContexts;
        this.tax = tax;
        this.jdbc = jdbc;
        this.regions = regions;
    }

    /** Subtotal and tax for the whole cart, with each line's figures written onto it. */
    record LineTotals(BigDecimal subtotal, BigDecimal taxTotal) {}

    LineTotals apply(Cart cart) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        TaxCalculator.Destination destination = destinationOf(cart);
        PricingContext pricingContext = pricingContext(cart);

        for (CartEntry entry : cart.getEntries()) {
            VariantSummary variant = requireSellable(entry.getVariantId());

            // The cart's own market, not the store's: a cart priced without it
            // cannot see market-specific prices at all, and a catalogue priced
            // per market would have no price to offer.
            ContextualPrice price = prices.resolvePrice(pricingContext,
                    PriceRequest.sku(variant.id(), variant.productId(),
                        BigDecimal.valueOf(entry.getQuantity())))
                .orElseThrow(() -> BusinessException.unprocessable("cart.unpriced",
                    "No price is available for " + variant.sku()));

            Money lineGross = price.sellingPrice().multiply(entry.getQuantity());
            TaxBreakdown breakdown = variant.taxClassId() == null
                ? null
                : tax.onGrossLine(variant.taxClassId(), lineGross, destination, Instant.now(),
                    cart.getStoreId());

            BigDecimal lineTax = breakdown == null ? BigDecimal.ZERO : breakdown.tax().amount();

            // Free: the variant is already resolved for pricing, so describing the
            // line costs no extra query. Doing it here rather than at add-time is
            // what lets the description track corrections while still surviving
            // the product being deleted — the calculation refuses the cart before
            // this point when the lookup misses, so the previous values stand.
            entry.describe(variant.productId(), variant.sku(), variant.productName(),
                cart.getCurrency());
            entry.applyPricing(price, BigDecimal.ZERO, lineTax);

            subtotal = subtotal.add(entry.getLineTotal());
            taxTotal = taxTotal.add(lineTax);
        }
        return new LineTotals(subtotal, taxTotal);
    }

    /**
     * Delegated rather than derived here.
     *
     * <p>This stage used to read the customer's segments and resolve the active
     * contract itself, with the same SQL the product page kept its own copy of.
     * Whichever of the two drifted first would have quoted a price the other did
     * not charge, and nothing would have failed.
     */
    private PricingContext pricingContext(Cart cart) {
        return pricingContexts.forCart(cart.getStoreId(), cart.getWebsiteId(),
            cart.getWebsiteMarketId(), cart.getMarketId(), cart.getChannelId(),
            cart.getCountry(), cart.getCurrency(), cart.getCustomerId(),
            cart.getOrganizationId(), Instant.now());
    }

    /**
     * Where this cart is going, for tax.
     *
     * <p>The delivery address wins when there is one: tax is owed where the
     * parcel lands, and a market may cover several countries. The market's own
     * country stands in before an address is chosen, so a cart is taxed
     * plausibly from the first line rather than untaxed until checkout — and it
     * is re-taxed the moment a real address arrives, because every mutation
     * recalculates.
     */
    private TaxCalculator.Destination destinationOf(Cart cart) {
        if (cart.getDeliveryAddressId() != null) {
            List<TaxCalculator.Destination> found = jdbc.query(
                "SELECT country, state FROM address WHERE id = ?",
                (rs, n) -> destination(rs.getString("country"), rs.getString("state")),
                cart.getDeliveryAddressId());
            if (!found.isEmpty()) return found.get(0);
        }
        // Then the market's country, then the store's. Tax matching is strict —
        // an unknown destination matches no rate and yields zero — so the caller
        // owes it the best country it knows. Without the store fallback a cart on
        // a deployment that has not configured markets would be taxed at zero on
        // every line, which is a worse failure than the arbitrary regional rate
        // the strictness was introduced to prevent.
        String country = cart.getCountry() != null ? cart.getCountry() : storeCountry(cart);
        return country == null
            ? TaxCalculator.Destination.UNKNOWN
            // The region of an inline address, once placement has recorded it.
            : new TaxCalculator.Destination(country, cart.getShipRegion());
    }

    /**
     * An address's destination, its state resolved to the region code tax rates
     * are keyed on. A saved address holds the state's name ("New York"); a rate
     * holds its code ("NY"). An unrecognised state is no region at all, so only
     * country-wide rates apply — never a guess.
     */
    private TaxCalculator.Destination destination(String country, String state) {
        return new TaxCalculator.Destination(country,
            regions.resolve(country, state).map(RegionDirectory.Region::code).orElse(null));
    }

    private String storeCountry(Cart cart) {
        List<String> rows = jdbc.query("SELECT country FROM store WHERE id = ?",
            (rs, n) -> rs.getString(1), cart.getStoreId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Copied verbatim from DefaultCartService: the message and codes are contract. */
    private VariantSummary requireSellable(java.util.UUID variantId) {
        VariantSummary variant = products.findVariant(variantId)
            .orElseThrow(() -> BusinessException.notFound("Variant", variantId));
        if (!variant.isSellable()) {
            throw BusinessException.unprocessable("cart.not_sellable",
                "%s is %s and cannot be ordered".formatted(variant.sku(), variant.status()));
        }
        return variant;
    }
}
