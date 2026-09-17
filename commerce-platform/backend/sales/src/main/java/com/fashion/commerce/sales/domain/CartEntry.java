package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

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
}
