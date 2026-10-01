package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.pricing.api.PriceSource;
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "price_list_id", nullable = false)
    private PriceList priceList;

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

    @Column(name = "max_qty")
    private Integer maxQty;

    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to")   private Instant validTo;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "mrp", precision = 19, scale = 4)
    private BigDecimal mrp;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_source", nullable = false, length = 30)
    private PriceSource priceSource = PriceSource.MANUAL;

    @Column(name = "base_price_entry_id") private UUID basePriceEntryId;
    @Column(name = "fx_rate_id") private UUID fxRateId;
    @Column(name = "fx_rate_used", precision = 24, scale = 12) private BigDecimal fxRateUsed;
    @Column(name = "fx_calculated_price", precision = 19, scale = 4) private BigDecimal fxCalculatedPrice;
    @Column(name = "merchant_override", nullable = false) private boolean merchantOverride;
    @Column(name = "created_by", length = 120) private String createdBy;
    @Column(name = "updated_by", length = 120) private String updatedBy;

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
    public PriceRow maxQty(Integer q) { this.maxQty = q; return this; }
    public PriceRow inList(PriceList list) { this.priceList = list; return this; }
    public PriceRow mrp(BigDecimal m) { this.mrp = m; return this; }
    public PriceRow window(Instant from, Instant to) { this.validFrom = from; this.validTo = to; return this; }
    public PriceRow authoredBy(String actor) { this.createdBy = actor; this.updatedBy = actor; return this; }

    public UUID getVariantId() { return variantId; }
    public PriceList getPriceList() { return priceList; }
    public UUID getProductId() { return productId; }
    public UUID getPriceGroupId() { return priceGroupId; }
    public UUID getSegmentId() { return segmentId; }
    public UUID getMarketId() { return marketId; }
    public UUID getStoreId() { return storeId; }
    public String getCurrency() { return currency; }
    public int getMinQty() { return minQty; }
    public Integer getMaxQty() { return maxQty; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getMrp() { return mrp; }
    public PriceSource getPriceSource() { return priceSource; }
    public UUID getBasePriceEntryId() { return basePriceEntryId; }
    public UUID getFxRateId() { return fxRateId; }
    public BigDecimal getFxRateUsed() { return fxRateUsed; }
    public BigDecimal getFxCalculatedPrice() { return fxCalculatedPrice; }
    public boolean isMerchantOverride() { return merchantOverride; }

    public PriceRow source(PriceSource source, UUID baseEntryId, UUID rateId,
                           BigDecimal rateUsed, BigDecimal calculatedPrice,
                           boolean merchantOverride) {
        this.priceSource = source;
        this.basePriceEntryId = baseEntryId;
        this.fxRateId = rateId;
        this.fxRateUsed = rateUsed;
        this.fxCalculatedPrice = calculatedPrice;
        this.merchantOverride = merchantOverride;
        return this;
    }

    /** Corrects the money on an existing row, leaving its targeting alone. */
    public void reprice(BigDecimal amount, BigDecimal mrp, String actor) {
        this.amount = amount;
        this.mrp = mrp;
        this.updatedBy = actor;
        // Editing a generated value is a commercial decision. Preserve its
        // lineage for audit, but protect it from automatic regeneration.
        if (priceSource == PriceSource.FX_DERIVED) this.merchantOverride = true;
    }

    /**
     * Ends this price now.
     *
     * <p>Closes the window rather than deleting the row, so what something cost
     * last Tuesday survives a dispute, a chargeback or a tax query.
     */
    public void withdraw(Instant at, String actor) {
        this.validTo = at;
        this.updatedBy = actor;
    }

    public boolean isValidAt(Instant at) {
        return (priceList == null || priceList.isValidAt(at))
            && (validFrom == null || !at.isBefore(validFrom))
            && (validTo   == null || at.isBefore(validTo));
    }

    public boolean containsQuantity(int quantity) {
        return quantity >= minQty && (maxQty == null || quantity <= maxQty);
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
