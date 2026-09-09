package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * Which warehouses a store draws on, and in what priority order —
 * {@code store_warehouse} (store_id, warehouse_id, priority), which already
 * existed (V1) and is already read by the {@code inventory} module's own
 * {@code WarehouseQueryRepository} for order sourcing and BOPIS pickup
 * lookups; it simply had no admin write API before this. JDBC throughout,
 * including the "available warehouses" read against the {@code inventory}
 * module's own table: the {@code store} module has no compile-time
 * dependency on {@code inventory}, the same "read the foreign table
 * directly rather than add a module dependency" choice
 * {@link WebsiteDirectory} already makes for {@code catalog}'s benefit.
 */
public interface StoreWarehouseService {

    record WarehouseRef(UUID id, String code, String name, String warehouseType, boolean active) {}

    record AssignmentView(UUID storeId, UUID warehouseId, String warehouseCode,
                          String warehouseName, int priority) {}

    /** Every warehouse, for the assignment screen's picker — active or not, so a disabled one stays visible. */
    List<WarehouseRef> availableWarehouses();

    List<AssignmentView> listByStore(UUID storeId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code store.warehouse_already_assigned}) if this warehouse is
     *         already assigned to this store.
     */
    AssignmentView assign(UUID storeId, UUID warehouseId);

    void unassign(UUID storeId, UUID warehouseId);

    /** Higher runs first — {@code WarehouseQueryRepository} already sources by {@code priority DESC}. */
    AssignmentView setPriority(UUID storeId, UUID warehouseId, int priority);
}
