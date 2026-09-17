package com.fashion.commerce.inventory.api;

import java.util.UUID;

/**
 * Location-neutral inventory vocabulary for new consumers. Existing warehouse
 * APIs remain source-compatible while the underlying warehouse table acts as
 * the polymorphic inventory-location store.
 */
public record InventoryLocationRef(UUID id, String code, String name, String type,
                                   boolean pickupEnabled, boolean shipsOrders,
                                   boolean sourcingEnabled) {}
