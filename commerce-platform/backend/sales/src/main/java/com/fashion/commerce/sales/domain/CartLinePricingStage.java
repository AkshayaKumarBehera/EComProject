package com.fashion.commerce.sales.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceResolver;
import com.fashion.commerce.pricing.api.ResolvedPrice;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.money.Money;
import com.fashion.commerce.tax.api.TaxBreakdown;
import com.fashion.commerce.tax.api.TaxCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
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
    private final PriceResolver prices;
    private final TaxCalculator tax;

    CartLinePricingStage(ProductQueryService products, PriceResolver prices, TaxCalculator tax) {
        this.products = products;
        this.prices = prices;
        this.tax = tax;
    }

    /** Subtotal and tax for the whole cart, with each line's figures written onto it. */
    record LineTotals(BigDecimal subtotal, BigDecimal taxTotal) {}

    LineTotals apply(Cart cart) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;

        for (CartEntry entry : cart.getEntries()) {
            VariantSummary variant = requireSellable(entry.getVariantId());

            // The cart's own market, not the store's: a cart priced without it
            // cannot see market-specific prices at all, and a catalogue priced
            // per market would have no price to offer.
            ResolvedPrice price = prices.resolve(new PriceQuery(
                    variant.id(), variant.productId(), null, Set.of(),
                    cart.getStoreId(), cart.getMarketId(), cart.getCurrency(),
                    entry.getQuantity(), Instant.now()))
                .orElseThrow(() -> BusinessException.unprocessable("cart.unpriced",
                    "No price is available for " + variant.sku()));

            Money lineGross = price.amount().multiply(entry.getQuantity());
            TaxBreakdown breakdown = variant.taxClassId() == null
                ? null
                : tax.onGrossLine(variant.taxClassId(), lineGross, Instant.now());

            BigDecimal lineTax = breakdown == null ? BigDecimal.ZERO : breakdown.tax().amount();

            // Free: the variant is already resolved for pricing, so describing the
            // line costs no extra query. Doing it here rather than at add-time is
            // what lets the description track corrections while still surviving
            // the product being deleted — the calculation refuses the cart before
            // this point when the lookup misses, so the previous values stand.
            entry.describe(variant.productId(), variant.sku(), variant.productName(),
                cart.getCurrency());
            entry.applyPricing(price.amount().amount(), BigDecimal.ZERO, lineTax);

            subtotal = subtotal.add(entry.getLineTotal());
            taxTotal = taxTotal.add(lineTax);
        }
        return new LineTotals(subtotal, taxTotal);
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
