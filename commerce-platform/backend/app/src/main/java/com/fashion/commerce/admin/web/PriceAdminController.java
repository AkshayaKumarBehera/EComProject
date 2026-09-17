package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.pricing.api.PriceCommand;
import com.fashion.commerce.pricing.api.PriceMaintenanceService;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.AdminPriceRow;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.CatalogPriceRow;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pricing writes. ADMIN or MERCHANDISER only. */
@RestController
@RequestMapping("/admin/v1/prices")
class PriceAdminController {

    private final MerchandisingService merchandising;
    private final PriceMaintenanceService prices;
    private final ProductQueryService products;

    PriceAdminController(MerchandisingService merchandising, PriceMaintenanceService prices,
                         ProductQueryService products) {
        this.merchandising = merchandising;
        this.prices = prices;
        this.products = products;
    }

    @GetMapping("/variants/{variantId}")
    List<AdminPriceRow> forVariant(@PathVariable UUID variantId) {
        return prices.listForVariant(variantId);
    }

    @GetMapping("/products/{productId}")
    List<AdminPriceRow> forProduct(@PathVariable UUID productId) {
        return prices.listForProduct(productId);
    }

    // marketId is optional: a price with no market applies across every market
    // the store trades in, which is what every price written before markets
    // existed means. Supplying one narrows it to that market.
    record PriceRequest(@NotNull @Positive BigDecimal amount, BigDecimal mrp,
                        @NotBlank String currency, UUID storeId, UUID marketId, UUID segmentId,
                        int minQty, Instant validFrom, Instant validTo) {

        PriceCommand toCommand() {
            return new PriceCommand(amount, mrp, currency, storeId, marketId, segmentId,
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

    // -------------------------------------------------------- bulk repricing

    /** Every active SKU's current base price, for a repricing worksheet. The frontend turns this into a CSV. */
    @GetMapping("/export")
    List<CatalogPriceRow> export(@RequestParam(defaultValue = "INR") String currency) {
        return prices.exportCatalog(currency);
    }

    record BulkPriceRowRequest(String sku, BigDecimal amount, BigDecimal mrp) {}

    record BulkPriceResult(String sku, boolean success, String error) {}

    /**
     * Applies a base price to each SKU independently — one bad row (an unknown
     * SKU, a non-positive amount) must not discard the rest of a thousand-row
     * import. Each success goes through the same {@link MerchandisingService}
     * call a single-SKU reprice would, so it gets its own audited row and its
     * own transaction: a mistake three-quarters through the file does not roll
     * back the rows already committed.
     */
    @PostMapping("/bulk-import")
    List<BulkPriceResult> bulkImport(@RequestParam(defaultValue = "INR") String currency,
                                     @RequestBody List<BulkPriceRowRequest> rows) {
        if (rows.size() > 5000) {
            throw BusinessException.badRequest("prices.bulk_too_large",
                "A bulk import is limited to 5000 rows at a time");
        }
        List<BulkPriceResult> results = new ArrayList<>();
        for (BulkPriceRowRequest row : rows) {
            results.add(applyOne(currency, row));
        }
        return results;
    }

    private BulkPriceResult applyOne(String currency, BulkPriceRowRequest row) {
        String sku = row.sku() == null ? "" : row.sku().trim();
        if (sku.isEmpty()) {
            return new BulkPriceResult(sku, false, "Missing SKU");
        }
        if (row.amount() == null || row.amount().signum() <= 0) {
            return new BulkPriceResult(sku, false, "Amount must be a positive number");
        }
        try {
            UUID variantId = products.findVariantByCode(sku)
                .orElseThrow(() -> BusinessException.notFound("Variant", sku))
                .id();
            merchandising.priceVariant(variantId, PriceCommand.of(currency, row.amount(), row.mrp()));
            return new BulkPriceResult(sku, true, null);
        } catch (BusinessException e) {
            return new BulkPriceResult(sku, false, e.getMessage());
        }
    }
}
