package com.fashion.commerce.billing.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * The document that reverses tax already declared on an invoice.
 *
 * <p>Carries its own gap-free serial, separate from the invoice run. Numbering a
 * credit note out of the invoice sequence leaves a hole in the invoice sequence,
 * and a hole is what an assessing officer asks about.
 */
@Entity
@Table(name = "credit_note")
public class CreditNote extends BaseEntity {

    @Column(name = "return_request_id", nullable = false)   private UUID returnRequestId;
    @Column(name = "consignment_id", nullable = false)      private UUID consignmentId;
    @Column(name = "gst_registration_id", nullable = false) private UUID gstRegistrationId;

    @Column(name = "note_number", nullable = false, length = 40)     private String noteNumber;
    @Column(name = "against_invoice", nullable = false, length = 40)  private String againstInvoice;
    @Column(name = "issued_at", nullable = false)                     private Instant issuedAt;

    @Column(name = "place_of_supply_state", nullable = false, length = 2) private String placeOfSupplyState;
    @Column(name = "tax_treatment", nullable = false, length = 20)        private String taxTreatment;

    @Column(name = "taxable_value", nullable = false, precision = 19, scale = 4) private BigDecimal taxableValue;
    @Column(name = "cgst_amount", nullable = false, precision = 19, scale = 4)   private BigDecimal cgstAmount = BigDecimal.ZERO;
    @Column(name = "sgst_amount", nullable = false, precision = 19, scale = 4)   private BigDecimal sgstAmount = BigDecimal.ZERO;
    @Column(name = "igst_amount", nullable = false, precision = 19, scale = 4)   private BigDecimal igstAmount = BigDecimal.ZERO;
    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)  private BigDecimal totalAmount;

    protected CreditNote() {}

    public CreditNote(UUID returnRequestId, UUID consignmentId, UUID gstRegistrationId,
                      String noteNumber, String againstInvoice, String placeOfSupplyState,
                      String taxTreatment, BigDecimal taxableValue, BigDecimal taxAmount) {
        this.returnRequestId = returnRequestId;
        this.consignmentId = consignmentId;
        this.gstRegistrationId = gstRegistrationId;
        this.noteNumber = noteNumber;
        this.againstInvoice = againstInvoice;
        this.placeOfSupplyState = placeOfSupplyState;
        this.taxTreatment = taxTreatment;
        this.taxableValue = taxableValue;
        this.issuedAt = Instant.now();
        this.totalAmount = taxableValue.add(taxAmount);
        split(taxTreatment, taxAmount);
    }

    /**
     * Splits the tax the way the original invoice split it.
     *
     * <p>CGST is halved and SGST takes the remainder rather than being halved
     * too. On an odd number of paise, halving both and rounding each leaves the
     * pair a paisa short or a paisa over — which reconciles to nothing and is
     * exactly the difference an auditor's totals surface.
     */
    private void split(String treatment, BigDecimal taxAmount) {
        switch (treatment) {
            case "INTRA_STATE" -> {
                this.cgstAmount = taxAmount.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                this.sgstAmount = taxAmount.subtract(cgstAmount);
            }
            case "INTER_STATE" -> this.igstAmount = taxAmount;
            default -> { /* EXPORT and EXEMPT carry no tax at all */ }
        }
    }

    public String getNoteNumber() { return noteNumber; }
    public String getAgainstInvoice() { return againstInvoice; }
    public String getTaxTreatment() { return taxTreatment; }
    public UUID getReturnRequestId() { return returnRequestId; }
    public BigDecimal getTaxableValue() { return taxableValue; }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Instant getIssuedAt() { return issuedAt; }
}
