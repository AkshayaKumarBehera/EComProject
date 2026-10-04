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

    // Stamped at dispatch rather than read back through the warehouse: a site
    // can be re-contracted from one 3PL to another, and a parcel that has
    // already shipped must keep saying who really shipped it — the same
    // reasoning the GST fields above are stamped rather than re-derived.
    @Column(name = "fulfilment_mode", length = 20)     private String fulfilmentMode;
    @Column(name = "fulfilment_partner_id")            private UUID fulfilmentPartnerId;
    @Column(name = "partner_reference", length = 120)  private String partnerReference;
    @Column(name = "dispatched_at")                    private Instant dispatchedAt;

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
            case "READY_FOR_PICKUP", "PICKED_UP" -> this.status = state;
            default -> { }
        }
    }

    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getShippedAt() { return shippedAt; }
    public String getCarrier() { return carrier; }
    public String getTrackingId() { return trackingId; }
    public String getFulfilmentMode() { return fulfilmentMode; }
    public UUID getFulfilmentPartnerId() { return fulfilmentPartnerId; }
    public String getPartnerReference() { return partnerReference; }
    public Instant getDispatchedAt() { return dispatchedAt; }
    public boolean isDispatched() { return dispatchedAt != null; }

    /**
     * Records that a fulfilment source accepted this parcel.
     *
     * <p>Until this existed, {@code carrier} and {@code tracking_id} were
     * columns nothing ever wrote: the schema described a tracked shipment and
     * the code never produced one, so no customer could be told where their
     * parcel was. Returns already captured both at pickup — this is the
     * outbound half that was missing.
     *
     * <p>A drop-ship vendor commonly accepts without labelling, so carrier and
     * tracking stay null here and arrive later by callback ({@link #track}).
     * The parcel is still dispatched: the vendor has it.
     */
    void recordDispatch(String fulfilmentMode, UUID fulfilmentPartnerId, String partnerReference,
                        String carrier, String trackingId, Instant at) {
        this.fulfilmentMode = fulfilmentMode;
        this.fulfilmentPartnerId = fulfilmentPartnerId;
        this.partnerReference = partnerReference;
        if (carrier != null) this.carrier = carrier;
        if (trackingId != null) this.trackingId = trackingId;
        this.dispatchedAt = at;
    }

    /**
     * Sources a back order — the one parcel that starts without a warehouse,
     * because it was created out of another warehouse's shortfall and nobody
     * has found stock for it yet.
     */
    void assignWarehouse(UUID warehouseId) {
        this.warehouseId = warehouseId;
    }

    /**
     * Records that a source has picked and packed this parcel but not released
     * it — the two-phase 3PL path. Deliberately does not set
     * {@code dispatchedAt}: the parcel is on their dock, not on the road, and
     * treating staged as dispatched would let it be reported shipped.
     */
    void recordPreparation(String fulfilmentMode, UUID fulfilmentPartnerId, String partnerReference) {
        this.fulfilmentMode = fulfilmentMode;
        this.fulfilmentPartnerId = fulfilmentPartnerId;
        this.partnerReference = partnerReference;
        this.status = "PACKED";
    }

    public boolean isPrepared() { return "PACKED".equals(status); }

    /**
     * Fills in a carrier booking that arrived after dispatch — the drop-ship
     * case, where the vendor labels the parcel on its own schedule.
     */
    void track(String carrier, String trackingId) {
        if (carrier != null) this.carrier = carrier;
        if (trackingId != null) this.trackingId = trackingId;
    }
    public List<ConsignmentEntry> getEntries() { return Collections.unmodifiableList(entries); }

    void addEntry(OrderEntry orderEntry, int quantity) {
        entries.add(new ConsignmentEntry(this, orderEntry, quantity));
    }

    /**
     * Drops a line this parcel no longer carries — a line the warehouse could
     * not fill at all, whose units have moved to a back order. orphanRemoval
     * deletes the row; leaving it at zero would put a phantom line on the
     * invoice this parcel raises.
     */
    void removeEntry(ConsignmentEntry entry) {
        entries.remove(entry);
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

    /**
     * Goods leaving India: zero-rated exports, so neither CGST+SGST nor IGST
     * applies and there is no Indian place of supply to record. The invoice is
     * still issued against the origin's registration.
     */
    void assignExport(UUID gstRegistrationId) {
        this.gstRegistrationId = gstRegistrationId;
        this.placeOfSupplyState = null;
        this.taxTreatment = "EXPORT";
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
