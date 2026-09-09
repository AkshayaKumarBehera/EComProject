package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.util.UUID;

/**
 * available = on_hand - reserved - safety_stock   (spike A-3/A-4)
 *
 * A retail store is just a warehouse with type RETAIL_STORE, so this one model
 * serves both a distribution centre and a shop floor.
 */
@Entity
@Table(name = "stock_level")
public class StockLevel extends BaseEntity {

    @Column(name = "variant_id", nullable = false)   private UUID variantId;
    @Column(name = "warehouse_id", nullable = false) private UUID warehouseId;

    @Column(name = "quantity_on_hand", nullable = false)  private int quantityOnHand;
    @Column(name = "quantity_reserved", nullable = false) private int quantityReserved;
    @Column(name = "safety_stock", nullable = false)      private int safetyStock;

    protected StockLevel() {}
    public StockLevel(UUID variantId, UUID warehouseId, int onHand) {
        this.variantId = variantId; this.warehouseId = warehouseId; this.quantityOnHand = onHand;
    }

    public UUID getVariantId() { return variantId; }
    public UUID getWarehouseId() { return warehouseId; }
    public int getQuantityOnHand() { return quantityOnHand; }
    public int getQuantityReserved() { return quantityReserved; }
    public int getSafetyStock() { return safetyStock; }
    public void setSafetyStock(int s) { this.safetyStock = s; }

    public void receive(int quantity) { this.quantityOnHand += quantity; }

    /**
     * Replaces on-hand with a counted figure.
     *
     * <p>Reserved quantity is deliberately left alone: those units are promised
     * to orders that already exist, and a miscount on a shelf does not un-promise
     * them. The result can leave {@link #available()} negative, which is the
     * truth — more has been sold than the count found — and the sourcing rules
     * clamp it at zero rather than pretending otherwise.
     */
    public void adjustTo(int countedQuantity) { this.quantityOnHand = countedQuantity; }

    public int available() { return quantityOnHand - quantityReserved - safetyStock; }
}
