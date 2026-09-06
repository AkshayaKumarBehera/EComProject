package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.InventoryOperationsService;
import com.fashion.commerce.inventory.api.WarehouseAdminService;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseView;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * A fulfilment location — a distribution centre, dark store or retail
 * outlet — never a sales channel; see {@code Store}'s own controller for that.
 */
@RestController
@RequestMapping("/admin/v1/warehouses")
class WarehouseAdminController {

    private final InventoryOperationsService operations;
    private final WarehouseAdminService warehouses;

    WarehouseAdminController(InventoryOperationsService operations, WarehouseAdminService warehouses) {
        this.operations = operations;
        this.warehouses = warehouses;
    }

    @GetMapping
    List<WarehouseView> list() {
        return warehouses.listAll();
    }

    @GetMapping("/{code}")
    WarehouseView one(@PathVariable String code) {
        return warehouses.find(code).orElseThrow(() -> BusinessException.notFound("Warehouse", code));
    }

    record WarehouseDetailsRequest(@NotBlank String name, String displayName, String line1, String line2,
                                   String city, String state, String stateCode, String postalCode,
                                   @NotBlank String country, String phone, boolean pickupEnabled,
                                   boolean shipsOrders, boolean sourcingEnabled, int sourcingPriority) {
        WarehouseAdminService.WarehouseDetails toDetails() {
            return new WarehouseAdminService.WarehouseDetails(name, displayName, line1, line2, city,
                state, stateCode, postalCode, country, phone, pickupEnabled, shipsOrders,
                sourcingEnabled, sourcingPriority);
        }
    }

    record CreateWarehouseRequest(@NotBlank String code, @NotBlank String warehouseType,
                                  @NotBlank String name, String displayName, String line1, String line2,
                                  String city, String state, String stateCode, String postalCode,
                                  @NotBlank String country, String phone, boolean pickupEnabled,
                                  boolean shipsOrders, boolean sourcingEnabled, int sourcingPriority) {}

    @PostMapping
    WarehouseView create(@Valid @RequestBody CreateWarehouseRequest request) {
        var details = new WarehouseAdminService.WarehouseDetails(request.name(), request.displayName(),
            request.line1(), request.line2(), request.city(), request.state(), request.stateCode(),
            request.postalCode(), request.country(), request.phone(), request.pickupEnabled(),
            request.shipsOrders(), request.sourcingEnabled(), request.sourcingPriority());
        return operations.createWarehouse(request.code(), request.warehouseType(), details);
    }

    @PutMapping("/{code}")
    void update(@PathVariable String code, @Valid @RequestBody WarehouseDetailsRequest request) {
        operations.updateWarehouse(code, request.toDetails());
    }

    @PostMapping("/{code}/activate")
    void activate(@PathVariable String code) {
        operations.activateWarehouse(code);
    }

    @PostMapping("/{code}/deactivate")
    void deactivate(@PathVariable String code) {
        operations.deactivateWarehouse(code);
    }
}
