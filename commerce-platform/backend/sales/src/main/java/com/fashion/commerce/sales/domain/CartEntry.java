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
    void applyPricing(BigDecimal unitPrice, BigDecimal discount, BigDecimal tax) {
        this.baseUnitPrice = unitPrice;
        this.discountAmount = discount;
        this.taxAmount = tax;
        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity)).subtract(discount);
    }
}
