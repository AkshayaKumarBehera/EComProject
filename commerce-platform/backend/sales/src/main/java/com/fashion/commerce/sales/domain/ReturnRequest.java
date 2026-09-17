package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * One customer's request to send something back.
 *
 * <p>The status ladder is a transition table rather than a set of setters,
 * because the sequence carries money: refunding before receiving the goods, or
 * restocking before quality control, are both one careless call away otherwise.
 * A rejected transition names both states so the log says what was attempted.
 */
@Entity
@Table(name = "return_request")
public class ReturnRequest extends BaseEntity {

    /** Which states may follow which. Anything absent is refused. */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
        "REQUESTED",        Set.of("APPROVED", "REJECTED", "CANCELLED"),
        "APPROVED",         Set.of("PICKUP_SCHEDULED", "CANCELLED"),
        "PICKUP_SCHEDULED", Set.of("IN_TRANSIT", "CANCELLED"),
        "IN_TRANSIT",       Set.of("RECEIVED"),
        "RECEIVED",         Set.of("QC_PASSED", "QC_FAILED"),
        // A failed inspection can still be refunded as a goodwill decision, so
        // the path exists — but it has to be taken deliberately.
        "QC_PASSED",        Set.of("REFUNDED"),
        "QC_FAILED",        Set.of("REFUNDED", "REJECTED"));

    @Column(name = "order_id", nullable = false)  private UUID orderId;
    @Column(name = "customer_id")                 private UUID customerId;
    @Column(name = "code", nullable = false, length = 40) private String code;
    @Column(name = "status", nullable = false, length = 30) private String status = "REQUESTED";
    @Column(name = "reason", nullable = false, length = 60) private String reason;
    @Column(name = "comment", length = 1000)      private String comment;

    @Column(name = "refund_destination", nullable = false, length = 30)
    private String refundDestination = "ORIGINAL_INSTRUMENT";

    @Column(name = "order_delivered_at")  private Instant orderDeliveredAt;
    @Column(name = "pickup_carrier", length = 80)     private String pickupCarrier;
    @Column(name = "pickup_tracking_id", length = 120) private String pickupTrackingId;
    @Column(name = "pickup_scheduled_at") private Instant pickupScheduledAt;
    @Column(name = "received_at")         private Instant receivedAt;
    @Column(name = "received_warehouse_id") private UUID receivedWarehouseId;

    @Column(name = "qc_outcome_note", length = 500) private String qcOutcomeNote;
    @Column(name = "qc_by", length = 120)           private String qcBy;
    @Column(name = "qc_at")                          private Instant qcAt;

    @Column(name = "refund_entry_id")   private UUID refundEntryId;
    @Column(name = "refund_reference", length = 120) private String refundReference;
    @Column(name = "refund_total", precision = 19, scale = 4) private BigDecimal refundTotal;
    @Column(name = "refunded_at")       private Instant refundedAt;
    @Column(name = "rejection_reason", length = 300) private String rejectionReason;

    @OneToMany(mappedBy = "returnRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReturnEntry> entries = new ArrayList<>();

    protected ReturnRequest() {}

    public ReturnRequest(UUID orderId, UUID customerId, String code, String reason,
                         String comment, String refundDestination, Instant orderDeliveredAt) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.code = code;
        this.reason = reason;
        this.comment = comment;
        this.refundDestination = refundDestination;
        this.orderDeliveredAt = orderDeliveredAt;
    }

    public void addEntry(ReturnEntry entry) {
        entry.attachTo(this);
        entries.add(entry);
    }

    // ------------------------------------------------------------ transitions

    private void moveTo(String next) {
        if (!TRANSITIONS.getOrDefault(status, Set.of()).contains(next)) {
            throw BusinessException.unprocessable("return.invalid_transition",
                "A return cannot go from %s to %s".formatted(status, next));
        }
        this.status = next;
    }

    public void approve() { moveTo("APPROVED"); }

    public void reject(String why) {
        moveTo("REJECTED");
        this.rejectionReason = why;
    }

    public void cancel() { moveTo("CANCELLED"); }

    public void schedulePickup(String carrier, String trackingId, Instant at) {
        moveTo("PICKUP_SCHEDULED");
        this.pickupCarrier = carrier;
        this.pickupTrackingId = trackingId;
        this.pickupScheduledAt = at;
    }

    public void markInTransit() { moveTo("IN_TRANSIT"); }

    public void markReceived(Instant at, UUID receivedWarehouseId) {
        moveTo("RECEIVED");
        this.receivedAt = at;
        this.receivedWarehouseId = receivedWarehouseId;
    }

    /** Passes only if every line passed; one damaged garment fails the request. */
    public void recordQc(String inspector, String note) {
        boolean allPassed = entries.stream().allMatch(ReturnEntry::passedQc);
        moveTo(allPassed ? "QC_PASSED" : "QC_FAILED");
        this.qcBy = inspector;
        this.qcOutcomeNote = note;
        this.qcAt = Instant.now();
    }

    /**
     * Refuses a refund from a state that has not reached inspection.
     *
     * <p>Checked before anything is computed so the caller hears the real
     * objection. Working out the refund first meant a return still sitting at
     * REQUESTED was rejected for having "nothing to refund" — true, but it sent
     * whoever read it looking at the wrong thing entirely.
     */
    public void ensureRefundable() {
        if (!TRANSITIONS.getOrDefault(status, Set.of()).contains("REFUNDED")) {
            throw BusinessException.unprocessable("return.invalid_transition",
                "A return cannot go from %s to REFUNDED".formatted(status));
        }
    }

    public void markRefunded(UUID refundEntryId, String reference, BigDecimal total) {
        moveTo("REFUNDED");
        this.refundEntryId = refundEntryId;
        this.refundReference = reference;
        this.refundTotal = total;
        this.refundedAt = Instant.now();
    }

    // ---------------------------------------------------------------- reading

    public UUID getOrderId() { return orderId; }
    public UUID getCustomerId() { return customerId; }
    public String getCode() { return code; }
    public String getStatus() { return status; }
    public String getReason() { return reason; }
    public String getComment() { return comment; }
    public String getRefundDestination() { return refundDestination; }
    public String getRejectionReason() { return rejectionReason; }
    public BigDecimal getRefundTotal() { return refundTotal; }
    public Instant getRefundedAt() { return refundedAt; }
    public Instant getReceivedAt() { return receivedAt; }
    public UUID getReceivedWarehouseId() { return receivedWarehouseId; }
    public String getPickupTrackingId() { return pickupTrackingId; }
    public List<ReturnEntry> getEntries() { return Collections.unmodifiableList(entries); }

    public boolean isSettled() {
        return Set.of("REFUNDED", "REJECTED", "CANCELLED").contains(status);
    }

    /** Lines fit to sell again — the only ones that go back into stock. */
    public List<ReturnEntry> restockable() {
        return entries.stream().filter(ReturnEntry::passedQc).toList();
    }
}
