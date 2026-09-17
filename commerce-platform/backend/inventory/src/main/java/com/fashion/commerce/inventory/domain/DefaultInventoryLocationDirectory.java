package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.InventoryLocationDirectory;
import com.fashion.commerce.inventory.api.InventoryLocationRef;
import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.inventory.api.WarehouseRef;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Transitional adapter over the established warehouse-backed stock model.
 * New code can use location-neutral terms without breaking current warehouse
 * administration or stock-reservation APIs.
 */
@Component
class DefaultInventoryLocationDirectory implements InventoryLocationDirectory {

    private final WarehouseDirectory warehouses;

    DefaultInventoryLocationDirectory(WarehouseDirectory warehouses) {
        this.warehouses = warehouses;
    }

    @Override
    public Optional<InventoryLocationRef> byId(UUID inventoryLocationId) {
        return warehouses.byId(inventoryLocationId).map(DefaultInventoryLocationDirectory::toRef);
    }

    @Override
    public List<InventoryLocationRef> sourcingCandidates(UUID storeId) {
        return warehouses.sourcingCandidates(storeId).stream()
            .map(DefaultInventoryLocationDirectory::toRef)
            .toList();
    }

    private static InventoryLocationRef toRef(WarehouseRef warehouse) {
        return new InventoryLocationRef(warehouse.id(), warehouse.code(), warehouse.name(), warehouse.type(),
            warehouse.pickupEnabled(), warehouse.shipsOrders(), warehouse.sourcingEnabled());
    }
}
