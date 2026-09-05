package com.fashion.commerce.sales.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One line of a return.
 *
 * <p>Quality control is per line because a single parcel routinely holds one
 * garment fit to resell and one that is not — a worn dress and an unopened
 * scarf come back in the same bag. A single outcome on the request cannot say
 * that, and the difference decides both what is restocked and what is refunded.
 */
@Entity
@Table(name = "return_entry")
public class ReturnEntry {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false) private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_request_id", nullable = false)
    private ReturnRequest returnRequest;

    @Column(name = "order_entry_id", nullable = false) private UUID orderEntryId;
    @Column(name = "quantity", nullable = false)       private int quantity;

    @Column(name = "refund_amount", precision = 19, scale = 4) private BigDecimal refundAmount;
    @Column(name = "restocked", nullable = false)               private boolean restocked;
    @Column(name = "qc_outcome", length = 20)                   private String qcOutcome;
    @Column(name = "qc_note", length = 500)                     private String qcNote;

    protected ReturnEntry() {}

    public ReturnEntry(UUID orderEntryId, int quantity) {
        this.orderEntryId = orderEntryId;
        this.quantity = quantity;
    }

    void attachTo(ReturnRequest request) { this.returnRequest = request; }

    public void inspect(boolean passed, String note) {
        this.qcOutcome = passed ? "PASSED" : "FAILED";
        this.qcNote = note;
    }

    public void setRefundAmount(BigDecimal amount) { this.refundAmount = amount; }
    public void markRestocked() { this.restocked = true; }

    public UUID getId() { return id; }
    public UUID getOrderEntryId() { return orderEntryId; }
    public int getQuantity() { return quantity; }
    public BigDecimal getRefundAmount() { return refundAmount; }
    public boolean isRestocked() { return restocked; }
    public String getQcOutcome() { return qcOutcome; }

    public boolean passedQc() { return "PASSED".equals(qcOutcome); }
}
