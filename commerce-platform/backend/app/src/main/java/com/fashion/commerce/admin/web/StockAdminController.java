package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.InventoryService.AdminStockLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Stock writes. ADMIN or INVENTORY only — deliberately not MERCHANDISER, so the
 * person counting a shelf cannot reprice what they counted.
 */
@RestController
@RequestMapping("/admin/v1/stock")
class StockAdminController {

    private final MerchandisingService merchandising;
    private final InventoryService inventory;

    StockAdminController(MerchandisingService merchandising, InventoryService inventory) {
        this.merchandising = merchandising;
        this.inventory = inventory;
    }

    @GetMapping("/variants/{variantId}")
    List<AdminStockLevel> levels(@PathVariable UUID variantId) {
        return inventory.levelsFor(variantId);
    }

    /**
     * Every warehouse holding any variant of one product.
     *
     * <p>By product code, because that is what the screen editing a product
     * has. Asking per variant would be one request per SKU — fifteen for a
     * style in five sizes and three colours.
     */
    @GetMapping("/products/{productCode}")
    List<InventoryService.ProductStockLevel> levelsForProduct(@PathVariable String productCode) {
        return inventory.levelsForProduct(productCode);
    }

    record ReceiveRequest(@NotNull UUID warehouseId, @Positive int quantity, String reference) {}
    record CountRequest(@NotNull UUID warehouseId, @PositiveOrZero int counted, String reason) {}
    record SafetyStockRequest(@NotNull UUID warehouseId, @PositiveOrZero int safetyStock) {}

    @PostMapping("/variants/{variantId}/receipts")
    void receive(@PathVariable UUID variantId, @Valid @RequestBody ReceiveRequest request) {
        merchandising.receiveStock(variantId, request.warehouseId(),
            request.quantity(), request.reference());
    }

    /** A stock count: absolute, because a count is an assertion about reality. */
    @PostMapping("/variants/{variantId}/counts")
    void count(@PathVariable UUID variantId, @Valid @RequestBody CountRequest request) {
        merchandising.countStock(variantId, request.warehouseId(),
            request.counted(), request.reason());
    }

    @PutMapping("/variants/{variantId}/safety-stock")
    void safetyStock(@PathVariable UUID variantId,
                     @Valid @RequestBody SafetyStockRequest request) {
        merchandising.setSafetyStock(variantId, request.warehouseId(), request.safetyStock());
    }
}
