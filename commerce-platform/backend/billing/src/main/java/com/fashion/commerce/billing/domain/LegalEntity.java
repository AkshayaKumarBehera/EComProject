package com.fashion.commerce.billing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

/**
 * The company that makes the sale.
 *
 * <p>First-class rather than a column on {@code store} because each brand
 * settles to its own bank account: the entity owns the merchant ID, the
 * settlement account and — through {@link GstRegistration} — the invoice series.
 */
@Entity
@Table(name = "legal_entity")
public class LegalEntity extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "pan", length = 10)
    private String pan;

    @Column(name = "registered_address", length = 500)
    private String registeredAddress;

    @Column(name = "settlement_account_ref", length = 120)
    private String settlementAccountRef;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected LegalEntity() {}

    public LegalEntity(String code, String legalName) {
        this.code = code;
        this.legalName = legalName;
    }

    public String getCode() { return code; }
    public String getLegalName() { return legalName; }
    public String getPan() { return pan; }
    public boolean isActive() { return active; }

    public LegalEntity pan(String pan) { this.pan = pan; return this; }
    public LegalEntity settlementAccountRef(String ref) { this.settlementAccountRef = ref; return this; }
}
