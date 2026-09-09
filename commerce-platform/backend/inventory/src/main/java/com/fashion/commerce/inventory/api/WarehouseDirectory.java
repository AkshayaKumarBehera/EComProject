package com.fashion.commerce.inventory.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WarehouseDirectory {

    Optional<WarehouseRef> byId(UUID warehouseId);

    Optional<WarehouseRef> byCode(String code);

    /**
     * Locations this store may dispatch from, in preference order.
     *
     * <p>Wave 2 returns them DC-first by configured priority, which is the agreed
     * default policy. The weighted distance/quantity scorer replaces the ordering
     * in Wave 4 without changing this signature.
     */
    List<WarehouseRef> sourcingCandidates(UUID storeId);
}
