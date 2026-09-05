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
}
