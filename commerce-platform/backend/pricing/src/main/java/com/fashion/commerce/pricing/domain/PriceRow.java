package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The europe1 PDTRow shape, preserved because it is dimensionally complete:
 *   price = f(target, segment, store, currency, qty-break, date-range)
 *
 * Exactly one of variantId / productId / priceGroupId is set — enforced by a
 * DB CHECK. That exclusive arc is what lets one table serve SKU-level,
 * style-level and group-level pricing without three near-identical tables.
 */
@Entity
@Table(name = "price_row")
public class PriceRow extends BaseEntity {

    @Column(name = "variant_id")      private UUID variantId;
    @Column(name = "product_id")      private UUID productId;
    @Column(name = "price_group_id")  private UUID priceGroupId;
    @Column(name = "segment_id")      private UUID segmentId;
    @Column(name = "store_id")        private UUID storeId;
    /** NULL applies to every market; a market row wins where one exists. */
    @Column(name = "market_id")       private UUID marketId;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "min_qty", nullable = false)
    private int minQty = 1;

    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to")   private Instant validTo;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "mrp", precision = 19, scale = 4)
    private BigDecimal mrp;

    protected PriceRow() {}

    public static PriceRow forVariant(UUID variantId, String currency, BigDecimal amount) {
        PriceRow r = new PriceRow();
        r.variantId = variantId; r.currency = currency; r.amount = amount;
        return r;
    }

    public static PriceRow forProduct(UUID productId, String currency, BigDecimal amount) {
        PriceRow r = new PriceRow();
        r.productId = productId; r.currency = currency; r.amount = amount;
        return r;
    }

    public static PriceRow forPriceGroup(UUID groupId, String currency, BigDecimal amount) {
        PriceRow r = new PriceRow();
        r.priceGroupId = groupId; r.currency = currency; r.amount = amount;
        return r;
    }

    public PriceRow segment(UUID s) { this.segmentId = s; return this; }
    public PriceRow store(UUID s)   { this.storeId = s; return this; }
    public PriceRow market(UUID m)  { this.marketId = m; return this; }
    public PriceRow minQty(int q)   { this.minQty = q; return this; }
    public PriceRow mrp(BigDecimal m) { this.mrp = m; return this; }
    public PriceRow window(Instant from, Instant to) { this.validFrom = from; this.validTo = to; return this; }

    public UUID getVariantId() { return variantId; }
    public UUID getProductId() { return productId; }
    public UUID getPriceGroupId() { return priceGroupId; }
    public UUID getSegmentId() { return segmentId; }
    public UUID getMarketId() { return marketId; }
    public UUID getStoreId() { return storeId; }
    public String getCurrency() { return currency; }
    public int getMinQty() { return minQty; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getMrp() { return mrp; }

    /** Corrects the money on an existing row, leaving its targeting alone. */
    public void reprice(BigDecimal amount, BigDecimal mrp) {
        this.amount = amount;
        this.mrp = mrp;
    }

    /**
     * Ends this price now.
     *
     * <p>Closes the window rather than deleting the row, so what something cost
     * last Tuesday survives a dispute, a chargeback or a tax query.
     */
    public void withdraw(Instant at) {
        this.validTo = at;
    }

    public boolean isValidAt(Instant at) {
        return (validFrom == null || !at.isBefore(validFrom))
            && (validTo   == null || at.isBefore(validTo));
    }

    /**
     * Specificity score — higher wins. A SKU price must beat a style price,
     * which must beat a group price; a segment- or store-targeted row beats an
     * untargeted one. Without a deterministic order here, which price a shopper
     * sees would depend on row insertion order.
     */
    public int specificity() {
        int score = 0;
        if (variantId != null)      score += 100;
        else if (productId != null) score += 50;
        else                        score += 10;
        if (segmentId != null) score += 20;
        // Market outscores store deliberately. A market price is the narrower
        // statement — it names where the shopper is buying, not merely which
        // brand they are buying from — so India's ₹3,499 must beat a
        // store-wide figure for the same SKU rather than tie with it.
        if (marketId != null)  score += 8;
        if (storeId != null)   score += 5;
        return score;
    }
}
