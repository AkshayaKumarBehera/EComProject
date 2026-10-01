package com.fashion.commerce.tax.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tax_rate")
public class TaxRate {

    @Id @GeneratedValue
    private UUID id;

    @Column(name = "tax_class_id", nullable = false)
    private UUID taxClassId;

    @Column(name = "country", nullable = false, length = 2)
    private String country = "IN";

    @Column(name = "region", length = 80)
    private String region;

    @Column(name = "rate", nullable = false, precision = 9, scale = 6)
    private BigDecimal rate;

    /**
     * EXCLUSIVE lower bound: this rate applies when itemValue > minItemValue.
     * Exclusivity is deliberate — Indian apparel is taxed at the lower rate up to
     * and INCLUDING ₹1,000, so an inclusive bound would tax exactly ₹1,000 wrongly.
     */
    @Column(name = "min_item_value", precision = 19, scale = 4)
    private BigDecimal minItemValue;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_to")
    private Instant validTo;

    /** Null is the platform rate; set, it belongs to one store and overrides it there. */
    @Column(name = "store_id")
    private UUID storeId;

    protected TaxRate() {}
    public TaxRate(UUID taxClassId, BigDecimal rate, BigDecimal minItemValue, Instant validFrom) {
        this.taxClassId = taxClassId; this.rate = rate;
        this.minItemValue = minItemValue; this.validFrom = validFrom;
    }

    public TaxRate(UUID taxClassId, String country, String region, BigDecimal rate,
                   BigDecimal minItemValue, Instant validFrom, Instant validTo) {
        this(taxClassId, rate, minItemValue, validFrom);
        if (country != null && !country.isBlank()) this.country = country;
        this.region = region;
        this.validTo = validTo;
    }

    public UUID getId() { return id; }
    public UUID getStoreId() { return storeId; }
    public void assignToStore(UUID storeId) { this.storeId = storeId; }
    public UUID getTaxClassId() { return taxClassId; }
    public String getCountry() { return country; }
    public String getRegion() { return region; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getMinItemValue() { return minItemValue == null ? BigDecimal.ZERO : minItemValue; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }

    public boolean appliesTo(BigDecimal itemValue, Instant at) {
        boolean inWindow = !at.isBefore(validFrom) && (validTo == null || at.isBefore(validTo));
        return inWindow && itemValue.compareTo(getMinItemValue()) > 0;
    }
}
