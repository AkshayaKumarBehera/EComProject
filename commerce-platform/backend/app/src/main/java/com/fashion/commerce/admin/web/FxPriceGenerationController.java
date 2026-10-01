package com.fashion.commerce.admin.web;

import com.fashion.commerce.pricing.api.FxPriceGenerationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import com.fashion.commerce.admin.PriceOperationsService;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/v1/prices/generate-market-prices")
class FxPriceGenerationController {
    private final FxPriceGenerationService generation;
    private final PriceOperationsService operations;
    FxPriceGenerationController(FxPriceGenerationService generation,
                                PriceOperationsService operations) {
        this.generation = generation;
        this.operations = operations;
    }

    record Request(@NotNull UUID sourcePriceEntryId, @NotNull UUID targetPriceListId,
                   Instant at, boolean replaceExistingFxDerived) {}

    @PostMapping("/preview")
    FxPriceGenerationService.Preview preview(@Valid @RequestBody Request request) {
        return generation.preview(request.sourcePriceEntryId(), request.targetPriceListId(), request.at());
    }

    @PostMapping
    Map<String, UUID> generate(@Valid @RequestBody Request request) {
        return Map.of("priceEntryId", operations.generateFxPrice(request.sourcePriceEntryId(),
            request.targetPriceListId(), request.at(), request.replaceExistingFxDerived()));
    }
}
