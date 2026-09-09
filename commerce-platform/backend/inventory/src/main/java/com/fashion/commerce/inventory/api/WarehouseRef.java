package com.fashion.commerce.inventory.api;

import java.util.UUID;

/**
 * A fulfilment location, as other modules need to see it.
 *
 * <p>{@code stateCode} and {@code gstRegistrationId} are here because the origin
 * decides the tax position of anything dispatched from it — the sourcing choice
 * and the invoicing choice are the same choice.
 */
public record WarehouseRef(UUID id, String code, String name, String type,
                           String stateCode, UUID gstRegistrationId,
                           boolean shipsOrders, boolean pickupEnabled,
                           boolean sourcingEnabled) {

    public boolean canSource() { return shipsOrders && sourcingEnabled; }
}
