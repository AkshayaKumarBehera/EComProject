package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.persistence.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
class DefaultInventoryService implements InventoryService {

    private final StockLevelRepository stock;
    private final StockReservationRepository reservations;
    private final ProductQueryService products;
    private final InventoryEvents events;
    private final com.fashion.commerce.inventory.persistence.WarehouseQueryRepository warehouses;

    DefaultInventoryService(StockLevelRepository stock, StockReservationRepository reservations,
                            ProductQueryService products, InventoryEvents events,
                            com.fashion.commerce.inventory.persistence.WarehouseQueryRepository warehouses) {
        this.stock = stock; this.reservations = reservations;
        this.products = products;
        this.events = events;
        this.warehouses = warehouses;
    }

    @Override
    @Transactional(readOnly = true)
    public int available(UUID variantId, UUID warehouseId) {
        return stock.findByVariantIdAndWarehouseId(variantId, warehouseId)
            .map(StockLevel::available)
            .orElse(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminStockLevel> levelsFor(UUID variantId) {
        return stock.findByVariantId(variantId).stream()
            .map(level -> {
                var warehouse = warehouses.byId(level.getWarehouseId()).orElse(null);
                return new AdminStockLevel(level.getWarehouseId(),
                    warehouse == null ? null : warehouse.code(),
                    warehouse == null ? null : warehouse.name(),
                    level.getQuantityOnHand(), level.getQuantityReserved(), level.getSafetyStock(),
                    level.available());
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductStockLevel> levelsForProduct(String productCode) {
        return stock.findByProductCode(productCode).stream()
            .map(row -> new ProductStockLevel(
                (UUID) row[0], (String) row[1],
                (UUID) row[2], (String) row[3], (String) row[4], (Boolean) row[5],
                ((Number) row[6]).intValue(), ((Number) row[7]).intValue(),
                ((Number) row[8]).intValue(), ((Number) row[9]).intValue()))
            .toList();
    }

    /**
     * REQUIRES_NEW so a failed reservation does not poison a caller's transaction:
     * running out of stock is an expected outcome, not an error.
     */
    @Override
    @Transactional(readOnly = true)
    public int availableInStore(UUID variantId, UUID storeId) {
        return stock.availableInStore(variantId, storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public int availableInMarket(UUID variantId, UUID storeId, UUID websiteMarketId) {
        return stock.availableInMarket(variantId, storeId, websiteMarketId);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<UUID, Integer> availableInMarket(java.util.Collection<UUID> variantIds,
                                                          UUID storeId, UUID websiteMarketId) {
        return stock.availableInMarketBatch(variantIds, storeId, websiteMarketId);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<com.fashion.commerce.inventory.api.StockLocation> collectionPointsFor(
            UUID variantId, UUID storeId, UUID websiteMarketId,
            Double latitude, Double longitude) {
        return warehouses.collectionPoints(variantId, storeId, websiteMarketId, latitude, longitude);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean reserve(UUID variantId, UUID warehouseId, int quantity,
                           ReservationRef ref, Duration ttl) {
        if (quantity < 1) throw new IllegalArgumentException("quantity must be >= 1");

        StockLevel level = stock.findByVariantIdAndWarehouseId(variantId, warehouseId)
            // A variant never stocked at this location is simply not available
            // here. Reporting "not found" would surface to the customer as though
            // the endpoint or the product were missing, which is both confusing
            // and wrong — it is an availability answer, not a lookup failure.
            .orElse(null);
        if (level == null) return false;

        // Atomic conditional decrement — the WHERE clause re-checks availability
        // at write time, so two concurrent callers cannot both succeed on the last unit.
        if (stock.tryReserve(level.getId(), quantity) == 0) {
            return false;
        }

        reservations.save(new StockReservation(
            level.getId(), ref.type(), ref.id(), quantity, Instant.now().plus(ttl)));
        return true;
    }

    @Override
    @Transactional
    public void release(UUID reservationId) {
        StockReservation r = reservations.findById(reservationId)
            .orElseThrow(() -> BusinessException.notFound("StockReservation", reservationId));
        if (!r.isActive()) return;                 // idempotent

        // Marked before the stock update, never after. stock.release is a
        // @Modifying(clearAutomatically = true) bulk query: it detaches every
        // managed entity in the persistence context, so a status change applied
        // afterwards is silently dropped — the stock came back but the
        // reservation stayed HELD. flushAutomatically = true on that same query
        // is what writes this change out.
        r.release();
        stock.release(r.getStockLevelId(), r.getQuantity());
    }

    @Override
    @Transactional
    public void commit(UUID reservationId) {
        StockReservation reservation = reservations.findById(reservationId)
            .orElseThrow(() -> BusinessException.notFound("StockReservation", reservationId));
        if (!reservation.isActive()) {
            throw BusinessException.conflict("stock.reservation_not_active",
                "The stock reservation can no longer be completed");
        }

        // Persist the terminal status before the bulk update clears the JPA
        // context. Both changes remain one transaction: a failed consume rolls
        // the status back as well as the stock quantities.
        reservation.consume();
        reservations.flush();
        if (stock.consumeReserved(reservation.getStockLevelId(), reservation.getQuantity()) == 0) {
            throw BusinessException.conflict("stock.reservation_inconsistent",
                "The reserved stock is no longer available to complete this sale");
        }
    }

    @Override
    @Transactional
    public void releaseAllFor(String referenceType, UUID referenceId) {
        List<StockReservation> active =
            reservations.findByReferenceTypeAndReferenceId(referenceType, referenceId).stream()
                .filter(StockReservation::isActive)   // idempotent, same as release(UUID)
                .toList();
        if (active.isEmpty()) return;

        // Every status change first, then a single flush, then the bulk stock
        // updates — see release(UUID) for why the order matters. It is worse in
        // a loop: the first stock.release detaches the whole list, so even a
        // mutate-then-update pairing would lose every iteration after the first.
        List<Released> pending = active.stream()
            .map(r -> new Released(r.getStockLevelId(), r.getQuantity()))
            .toList();
        active.forEach(StockReservation::release);
        reservations.flush();

        pending.forEach(p -> stock.release(p.stockLevelId(), p.quantity()));
    }

    /** What a released reservation was holding, captured before the context is cleared. */
    private record Released(UUID stockLevelId, int quantity) {}

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<UUID, Integer> availableInStore(
            java.util.Collection<UUID> variantIds, UUID storeId) {
        return stock.availableInStoreBatch(variantIds, storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<com.fashion.commerce.inventory.api.StockLocation> collectionPointsFor(
            UUID variantId, UUID storeId, Double latitude, Double longitude) {
        return warehouses.collectionPoints(variantId, storeId, latitude, longitude);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<com.fashion.commerce.inventory.api.StockLocation>
            collectionPointsIn(UUID storeId) {
        return warehouses.collectionPoints(null, storeId, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<com.fashion.commerce.inventory.api.StockLocation>
            collectionPointFor(UUID variantId, String storeName) {
        return warehouses.collectionPoint(variantId, storeName);
    }

    // ---------------------------------------------------------- stock keeping

    @Override
    @Transactional
    public void receive(UUID variantId, UUID warehouseId, int quantity) {
        if (quantity <= 0) {
            throw BusinessException.unprocessable("stock.not_positive",
                "A receipt must be for at least one unit");
        }
        level(variantId, warehouseId).receive(quantity);
        announce(variantId, "received");
    }

    @Override
    @Transactional
    public void adjust(UUID variantId, UUID warehouseId, int countedQuantity, String reason) {
        if (countedQuantity < 0) {
            // A negative count is a data-entry error, not a shortage. Shortages
            // are expressed by counting fewer units than are reserved, which
            // available() already reports honestly.
            throw BusinessException.unprocessable("stock.negative_count",
                "A stock count cannot be negative");
        }
        StockLevel stock = level(variantId, warehouseId);
        if (stock.getQuantityOnHand() == countedQuantity) return;   // nothing moved

        stock.adjustTo(countedQuantity);
        announce(variantId, "counted");
    }

    @Override
    @Transactional
    public void setSafetyStock(UUID variantId, UUID warehouseId, int safetyStock) {
        if (safetyStock < 0) {
            throw BusinessException.unprocessable("stock.negative_safety",
                "Safety stock cannot be negative");
        }
        StockLevel stock = level(variantId, warehouseId);
        if (stock.getSafetyStock() == safetyStock) return;

        stock.setSafetyStock(safetyStock);
        // Changes what is sellable online without a single unit moving, so a
        // projection that ignored it would keep offering held-back stock.
        announce(variantId, "safety-stock");
    }

    @Override
    @Transactional(readOnly = true)
    public long countLowStock() {
        return stock.countLowStock();
    }

    /**
     * The stock row for a SKU at a location, created on first receipt.
     *
     * <p>A variant with no row has never been stocked there, which is a
     * different thing from being out of stock — and receiving the first delivery
     * is exactly when the row should come into existence.
     */
    private StockLevel level(UUID variantId, UUID warehouseId) {
        return stock.findByVariantIdAndWarehouseId(variantId, warehouseId)
            .orElseGet(() -> stock.save(new StockLevel(variantId, warehouseId, 0)));
    }

    private void announce(UUID variantId, String reason) {
        products.findVariant(variantId).ifPresent(variant ->
            events.stockChanged(variant.productId(), variant.productCode(), reason));
    }
}
