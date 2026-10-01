package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.PriceRoundingAdminService;
import com.fashion.commerce.pricing.api.PriceRoundingAdminService.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.fashion.commerce.admin.PriceOperationsService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin/v1/price-rounding-rules")
class PriceRoundingAdminController {
    private final PriceRoundingAdminService rules;
    private final PriceOperationsService operations;
    PriceRoundingAdminController(PriceRoundingAdminService rules,
                                 PriceOperationsService operations) {
        this.rules = rules;
        this.operations = operations;
    }

    record CreateRequest(@NotBlank String code, String currency, UUID marketId,
                         @NotBlank String strategy, String roundingMode,
                         @Min(0) @Max(6) int decimalPlaces, BigDecimal endingValue,
                         int priority) {}
    record StatusRequest(@NotNull Long version, @NotBlank String status) {}

    @GetMapping List<RuleView> list() { return rules.list(); }
    @PostMapping RuleView create(@Valid @RequestBody CreateRequest request) {
        return operations.createRoundingRule(new RuleCommand(request.code(), request.currency(),
            request.marketId(), request.strategy(), request.roundingMode(),
            request.decimalPlaces(), request.endingValue(), request.priority()));
    }
    @PatchMapping("/{id}/status") RuleView status(@PathVariable UUID id,
                                                   @Valid @RequestBody StatusRequest request) {
        return operations.changeRoundingRuleStatus(id, request.version(), request.status());
    }
}
