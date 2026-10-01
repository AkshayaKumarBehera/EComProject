package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.FxRateAdminService;
import com.fashion.commerce.pricing.api.FxRateAdminService.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.fashion.commerce.admin.PriceOperationsService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin/v1/fx-rates")
class FxRateAdminController {
    private final FxRateAdminService rates;
    private final PriceOperationsService operations;
    FxRateAdminController(FxRateAdminService rates, PriceOperationsService operations) {
        this.rates = rates;
        this.operations = operations;
    }

    record CreateRequest(@NotBlank String baseCurrency, @NotBlank String targetCurrency,
                         @NotNull @Positive BigDecimal rate, String provider,
                         Instant rateTimestamp, @NotNull Instant validFrom, Instant validTo) {}
    record StatusRequest(@NotNull Long version, @NotBlank String status) {}

    @GetMapping List<FxRateView> list() { return rates.list(); }
    @PostMapping FxRateView create(@Valid @RequestBody CreateRequest request) {
        return operations.createFxRate(new FxRateCommand(request.baseCurrency(),
            request.targetCurrency(), request.rate(), request.provider(),
            request.rateTimestamp(), request.validFrom(), request.validTo()));
    }
    @PatchMapping("/{id}/status") FxRateView status(@PathVariable UUID id,
                                                     @Valid @RequestBody StatusRequest request) {
        return operations.changeFxRateStatus(id, request.version(), request.status());
    }
}
