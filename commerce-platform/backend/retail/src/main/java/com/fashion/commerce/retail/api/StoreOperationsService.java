package com.fashion.commerce.retail.api;

import java.util.List;
import java.util.UUID;

/** Future store-associate boundary for pickup, returns and local stock work. */
public interface StoreOperationsService {

    List<PickupTask> pickupTasks(UUID storeLocationId);

    record PickupTask(String orderNumber, UUID storeLocationId, String status) {}
}
