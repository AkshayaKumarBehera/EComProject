package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One EAV row. Exactly one value column is populated — enforced by a database
 * CHECK as well as by construction, because this table is also written by bulk
 * catalogue imports that bypass the domain model.
 */
@Entity
@Table(name = "product_attribute_value")
public class ProductAttributeValue {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private AttributeDefinition attribute;

    @Column(name = "locale", length = 20)      private String locale;
    @Column(name = "string_value")             private String stringValue;
    @Column(name = "number_value")             private BigDecimal numberValue;
    @Column(name = "boolean_value")            private Boolean booleanValue;
    @Column(name = "date_value")               private LocalDate dateValue;
    @Column(name = "option_id")                private UUID optionId;
    @Column(name = "position", nullable = false) private int position;

    protected ProductAttributeValue() {}

    private ProductAttributeValue(UUID productId, AttributeDefinition attribute, String locale) {
        this.productId = productId;
        this.attribute = attribute;
        this.locale = locale;
    }

    static ProductAttributeValue text(UUID p, AttributeDefinition a, String loc, String v) {
        var r = new ProductAttributeValue(p, a, loc); r.stringValue = v; return r;
    }
    static ProductAttributeValue number(UUID p, AttributeDefinition a, String loc, BigDecimal v) {
        var r = new ProductAttributeValue(p, a, loc); r.numberValue = v; return r;
    }
    static ProductAttributeValue flag(UUID p, AttributeDefinition a, String loc, boolean v) {
        var r = new ProductAttributeValue(p, a, loc); r.booleanValue = v; return r;
    }
    static ProductAttributeValue date(UUID p, AttributeDefinition a, String loc, LocalDate v) {
        var r = new ProductAttributeValue(p, a, loc); r.dateValue = v; return r;
    }
    static ProductAttributeValue option(UUID p, AttributeDefinition a, String loc, UUID optionId) {
        var r = new ProductAttributeValue(p, a, loc); r.optionId = optionId; return r;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public AttributeDefinition getAttribute() { return attribute; }
    public String getLocale() { return locale; }
    public String getStringValue() { return stringValue; }
    public BigDecimal getNumberValue() { return numberValue; }
    public Boolean getBooleanValue() { return booleanValue; }
    public LocalDate getDateValue() { return dateValue; }
    public UUID getOptionId() { return optionId; }
    public int getPosition() { return position; }

    void setPosition(int position) { this.position = position; }
}
