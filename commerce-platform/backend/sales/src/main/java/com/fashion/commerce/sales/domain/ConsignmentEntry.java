package com.fashion.commerce.sales.domain;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "consignment_entry")
public class ConsignmentEntry {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consignment_id", nullable = false)
    private Consignment consignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_entry_id", nullable = false)
    private OrderEntry orderEntry;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    protected ConsignmentEntry() {}

    ConsignmentEntry(Consignment consignment, OrderEntry orderEntry, int quantity) {
        this.consignment = consignment;
        this.orderEntry = orderEntry;
        this.quantity = quantity;
    }

    public UUID getId() { return id; }
    public OrderEntry getOrderEntry() { return orderEntry; }
    public int getQuantity() { return quantity; }

    /**
     * Reduces what this parcel actually carries, after a warehouse reports it
     * could only fill part of the line. The remainder does not vanish — the
     * caller moves it onto a back-order consignment — so this never runs on
     * its own.
     */
    void reduceTo(int remaining) {
        if (remaining < 1) {
            throw new IllegalArgumentException("A parcelled line cannot drop below one unit; "
                + "remove the line instead");
        }
        this.quantity = remaining;
    }
}
