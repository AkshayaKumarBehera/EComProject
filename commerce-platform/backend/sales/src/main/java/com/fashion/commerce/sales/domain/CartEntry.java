package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;
import com.fashion.commerce.pricing.api.ContextualPrice;
import com.fashion.commerce.pricing.api.PromotionPolicy;

@Entity
@Table(name = "cart_entry")
public class CartEntry extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @Column(name = "variant_id", nullable = false) private UUID variantId;
    @Column(name = "quantity",   nullable = false) private int quantity;

    @Column(name = "base_unit_price", nullable = false) private BigDecimal baseUnitPrice = BigDecimal.ZERO;
    @Column(name = "discount_amount", nullable = false) private BigDecimal discountAmount = BigDecimal.ZERO;
    @Column(name = "tax_amount",      nullable = false) private BigDecimal taxAmount      = BigDecimal.ZERO;
    @Column(name = "line_total",      nullable = false) private BigDecimal lineTotal      = BigDecimal.ZERO;
    @Column(name = "list_price", nullable = false) private BigDecimal listPrice = BigDecimal.ZERO;
    @Column(name = "effective_unit_price", nullable = false) private BigDecimal effectiveUnitPrice = BigDecimal.ZERO;
    @Column(name = "price_source", nullable = false, length = 30) private String priceSource = "MANUAL";
    @Column(name = "price_list_id") private UUID priceListId;
    @Column(name = "price_entry_id") private UUID priceEntryId;
    @Column(name = "price_calculated_at") private Instant priceCalculatedAt;
    /**
     * Whether a cart-level voucher may touch this line.
     *
     * <p>Persisted, not derived. It was @Transient, which made the promotion
     * suppression depend on pricing having run earlier in the same in-memory
     * pass — true today by the pipeline's ordering, and silently false for any
     * future path that discounts a cart loaded from the database. The failure
     * would be a contract price discounted twice, with plausible-looking totals.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "promotion_policy", nullable = false, length = 40)
    private PromotionPolicy promotionPolicy = PromotionPolicy.ALLOW_PROMOTIONS;

    /**
     * What this line is, as last priced.
     *
     * <p>Refreshed on every calculation rather than frozen at add-time: frozen
     * would mean a corrected product name never reaches the cart.
     *
     * <p>It does not protect against a deleted product — {@code variant_id} is
     * {@code ON DELETE CASCADE}, so the line goes with it. Its purpose is that the
     * row is readable on its own, by anything that has a cart but no catalogue.
     */
    @Column(name = "product_id")                    private UUID productId;
    @Column(name = "currency", length = 3)          private String currency;
    @Column(name = "sku", length = 80)              private String sku;
    @Column(name = "product_name", length = 255)    private String productName;

    @Column(name = "is_gift",  nullable = false) private boolean gift;
    @Column(name = "position", nullable = false) private int position;

    protected CartEntry() {}

    CartEntry(Cart cart, UUID variantId, int quantity, int position) {
        this.cart = cart;
        this.variantId = variantId;
        this.quantity = quantity;
        this.position = position;
    }

    public Cart getCart() { return cart; }
    public UUID getVariantId() { return variantId; }
    public int getQuantity() { return quantity; }
    public BigDecimal getBaseUnitPrice() { return baseUnitPrice; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public BigDecimal getListPrice() { return listPrice; }
    public BigDecimal getEffectiveUnitPrice() { return effectiveUnitPrice; }
    public String getPriceSource() { return priceSource; }
    public UUID getPriceListId() { return priceListId; }
    public UUID getPriceEntryId() { return priceEntryId; }
    public Instant getPriceCalculatedAt() { return priceCalculatedAt; }
    public PromotionPolicy getPromotionPolicy() { return promotionPolicy; }
    public boolean isGift() { return gift; }

    void setQuantity(int quantity) {
        this.quantity = quantity;
        cart.invalidate();
    }

    /** Called only by the calculation pipeline — never from a request payload. */
    public UUID getProductId() { return productId; }
    public String getCurrency() { return currency; }
    public String getSku() { return sku; }
    public String getProductName() { return productName; }

    /**
     * Records what this line is, in the currency it is quoted in.
     *
     * <p>Called on every calculation while the product resolves, so the line
     * tracks corrections. When the lookup fails the calculation refuses the cart
     * before reaching here, and the previous values stay — which is the case this
     * exists for.
     */
    void describe(UUID productId, String sku, String productName, String currency) {
        this.productId = productId;
        this.sku = sku;
        this.productName = productName;
        this.currency = currency;
    }

    void applyPricing(BigDecimal unitPrice, BigDecimal discount, BigDecimal tax) {
        this.baseUnitPrice = unitPrice;
        this.discountAmount = discount;
        this.taxAmount = tax;
        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity)).subtract(discount);
    }

    void applyPricing(ContextualPrice price, BigDecimal discount, BigDecimal tax) {
        this.listPrice = price.listPrice().amount();
        this.baseUnitPrice = price.sellingPrice().amount();
        this.effectiveUnitPrice = price.sellingPrice().amount();
        this.discountAmount = discount;
        this.taxAmount = tax;
        this.lineTotal = effectiveUnitPrice.multiply(BigDecimal.valueOf(quantity)).subtract(discount);
        this.priceSource = price.source().name();
        this.priceListId = price.priceListId();
        this.priceEntryId = price.priceEntryId();
        this.priceCalculatedAt = price.calculatedAt();
        this.promotionPolicy = price.promotionPolicy();
    }
}
