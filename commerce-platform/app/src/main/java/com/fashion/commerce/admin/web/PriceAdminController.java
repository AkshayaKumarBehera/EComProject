package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.pricing.api.PriceCommand;
import com.fashion.commerce.pricing.api.PriceMaintenanceService;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.AdminPriceRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pricing writes. ADMIN or MERCHANDISER only. */
@RestController
@RequestMapping("/admin/v1/prices")
class PriceAdminController {

    private final MerchandisingService merchandising;
    private final PriceMaintenanceService prices;

    PriceAdminController(MerchandisingService merchandising, PriceMaintenanceService prices) {
        this.merchandising = merchandising;
        this.prices = prices;
    }

    @GetMapping("/variants/{variantId}")
    List<AdminPriceRow> forVariant(@PathVariable UUID variantId) {
        return prices.listForVariant(variantId);
    }

    @GetMapping("/products/{productId}")
    List<AdminPriceRow> forProduct(@PathVariable UUID productId) {
        return prices.listForProduct(productId);
    }

    record PriceRequest(@NotNull @Positive BigDecimal amount, BigDecimal mrp,
                        @NotBlank String currency, UUID storeId, UUID segmentId,
                        int minQty, Instant validFrom, Instant validTo) {

        PriceCommand toCommand() {
            return new PriceCommand(amount, mrp, currency, storeId, segmentId,
                minQty, validFrom, validTo);
        }
    }

    record RepriceRequest(@NotNull @Positive BigDecimal amount, BigDecimal mrp) {}

    @PostMapping("/variants/{variantId}")
    Map<String, UUID> priceVariant(@PathVariable UUID variantId,
                                   @Valid @RequestBody PriceRequest request) {
        return Map.of("priceRowId", merchandising.priceVariant(variantId, request.toCommand()));
    }

    @PostMapping("/products/{productId}")
    Map<String, UUID> priceProduct(@PathVariable UUID productId,
                                   @Valid @RequestBody PriceRequest request) {
        return Map.of("priceRowId", merchandising.priceProduct(productId, request.toCommand()));
    }

    @PutMapping("/{priceRowId}")
    void reprice(@PathVariable UUID priceRowId, @Valid @RequestBody RepriceRequest request) {
        merchandising.reprice(priceRowId, request.amount(), request.mrp());
    }

    /**
     * Ends a price. Not a DELETE, because nothing is deleted — the window closes
     * and the row stays, since what something cost last Tuesday answers a
     * chargeback.
     */
    @PostMapping("/{priceRowId}/withdraw")
    void withdraw(@PathVariable UUID priceRowId) {
        merchandising.withdrawPrice(priceRowId);
    }
}
