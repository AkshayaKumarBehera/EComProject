package com.fashion.commerce.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** A GST slab grouping — SAP's ProductTaxGroup analog. Every {@code TaxRate} belongs to one. */
@Entity
@Table(name = "tax_class")
public class TaxClass {

    @Id
    @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "hsn_code", length = 10)
    private String hsnCode;

    protected TaxClass() {}

    public TaxClass(String code, String name, String hsnCode) {
        this.code = code;
        this.name = name;
        this.hsnCode = hsnCode;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getHsnCode() { return hsnCode; }

    public void rename(String name, String hsnCode) {
        this.name = name;
        this.hsnCode = hsnCode;
    }
}
