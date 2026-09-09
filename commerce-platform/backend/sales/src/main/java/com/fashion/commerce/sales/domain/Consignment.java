package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

/**
 * One parcel from one origin.
 *
 * <p>The GST fields live here rather than on the order because they are decided
 * by the origin: a two-store order produces two invoices, under two registrations,
 * potentially with different tax treatments for the same customer.
 */
@Entity
@Table(name = "consignment")
public class Consignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @Column(name = "code", nullable = false, unique = true, length = 40) private String code;
    @Column(name = "warehouse_id")                                       private UUID warehouseId;

    @Column(name = "status", nullable = false, length = 30) private String status = "PENDING";

    @Column(name = "gst_registration_id")                       private UUID gstRegistrationId;
    @Column(name = "place_of_supply_state", length = 2)         private String placeOfSupplyState;
    @Column(name = "tax_treatment", length = 20)                private String taxTreatment;
    @Column(name = "invoice_number", length = 40)               private String invoiceNumber;
    @Column(name = "invoice_issued_at")                         private Instant invoiceIssuedAt;

    @Column(name = "carrier", length = 80)      private String carrier;
    @Column(name = "tracking_id", length = 120) private String trackingId;
    @Column(name = "shipped_at")   private Instant shippedAt;
    @Column(name = "delivered_at") private Instant deliveredAt;
    @Column(name = "declined_at")  private Instant declinedAt;
    @Column(name = "decline_reason", length = 200) private String declineReason;

    @OneToMany(mappedBy = "consignment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ConsignmentEntry> entries = new ArrayList<>();

    protected Consignment() {}

    Consignment(CustomerOrder order, String code, UUID warehouseId) {
        this.order = order;
        this.code = code;
        this.warehouseId = warehouseId;
    }

    public CustomerOrder getOrder() { return order; }
    public String getCode() { return code; }
    public UUID getWarehouseId() { return warehouseId; }
    public String getStatus() { return status; }
    public UUID getGstRegistrationId() { return gstRegistrationId; }
    public String getPlaceOfSupplyState() { return placeOfSupplyState; }
    public String getTaxTreatment() { return taxTreatment; }
    public String getInvoiceNumber() { return invoiceNumber; }
    /**
     * Stamps the parcel's own milestones from the fulfilment process.
     *
     * <p>The process tracks the order's state; the return window is measured
     * from the parcel's delivery, and until this existed nothing ever wrote
     * delivered_at — so no return could ever be raised, because every order
     * looked undelivered forever.
     */
    void stamp(String state, Instant at) {
        switch (state) {
            case "SHIPPED"   -> { if (shippedAt == null) shippedAt = at; this.status = state; }
            case "DELIVERED" -> { if (deliveredAt == null) deliveredAt = at; this.status = state; }
            default -> { }
        }
    }

    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getShippedAt() { return shippedAt; }
    public String getCarrier() { return carrier; }
    public String getTrackingId() { return trackingId; }
    public List<ConsignmentEntry> getEntries() { return Collections.unmodifiableList(entries); }

    void addEntry(OrderEntry orderEntry, int quantity) {
        entries.add(new ConsignmentEntry(this, orderEntry, quantity));
    }

    /**
     * Fixes the tax position of this parcel.
     *
     * <p>Intra-state when the goods do not cross a state boundary, inter-state
     * otherwise. Stored rather than derived on read because a registration's
     * details can be corrected later and an issued invoice must not silently
     * change its tax composition afterwards.
     */
    void assignTax(UUID gstRegistrationId, String originStateCode, String destinationStateCode) {
        this.gstRegistrationId = gstRegistrationId;
        this.placeOfSupplyState = destinationStateCode;
        this.taxTreatment = originStateCode.equals(destinationStateCode)
            ? "INTRA_STATE" : "INTER_STATE";
    }

    void assignInvoice(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
        this.invoiceIssuedAt = Instant.now();
    }

    public void decline(String reason) {
        this.status = "CANCELLED";
        this.declinedAt = Instant.now();
        this.declineReason = reason;
    }
}
