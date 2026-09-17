package com.fashion.commerce.inventory.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_reservation")
public class StockReservation {

    @Id @GeneratedValue
    private UUID id;

    @Column(name = "stock_level_id", nullable = false) private UUID stockLevelId;
    @Column(name = "reference_type", nullable = false, length = 20) private String referenceType;
    @Column(name = "reference_id", nullable = false)  private UUID referenceId;
    @Column(name = "quantity", nullable = false)      private int quantity;
    @Column(name = "status", nullable = false, length = 20) private String status = "HELD";
    @Column(name = "expires_at")  private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    protected StockReservation() {}
    public StockReservation(UUID stockLevelId, String referenceType, UUID referenceId,
                            int quantity, Instant expiresAt) {
        this.stockLevelId = stockLevelId; this.referenceType = referenceType;
        this.referenceId = referenceId; this.quantity = quantity; this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public UUID getStockLevelId() { return stockLevelId; }
    public int getQuantity() { return quantity; }
    public String getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }

    public void confirm() { this.status = "CONFIRMED"; }
    public void consume() { this.status = "CONSUMED"; }
    public void release() { this.status = "RELEASED"; }
    public void expire()  { this.status = "EXPIRED"; }
    public boolean isActive() { return "HELD".equals(status) || "CONFIRMED".equals(status); }
}
