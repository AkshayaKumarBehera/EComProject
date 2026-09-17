package com.fashion.commerce.inventory.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Generic inventory-location read boundary. A location may be a retail store,
 * warehouse, fulfilment center, dark store, or partner-operated site.
 */
public interface InventoryLocationDirectory {

    Optional<InventoryLocationRef> byId(UUID inventoryLocationId);

    List<InventoryLocationRef> sourcingCandidates(UUID storeId);
}
