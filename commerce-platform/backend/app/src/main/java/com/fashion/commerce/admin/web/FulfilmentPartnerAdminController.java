package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.InventoryOperationsService;
import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService.PartnerDetails;
import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService.PartnerView;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * The 3PL operators and drop-ship vendors a warehouse can dispatch through,
 * and the operation that points a warehouse at one.
 *
 * <p>No migration seeds these: an endpoint URL is environment-specific and
 * belongs to whoever runs the deployment, the same reason no migration seeds
 * a store or a warehouse. Until a real partner is contracted, point
 * {@code endpointUrl} at this deployment's own simulator.
 */
@RestController
@RequestMapping("/admin/v1/fulfilment-partners")
class FulfilmentPartnerAdminController {

    private final InventoryOperationsService operations;

    FulfilmentPartnerAdminController(InventoryOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    List<PartnerView> list() {
        return operations.listFulfilmentPartners();
    }

    record PartnerRequest(@NotBlank String code, @NotBlank String name, @NotBlank String mode,
                          @NotBlank String endpointUrl, String credentialsRef,
                          @PositiveOrZero int leadTimeDays) {
        PartnerDetails toDetails() {
            return new PartnerDetails(name, mode, endpointUrl, credentialsRef, leadTimeDays);
        }
    }

    @PostMapping
    PartnerView create(@Valid @RequestBody PartnerRequest request) {
        return operations.createFulfilmentPartner(request.code(), request.toDetails());
    }

    @PutMapping("/{code}")
    PartnerView update(@PathVariable String code, @Valid @RequestBody PartnerRequest request) {
        return operations.updateFulfilmentPartner(code, request.toDetails());
    }

    @PostMapping("/{code}/deactivate")
    void deactivate(@PathVariable String code) {
        operations.deactivateFulfilmentPartner(code);
    }

    @PostMapping("/{code}/activate")
    void activate(@PathVariable String code) {
        operations.activateFulfilmentPartner(code);
    }

    record AssignRequest(@NotBlank String fulfilmentMode, String partnerCode) {}

    /**
     * Lives here rather than on the warehouse controller because it is the
     * partner relationship being edited, and because it is the one warehouse
     * write that can fail on a partner's own state (wrong mode, deactivated).
     */
    @PutMapping("/assignments/{warehouseCode}")
    WarehouseView assign(@PathVariable String warehouseCode, @Valid @RequestBody AssignRequest request) {
        return operations.assignFulfilmentSource(warehouseCode, request.fulfilmentMode(),
            request.partnerCode());
    }
}
