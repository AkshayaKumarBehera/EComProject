package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.StoreLocationService.LocationCommand;
import com.fashion.commerce.store.api.StoreLocationService.LocationView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** A store's physical/operational locations — see {@code StoreLocation}'s own javadoc. */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/locations")
class StoreLocationController {

    private final StoreOperationsService operations;

    StoreLocationController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    List<LocationView> list(@PathVariable UUID storeId) {
        return operations.listLocations(storeId);
    }

    record LocationRequest(
        @NotBlank String code, @NotBlank String name, @NotBlank String addressLine1, String addressLine2,
        @NotBlank String city, String region, String postalCode, @NotBlank String country,
        String contactName, String contactEmail, String contactPhone,
        BigDecimal latitude, BigDecimal longitude, String timezone, String locationType) {}

    @PostMapping
    LocationView create(@PathVariable UUID storeId, @Valid @RequestBody LocationRequest request) {
        return operations.createLocation(storeId, toCommand(request));
    }

    @PutMapping("/{locationId}")
    LocationView update(@PathVariable UUID storeId, @PathVariable UUID locationId,
                        @Valid @RequestBody LocationRequest request) {
        return operations.updateLocation(locationId, toCommand(request));
    }

    @DeleteMapping("/{locationId}")
    void delete(@PathVariable UUID storeId, @PathVariable UUID locationId) {
        operations.deleteLocation(locationId);
    }

    @PatchMapping("/{locationId}/primary")
    LocationView setPrimary(@PathVariable UUID storeId, @PathVariable UUID locationId) {
        return operations.setPrimaryLocation(locationId);
    }

    private LocationCommand toCommand(LocationRequest r) {
        return new LocationCommand(r.code(), r.name(), r.addressLine1(), r.addressLine2(), r.city(),
            r.region(), r.postalCode(), r.country(), r.contactName(), r.contactEmail(), r.contactPhone(),
            r.latitude(), r.longitude(), r.timezone(), r.locationType());
    }
}
