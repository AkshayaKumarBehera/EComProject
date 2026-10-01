package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.admin.PriceOperationsService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.pricing.api.PriceCommand;
import com.fashion.commerce.pricing.api.PriceMaintenanceService;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.AdminPriceRow;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.CatalogPriceRow;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.AdminPriceEntry;
import com.fashion.commerce.pricing.api.PriceMaintenanceService.PriceEntryCommand;
import com.fashion.commerce.pricing.api.PriceSource;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentStaff;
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
    private final PriceOperationsService operations;
    private final ProductQueryService products;

    PriceAdminController(MerchandisingService merchandising, PriceMaintenanceService prices,
                         ProductQueryService products, PriceOperationsService operations) {
        this.merchandising = merchandising;
        this.prices = prices;
        this.products = products;
        this.operations = operations;
    }

    @GetMapping("/variants/{variantId}")
    List<AdminPriceRow> forVariant(@PathVariable UUID variantId) {
        return prices.listForVariant(variantId);
    }

    @GetMapping("/products/{productId}")
    List<AdminPriceRow> forProduct(@PathVariable UUID productId) {
        return prices.listForProduct(productId);
    }

    record ContextualEntryRequest(@NotNull UUID priceListId, UUID variantId, UUID productId,
                                  @Min(1) int minQuantity, Integer maxQuantity,
                                  BigDecimal listPrice, @NotNull @Positive BigDecimal sellingPrice,
                                  PriceSource source, Instant validFrom, Instant validTo) {
        PriceEntryCommand command() {
            return new PriceEntryCommand(priceListId, variantId, productId,
                minQuantity == 0 ? 1 : minQuantity, maxQuantity, listPrice, sellingPrice,
                source, validFrom, validTo);
        }
    }

    /**
     * Prices on a product's variants, as opposed to the product's own.
     *
     * <p>Both exist and mean different things: {@code /products/{id}} returns
     * the style price every variant falls back to, this returns the per-SKU
     * overrides. A screen listing variants needs the second beside each row.
     */
    @GetMapping("/products/{productId}/variant-prices")
    List<PriceMaintenanceService.VariantPriceRow> forProductVariants(@PathVariable UUID productId) {
        return prices.listForProductVariants(productId);
    }

    @GetMapping("/price-lists/{priceListId}/entries")
    List<AdminPriceEntry> forPriceList(@PathVariable UUID priceListId) {
        return prices.listForPriceList(priceListId);
    }

    @PostMapping("/entries")
    Map<String, UUID> createEntry(@Valid @RequestBody ContextualEntryRequest request) {
        return Map.of("priceEntryId", operations.createEntry(request.command()));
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

    /**
     * @param version the row as the screen last saw it. Required, so a client
     *        that has not read the row cannot overwrite one it never looked at.
     */
    record RepriceRequest(@NotNull Long version, @NotNull @Positive BigDecimal amount,
                          BigDecimal mrp) {}

    record WithdrawRequest(@NotNull Long version) {}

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
        merchandising.reprice(priceRowId, request.version(), request.amount(), request.mrp());
    }

    /**
     * Ends a price. Not a DELETE, because nothing is deleted — the window closes
     * and the row stays, since what something cost last Tuesday answers a
     * chargeback.
     */
    @PostMapping("/{priceRowId}/withdraw")
    void withdraw(@PathVariable UUID priceRowId, @Valid @RequestBody WithdrawRequest request) {
        merchandising.withdrawPrice(priceRowId, request.version());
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
                                     @RequestParam(required = false) UUID marketId,
                                     @RequestBody List<BulkPriceRowRequest> rows) {
        if (rows.size() > 5000) {
            throw BusinessException.badRequest("prices.bulk_too_large",
                "A bulk import is limited to 5000 rows at a time");
        }
        List<BulkPriceResult> results = new ArrayList<>();
        for (BulkPriceRowRequest row : rows) {
            results.add(applyOne(currency, marketId, row));
        }
        return results;
    }

    private BulkPriceResult applyOne(String currency, UUID marketId, BulkPriceRowRequest row) {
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
            PriceCommand command = PriceCommand.of(currency, row.amount(), row.mrp());
            merchandising.priceVariant(variantId,
                marketId == null ? command : command.inMarket(marketId));
            return new BulkPriceResult(sku, true, null);
        } catch (BusinessException e) {
            return new BulkPriceResult(sku, false, e.getMessage());
        }
    }
}
