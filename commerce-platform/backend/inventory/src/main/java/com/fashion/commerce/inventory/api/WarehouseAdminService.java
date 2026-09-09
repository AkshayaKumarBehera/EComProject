package com.fashion.commerce.inventory.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates and edits a fulfilment location. {@link WarehouseDirectory} stays
 * the read path every fulfilment-adjacent module uses; this is the write
 * path an admin screen uses, and nothing else should call it.
 */
public interface WarehouseAdminService {

    record WarehouseView(UUID id, String code, String name, String displayName, String warehouseType,
                         boolean pickupEnabled, boolean shipsOrders, String line1, String line2,
                         String city, String state, String stateCode, String postalCode,
                         String country, String phone, boolean sourcingEnabled, int sourcingPriority,
                         boolean active) {}

    record WarehouseDetails(String name, String displayName, String line1, String line2, String city,
                            String state, String stateCode, String postalCode, String country,
                            String phone, boolean pickupEnabled, boolean shipsOrders,
                            boolean sourcingEnabled, int sourcingPriority) {}

    List<WarehouseView> listAll();

    Optional<WarehouseView> find(String code);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    WarehouseView create(String code, String warehouseType, WarehouseDetails details);

    /** @throws com.fashion.commerce.shared.error.BusinessException if no warehouse has this code */
    void update(String code, WarehouseDetails details);

    void activate(String code);

    void deactivate(String code);
}
