package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.inventory.api.WarehouseRef;
import com.fashion.commerce.inventory.persistence.WarehouseQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultWarehouseDirectory implements WarehouseDirectory {

    private final WarehouseQueryRepository warehouses;

    DefaultWarehouseDirectory(WarehouseQueryRepository warehouses) {
        this.warehouses = warehouses;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WarehouseRef> byId(UUID warehouseId) {
        return warehouses.byId(warehouseId).map(DefaultWarehouseDirectory::toRef);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WarehouseRef> byCode(String code) {
        return warehouses.byCode(code).map(DefaultWarehouseDirectory::toRef);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarehouseRef> sourcingCandidates(UUID storeId) {
        return warehouses.sourcingCandidates(storeId).stream()
            .map(DefaultWarehouseDirectory::toRef).toList();
    }

    private static WarehouseRef toRef(WarehouseQueryRepository.Row r) {
        return new WarehouseRef(r.id(), r.code(), r.name(), r.type(), r.stateCode(),
            r.gstRegistrationId(), r.shipsOrders(), r.pickupEnabled(), r.sourcingEnabled());
    }
}
