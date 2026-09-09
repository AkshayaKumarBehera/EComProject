package com.fashion.commerce.sales.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

/** An immutable order line. {@code variantId} is nullable so a deleted product
 *  cannot cascade away a historical line — the snapshot columns carry the truth. */
@Entity
@Table(name = "order_entry")
public class OrderEntry {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @Column(name = "variant_id")                            private UUID variantId;
    @Column(name = "sku",          nullable = false, length = 80)  private String sku;
    @Column(name = "product_name", nullable = false, length = 255) private String productName;
    @Column(name = "quantity",     nullable = false)               private int quantity;

    @Column(name = "base_unit_price", nullable = false) private BigDecimal baseUnitPrice;
    @Column(name = "discount_amount", nullable = false) private BigDecimal discountAmount = BigDecimal.ZERO;
    @Column(name = "tax_amount",      nullable = false) private BigDecimal taxAmount = BigDecimal.ZERO;
    @Column(name = "tax_rate")                          private BigDecimal taxRate;
    @Column(name = "line_total",      nullable = false) private BigDecimal lineTotal;
    @Column(name = "is_gift",  nullable = false) private boolean gift;
    @Column(name = "position", nullable = false) private int position;

    protected OrderEntry() {}

    OrderEntry(CustomerOrder order, UUID variantId, String sku, String productName, int quantity,
               BigDecimal baseUnitPrice, BigDecimal taxAmount, BigDecimal taxRate,
               BigDecimal lineTotal, int position) {
        this.order = order;
        this.variantId = variantId;
        this.sku = sku;
        this.productName = productName;
        this.quantity = quantity;
        this.baseUnitPrice = baseUnitPrice;
        this.taxAmount = taxAmount;
        this.taxRate = taxRate;
        this.lineTotal = lineTotal;
        this.position = position;
    }

    public UUID getId() { return id; }
    public UUID getVariantId() { return variantId; }
    public String getSku() { return sku; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public BigDecimal getBaseUnitPrice() { return baseUnitPrice; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
