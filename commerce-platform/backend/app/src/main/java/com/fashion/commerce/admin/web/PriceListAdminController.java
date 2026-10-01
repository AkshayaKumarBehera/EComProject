package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.api.PriceListAdminService.PriceListView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.fashion.commerce.admin.PriceOperationsService;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/v1/price-lists")
class PriceListAdminController {
    private final PriceListAdminService lists;
    private final PriceOperationsService operations;

    PriceListAdminController(PriceListAdminService lists, PriceOperationsService operations) {
        this.lists = lists;
        this.operations = operations;
    }

    /**
     * A Price List names a place and a currency, and nothing about who is
     * buying. Customer, organization, contract and customer-group moved to
     * /admin/v1/price-rules and /admin/v1/price-overrides in V60, where one row
     * covers a catalogue instead of one row covering one SKU.
     */
    record Request(@NotBlank String code, @NotBlank String name, UUID storeId,
                   UUID websiteMarketId, UUID marketId, @NotBlank String currency,
                   String priceType, PromotionPolicy promotionPolicy, int priority,
                   boolean fxFallbackEnabled, Instant validFrom, Instant validTo) {
        PriceListCommand command() {
            return new PriceListCommand(code, name, storeId, websiteMarketId, marketId, currency,
                priceType, promotionPolicy, priority, fxFallbackEnabled, validFrom, validTo);
        }
    }

    record VersionedRequest(@NotNull Long version, @Valid @NotNull Request priceList) {}
    record StatusRequest(@NotNull Long version, @NotBlank String status) {}

    @GetMapping List<PriceListView> list() { return lists.list(); }
    @GetMapping("/{id}") PriceListView get(@PathVariable UUID id) { return lists.get(id); }

    @PostMapping
    Map<String, UUID> create(@Valid @RequestBody Request request) {
        return Map.of("priceListId", operations.createPriceList(request.command()));
    }

    @PutMapping("/{id}")
    PriceListView update(@PathVariable UUID id, @Valid @RequestBody VersionedRequest request) {
        return operations.updatePriceList(id, request.version(), request.priceList().command());
    }

    @PatchMapping("/{id}/status")
    PriceListView status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return operations.changePriceListStatus(id, request.version(), request.status());
    }
}
