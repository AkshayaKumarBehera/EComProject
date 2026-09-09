package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.util.*;

/**
 * The sellable SKU. Lives INSIDE the Product aggregate — a SKU has no meaning
 * outside its style, and the two change together.
 */
@Entity
@Table(name = "product_variant")
public class ProductVariant extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "sku", nullable = false, unique = true, length = 80)
    private String sku;

    @Column(name = "ean", length = 20)
    private String ean;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "position", nullable = false)
    private int position;

    @ElementCollection
    @CollectionTable(name = "product_variant_axis_value",
        joinColumns = @JoinColumn(name = "variant_id"))
    @MapKeyJoinColumn(name = "axis_id")
    @Column(name = "axis_value_id")
    private Map<VariantAxis, UUID> axisValues = new HashMap<>();

    protected ProductVariant() {}
    ProductVariant(Product product, String sku) { this.product = product; this.sku = sku; }

    public Product getProduct() { return product; }
    public String getSku() { return sku; }
    public String getEan() { return ean; }
    public String getStatus() { return status; }
    public int getPosition() { return position; }
    public Map<VariantAxis, UUID> getAxisValues() { return Collections.unmodifiableMap(axisValues); }

    public void setEan(String ean) { this.ean = ean; }

    /** Package-private: a new variant's position is decided by the service that also knows every sibling's, like {@code Category.moveTo}. */
    void place(int position) { this.position = position; }

    public void setAxisValue(VariantAxis axis, VariantAxisValue value) {
        if (!value.getAxis().getCode().equals(axis.getCode())) {
            throw new IllegalArgumentException(
                "Value %s does not belong to axis %s".formatted(value.getCode(), axis.getCode()));
        }
        axisValues.put(axis, value.getId());
    }

    public void discontinue() { this.status = "DISCONTINUED"; }
}
