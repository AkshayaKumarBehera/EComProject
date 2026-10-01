package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.PriceOverrideAdminService;
import com.fashion.commerce.pricing.api.PriceOverrideAdminService.OverrideView;
import com.fashion.commerce.pricing.api.PriceOverrideCommand;
import com.fashion.commerce.pricing.api.RuleScopeType;
import com.fashion.commerce.admin.PriceOperationsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Negotiated SKU exceptions.
 *
 * <p>Deliberately a separate endpoint from rules rather than a flag on one. The
 * separation is the guard rail: a merchandiser who finds themselves posting
 * here in a loop is expressing something that should have been a rule, and the
 * two URLs make that visible in an access log.
 */
@RestController
@RequestMapping("/admin/v1/price-overrides")
class PriceOverrideAdminController {

    private final PriceOverrideAdminService overrides;
    private final PriceOperationsService operations;

    PriceOverrideAdminController(PriceOverrideAdminService overrides,
                                 PriceOperationsService operations) {
        this.overrides = overrides;
        this.operations = operations;
    }

    record Request(@NotNull RuleScopeType scopeType, @NotNull UUID partyId, @NotNull UUID skuId,
                   @NotBlank String currencyCode, @NotNull BigDecimal fixedPrice,
                   BigDecimal listPrice, Integer minQuantity, Integer maxQuantity,
                   String reason, int priority, Instant validFrom, Instant validTo) {
        PriceOverrideCommand command() {
            return new PriceOverrideCommand(scopeType, partyId, skuId, currencyCode, fixedPrice,
                listPrice, minQuantity, maxQuantity, reason, priority, validFrom, validTo);
        }
    }

    record VersionedRequest(@NotNull Long version, @Valid @NotNull Request override) {}
    record StatusRequest(@NotNull Long version, @NotBlank String status) {}

    @GetMapping("/{id}") OverrideView get(@PathVariable UUID id) { return overrides.get(id); }

    @GetMapping(params = "scopeType")
    List<OverrideView> forParty(@RequestParam RuleScopeType scopeType,
                                @RequestParam UUID partyId) {
        return overrides.forParty(scopeType, partyId);
    }

    /** Every party that negotiated this SKU — the question a buyer asks about margin. */
    @GetMapping(params = "skuId")
    List<OverrideView> forSku(@RequestParam UUID skuId) { return overrides.forSku(skuId); }

    @PostMapping
    Map<String, UUID> create(@Valid @RequestBody Request request) {
        return Map.of("priceOverrideId", operations.createOverride(request.command()));
    }

    @PutMapping("/{id}")
    OverrideView update(@PathVariable UUID id, @Valid @RequestBody VersionedRequest request) {
        return operations.updateOverride(id, request.version(), request.override().command());
    }

    @PatchMapping("/{id}/status")
    OverrideView status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return operations.changeOverrideStatus(id, request.version(), request.status());
    }
}
