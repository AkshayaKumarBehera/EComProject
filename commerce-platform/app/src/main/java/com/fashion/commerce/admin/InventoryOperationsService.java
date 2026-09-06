package com.fashion.commerce.admin;

import com.fashion.commerce.inventory.api.WarehouseAdminService;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseDetails;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseView;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Warehouse writes, audited — the same reason {@link MerchandisingService}
 * exists rather than a controller calling a module directly. Stock
 * movements (receive/count/safety-stock) stay on {@code MerchandisingService},
 * where they already lived before warehouse management existed; this is
 * warehouse configuration only, not stock.
 */
@Service
public class InventoryOperationsService {

    private final WarehouseAdminService warehouses;
    private final StaffAudit audit;

    InventoryOperationsService(WarehouseAdminService warehouses, StaffAudit audit) {
        this.warehouses = warehouses;
        this.audit = audit;
    }

    @Transactional
    public WarehouseView createWarehouse(String code, String warehouseType, WarehouseDetails details) {
        WarehouseView created = warehouses.create(code, warehouseType, details);
        audit.record("WAREHOUSE_CREATED", "WAREHOUSE", code, Map.of("name", details.name()));
        return created;
    }

    @Transactional
    public void updateWarehouse(String code, WarehouseDetails details) {
        warehouses.update(code, details);
        audit.record("WAREHOUSE_UPDATED", "WAREHOUSE", code, Map.of("name", details.name()));
    }

    @Transactional
    public void activateWarehouse(String code) {
        warehouses.activate(code);
        audit.record("WAREHOUSE_ACTIVATED", "WAREHOUSE", code, Map.of());
    }

    @Transactional
    public void deactivateWarehouse(String code) {
        warehouses.deactivate(code);
        audit.record("WAREHOUSE_DEACTIVATED", "WAREHOUSE", code, Map.of());
    }
}
