package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.catalog.api.AttributeValue;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductQueryService.AdminProductPage;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Merchandising writes.
 *
 * <p>Guarded by role in the filter chain — ADMIN or MERCHANDISER — rather than
 * merely by being signed in. Until this existed the only way to change the
 * catalogue was hand-written SQL, which is exactly the route that bypasses
 * attribute validation, the MRP check and every outbox announcement.
 */
@RestController
@RequestMapping("/admin/v1/catalog")
class CatalogAdminController {

    private final MerchandisingService merchandising;
    private final ProductQueryService products;

    CatalogAdminController(MerchandisingService merchandising, ProductQueryService products) {
        this.merchandising = merchandising;
        this.products = products;
    }

    @GetMapping("/products")
    AdminProductPage products(@RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size,
                              @RequestParam(required = false) String q) {
        return products.findAll(page, size, q);
    }

    /**
     * By code, any status — unlike the storefront's own product lookup, which
     * only ever resolves what a shopper in some store could already see.
     */
    @GetMapping("/products/{code}")
    ProductSummary one(@PathVariable String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    record StoreRequest(@NotBlank String storeCode) {}
    record CategoryRequest(@NotBlank String categoryCode) {}
    record ReferenceRequest(@NotBlank String targetCode, @NotBlank String referenceType,
                            int position) {}
    record MediaRequest(@NotBlank String storageKey, @NotBlank String mimeType,
                        Integer width, Integer height) {}
    record AttachRequest(@NotNull UUID mediaId, UUID variantId,
                         @NotBlank String usage, int position) {}

    /**
     * One attribute value.
     *
     * <p>The typed shape is preserved across the wire rather than flattened to a
     * string, because {@code AttributeValue} is a sealed hierarchy precisely so a
     * number cannot arrive where an option belongs. Collapsing it here would move
     * that check back to runtime.
     */
    record AttributeRequest(@NotBlank String type, String locale,
                            String text, BigDecimal number, Boolean flag,
                            LocalDate date, String optionCode) {

        AttributeValue toValue() {
            return switch (type.toUpperCase()) {
                case "OPTION" -> AttributeValue.option(optionCode);
                case "TEXT"   -> AttributeValue.text(text);
                case "NUMBER" -> new AttributeValue.Number(number);
                case "FLAG"   -> AttributeValue.flag(Boolean.TRUE.equals(flag));
                case "DATE"   -> new AttributeValue.Date(date);
                default -> throw new IllegalArgumentException("Unknown attribute type " + type);
            };
        }
    }

    /**
     * A whole ordering, not one position.
     *
     * <p>{@code codes} is the menu as the merchandiser wants to see it, top to
     * bottom. Sending positions one at a time is how orderings end up with two
     * categories claiming the same slot and the tiebreak deciding the outcome.
     */
    record OrderRequest(@NotEmpty List<@NotBlank String> codes) {}

    @PutMapping("/categories/order")
    void orderDepartments(@Valid @RequestBody OrderRequest request) {
        merchandising.orderDepartments(request.codes());
    }

    @PutMapping("/categories/{parentCode}/children/order")
    void orderChildren(@PathVariable String parentCode,
                       @Valid @RequestBody OrderRequest request) {
        merchandising.orderChildren(parentCode, request.codes());
    }

    @PostMapping("/products/{code}/publish")
    void publish(@PathVariable String code, @Valid @RequestBody StoreRequest request) {
        merchandising.publish(code, request.storeCode());
    }

    @PostMapping("/products/{code}/unpublish")
    void unpublish(@PathVariable String code, @Valid @RequestBody StoreRequest request) {
        merchandising.unpublish(code, request.storeCode());
    }

    @PutMapping("/products/{code}/attributes/{attribute}")
    void setAttribute(@PathVariable String code, @PathVariable String attribute,
                      @Valid @RequestBody AttributeRequest request) {
        merchandising.setAttribute(code, attribute, request.locale(), request.toValue());
    }

    @PostMapping("/products/{code}/attributes/{attribute}")
    void addAttribute(@PathVariable String code, @PathVariable String attribute,
                      @Valid @RequestBody AttributeRequest request) {
        merchandising.addAttribute(code, attribute, request.toValue());
    }

    @PostMapping("/products/{code}/categories")
    void assignCategory(@PathVariable String code, @Valid @RequestBody CategoryRequest request) {
        merchandising.assignCategory(code, request.categoryCode());
    }

    @PostMapping("/media")
    Map<String, UUID> registerMedia(@Valid @RequestBody MediaRequest request) {
        return Map.of("mediaId", merchandising.registerMedia(
            request.storageKey(), request.mimeType(), request.width(), request.height()));
    }

    @PostMapping("/products/{code}/media")
    void attachMedia(@PathVariable String code, @Valid @RequestBody AttachRequest request) {
        merchandising.attachMedia(code, request.variantId(), request.mediaId(),
            request.usage(), request.position());
    }

    @PostMapping("/products/{code}/references")
    void link(@PathVariable String code, @Valid @RequestBody ReferenceRequest request) {
        merchandising.link(code, request.targetCode(), request.referenceType(), request.position());
    }

    @DeleteMapping("/products/{code}/references")
    void unlink(@PathVariable String code, @Valid @RequestBody ReferenceRequest request) {
        merchandising.unlink(code, request.targetCode(), request.referenceType());
    }
}
