package com.fashion.commerce.billing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

/**
 * One GST registration — always one per (entity, state).
 *
 * <p>This is the reason invoice numbering cannot be global. A retailer
 * dispatching from West Bengal and Odisha holds two registrations, and an order
 * split across both produces two invoices under two different GSTINs with
 * different tax splits.
 */
@Entity
@Table(name = "gst_registration")
public class GstRegistration extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "legal_entity_id", nullable = false)
    private LegalEntity legalEntity;

    /** GST state code: two numeric digits. '19' West Bengal, '21' Odisha. */
    @Column(name = "state_code", nullable = false, length = 2)
    private String stateCode;

    @Column(name = "state_name", nullable = false, length = 80)
    private String stateName;

    @Column(name = "gstin", nullable = false, unique = true, length = 15)
    private String gstin;

    @Column(name = "invoice_series_prefix", nullable = false, length = 20)
    private String invoiceSeriesPrefix;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected GstRegistration() {}

    public GstRegistration(LegalEntity legalEntity, String stateCode, String stateName,
                           String gstin, String invoiceSeriesPrefix) {
        // The GSTIN carries its own state code in the first two characters. The
        // database enforces this too; failing here gives a usable message instead
        // of a constraint name.
        if (gstin == null || gstin.length() != 15) {
            throw new IllegalArgumentException("GSTIN must be 15 characters: " + gstin);
        }
        if (!gstin.startsWith(stateCode)) {
            throw new IllegalArgumentException(
                "GSTIN %s does not belong to state %s".formatted(gstin, stateCode));
        }
        this.legalEntity = legalEntity;
        this.stateCode = stateCode;
        this.stateName = stateName;
        this.gstin = gstin;
        this.invoiceSeriesPrefix = invoiceSeriesPrefix;
    }

    public LegalEntity getLegalEntity() { return legalEntity; }
    public String getStateCode() { return stateCode; }
    public String getStateName() { return stateName; }
    public String getGstin() { return gstin; }
    @jakarta.persistence.Column(name = "credit_note_series_prefix", length = 12)
    private String creditNoteSeriesPrefix;

    /**
     * The credit-note prefix, derived unless one was configured.
     *
     * <p>Derived rather than duplicated so the two series cannot drift apart:
     * a stored copy of "WB-CN" survives a rename of the invoice prefix to
     * something else and then refers to a series nobody recognises.
     */
    public String getCreditNoteSeriesPrefix() {
        return creditNoteSeriesPrefix == null || creditNoteSeriesPrefix.isBlank()
            ? invoiceSeriesPrefix + "-CN"
            : creditNoteSeriesPrefix;
    }

    public String getInvoiceSeriesPrefix() { return invoiceSeriesPrefix; }
    public boolean isActive() { return active; }
}
