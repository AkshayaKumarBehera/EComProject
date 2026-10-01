package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.api.PriceRuleAdminService.RuleView;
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
 * Reusable pricing rules.
 *
 * <p>The endpoint that replaces writing a price per customer per SKU. One POST
 * here expresses "ACME gets 25% off shirts" for the whole category, for as long
 * as the category exists and however much it grows.
 */
@RestController
@RequestMapping("/admin/v1/price-rules")
class PriceRuleAdminController {

    private final PriceRuleAdminService rules;
    private final PriceOperationsService operations;

    PriceRuleAdminController(PriceRuleAdminService rules, PriceOperationsService operations) {
        this.rules = rules;
        this.operations = operations;
    }

    record TierRequest(int minQuantity, Integer maxQuantity,
                       @NotNull PriceAdjustmentType adjustmentType,
                       @NotNull BigDecimal adjustmentValue, int priority,
                       Instant validFrom, Instant validTo) {
        PriceRuleCommand.Tier command() {
            return new PriceRuleCommand.Tier(minQuantity, maxQuantity, adjustmentType,
                adjustmentValue, priority, validFrom, validTo);
        }
    }

    record Request(@NotBlank String code, @NotBlank String name, String description,
                   @NotNull RuleScopeType scopeType, UUID scopeId,
                   @NotNull RuleTargetType targetType, UUID targetId,
                   @NotNull PriceAdjustmentType adjustmentType,
                   @NotNull BigDecimal adjustmentValue, String currencyCode,
                   UUID marketId, UUID websiteMarketId, UUID storeId, int priority,
                   StackingPolicy stackingPolicy, String stackingGroup,
                   PromotionPolicy promotionPolicy, Instant validFrom, Instant validTo,
                   List<TierRequest> tiers) {
        PriceRuleCommand command() {
            return new PriceRuleCommand(code, name, description, scopeType, scopeId, targetType,
                targetId, adjustmentType, adjustmentValue, currencyCode, marketId,
                websiteMarketId, storeId, priority, stackingPolicy, stackingGroup,
                promotionPolicy, validFrom, validTo,
                tiers == null ? List.of() : tiers.stream().map(TierRequest::command).toList());
        }
    }

    record VersionedRequest(@NotNull Long version, @Valid @NotNull Request rule) {}
    record StatusRequest(@NotNull Long version, @NotBlank String status) {}

    @GetMapping List<RuleView> list() { return rules.list(); }

    @GetMapping("/{id}") RuleView get(@PathVariable UUID id) { return rules.get(id); }

    /** Every rule written against one party, which is how a contract is reviewed. */
    @GetMapping(params = "scopeType")
    List<RuleView> forScope(@RequestParam RuleScopeType scopeType,
                            @RequestParam(required = false) UUID scopeId) {
        return rules.forScope(scopeType, scopeId);
    }

    @PostMapping
    Map<String, UUID> create(@Valid @RequestBody Request request) {
        return Map.of("priceRuleId", operations.createRule(request.command()));
    }

    @PutMapping("/{id}")
    RuleView update(@PathVariable UUID id, @Valid @RequestBody VersionedRequest request) {
        return operations.updateRule(id, request.version(), request.rule().command());
    }

    @PatchMapping("/{id}/status")
    RuleView status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return operations.changeRuleStatus(id, request.version(), request.status());
    }
}
