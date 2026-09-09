package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.StoreWarehouseService.AssignmentView;
import com.fashion.commerce.store.api.StoreWarehouseService.WarehouseRef;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Which warehouses a store draws on — see {@code StoreWarehouseService}'s own javadoc. */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/warehouses")
class StoreWarehouseController {

    private final StoreOperationsService operations;

    StoreWarehouseController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping("/available")
    List<WarehouseRef> available(@PathVariable UUID storeId) {
        return operations.availableWarehouses();
    }

    @GetMapping
    List<AssignmentView> list(@PathVariable UUID storeId) {
        return operations.listWarehouseAssignments(storeId);
    }

    record AssignRequest(UUID warehouseId) {}

    @PostMapping
    AssignmentView assign(@PathVariable UUID storeId, @RequestBody AssignRequest request) {
        return operations.assignWarehouse(storeId, request.warehouseId());
    }

    @DeleteMapping("/{warehouseId}")
    void unassign(@PathVariable UUID storeId, @PathVariable UUID warehouseId) {
        operations.unassignWarehouse(storeId, warehouseId);
    }

    record PriorityRequest(int priority) {}

    @PatchMapping("/{warehouseId}/priority")
    AssignmentView setPriority(@PathVariable UUID storeId, @PathVariable UUID warehouseId,
                               @RequestBody PriorityRequest request) {
        return operations.setWarehousePriority(storeId, warehouseId, request.priority());
    }
}
