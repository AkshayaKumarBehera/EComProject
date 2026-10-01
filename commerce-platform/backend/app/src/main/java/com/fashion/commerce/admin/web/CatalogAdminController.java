package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.catalog.api.AttributeValue;
import com.fashion.commerce.catalog.api.CategoryAdminView;
import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductCompositionService;
import com.fashion.commerce.catalog.api.ProductAttribute;
import com.fashion.commerce.catalog.api.AttributeService;
import com.fashion.commerce.catalog.api.MediaService;
import com.fashion.commerce.catalog.api.MediaUploadService;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductAdminDetail;
import com.fashion.commerce.catalog.api.ProductAdminService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductQueryService.AdminProductPage;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.api.VariantAdminService;
import com.fashion.commerce.catalog.api.VariantOption;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreDirectory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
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
    private final ProductAdminService productAdmin;
    private final CategoryService categories;
    private final VariantAdminService variantAdmin;
    private final MediaService media;
    private final StoreDirectory storeDirectory;
    private final ProductCompositionService composition;
    private final AttributeService attributes;

    CatalogAdminController(MerchandisingService merchandising, ProductQueryService products,
                           ProductAdminService productAdmin, CategoryService categories,
                           VariantAdminService variantAdmin, MediaService media,
                           StoreDirectory storeDirectory,
                           ProductCompositionService composition,
                           AttributeService attributes) {
        this.merchandising = merchandising;
        this.products = products;
        this.productAdmin = productAdmin;
        this.categories = categories;
        this.variantAdmin = variantAdmin;
        this.media = media;
        this.storeDirectory = storeDirectory;
        this.composition = composition;
        this.attributes = attributes;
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

    /** Everything the edit form pre-fills itself with — see {@link ProductAdminDetail}. */
    @GetMapping("/products/{code}/details")
    ProductAdminDetail details(@PathVariable String code) {
        return productAdmin.find(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    record ProductDetailsRequest(@NotBlank String name, String summary, String description,
                                 String gender, String ageGroup, boolean returnable) {
        ProductAdminService.ProductDetails toDetails() {
            return new ProductAdminService.ProductDetails(name, summary, description,
                gender, ageGroup, returnable);
        }
    }

    record CreateProductRequest(@NotBlank String code, @NotBlank String name, String summary,
                                String description, String gender, String ageGroup,
                                boolean returnable) {}

    @PostMapping("/products")
    ProductSummary createProduct(@Valid @RequestBody CreateProductRequest request) {
        return merchandising.createProduct(request.code(), new ProductAdminService.ProductDetails(
            request.name(), request.summary(), request.description(),
            request.gender(), request.ageGroup(), request.returnable()));
    }

    @PutMapping("/products/{code}")
    void updateProduct(@PathVariable String code, @Valid @RequestBody ProductDetailsRequest request) {
        merchandising.updateProduct(code, request.toDetails());
    }

    @PostMapping("/products/{code}/activate")
    void activateProduct(@PathVariable String code) {
        merchandising.activateProduct(code);
    }

    @PostMapping("/products/{code}/archive")
    void archiveProduct(@PathVariable String code) {
        merchandising.archiveProduct(code);
    }

    /**
     * The re-scoped "Catalog Management" screen: every product, any status,
     * with its visibility in one store — not a separate Catalog/
     * CatalogVersion entity, which this schema deliberately never had (see
     * the V1 migration's own header).
     */
    @GetMapping("/publications")
    ProductQueryService.AdminPublicationPage publications(@RequestParam String storeCode,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size,
                                                          @RequestParam(required = false) String q) {
        UUID storeId = storeDirectory.idForCode(storeCode)
            .orElseThrow(() -> BusinessException.notFound("Store", storeCode));
        return products.publicationsIn(storeId, page, size, q);
    }

    // ------------------------------------------------------------ categories

    @GetMapping("/categories")
    List<CategoryAdminView> categories() {
        return categories.listAll();
    }

    record CreateCategoryRequest(@NotBlank String code, @NotBlank String name,
                                 String description, String parentCode, String catalogCode) {}

    @PostMapping("/categories")
    Map<String, UUID> createCategory(@Valid @RequestBody CreateCategoryRequest request) {
        return Map.of("id", merchandising.createCategory(request.code(), request.name(),
            request.description(), request.parentCode(), request.catalogCode()));
    }

    record RenameCategoryRequest(@NotBlank String name, String description) {}

    @PutMapping("/categories/{code}")
    void renameCategory(@PathVariable String code, @Valid @RequestBody RenameCategoryRequest request) {
        merchandising.renameCategory(code, request.name(), request.description());
    }

    @PostMapping("/categories/{code}/archive")
    void archiveCategory(@PathVariable String code) {
        merchandising.archiveCategory(code);
    }

    @PostMapping("/categories/{childCode}/parents/{parentCode}")
    void addCategoryParent(@PathVariable String childCode, @PathVariable String parentCode) {
        merchandising.addCategoryParent(childCode, parentCode);
    }

    @DeleteMapping("/categories/{childCode}/parents/{parentCode}")
    void removeCategoryParent(@PathVariable String childCode, @PathVariable String parentCode) {
        merchandising.removeCategoryParent(childCode, parentCode);
    }

    // -------------------------------------------------------------- variants

    @GetMapping("/variant-axes")
    List<VariantAdminService.AxisView> variantAxes() {
        return variantAdmin.listAxes();
    }

    record CreateAxisRequest(@NotBlank String code, @NotBlank String name) {}

    @PostMapping("/variant-axes")
    VariantAdminService.AxisView createVariantAxis(@Valid @RequestBody CreateAxisRequest request) {
        return merchandising.createVariantAxis(request.code(), request.name());
    }

    record AddAxisValueRequest(@NotBlank String code, @NotBlank String name) {}

    @PostMapping("/variant-axes/{axisCode}/values")
    VariantAdminService.AxisValueView addAxisValue(@PathVariable String axisCode,
                                                   @Valid @RequestBody AddAxisValueRequest request) {
        return merchandising.addVariantAxisValue(axisCode, request.code(), request.name());
    }

    @GetMapping("/products/{code}/variants")
    List<VariantOption> variants(@PathVariable String code) {
        return products.variantsOf(code);
    }

    record CreateVariantRequest(@NotBlank String sku, String ean,
                                Map<String, String> axisValues) {}

    @PostMapping("/products/{code}/variants")
    VariantOption createVariant(@PathVariable String code, @Valid @RequestBody CreateVariantRequest request) {
        return merchandising.createVariant(code, request.sku(), request.ean(),
            request.axisValues() == null ? Map.of() : request.axisValues());
    }

    @PostMapping("/variants/{variantId}/discontinue")
    void discontinueVariant(@PathVariable UUID variantId) {
        merchandising.discontinueVariant(variantId);
    }

    // ----------------------------------------------------------------- media

    @GetMapping("/products/{code}/media")
    List<MediaView> gallery(@PathVariable String code,
                            @RequestParam(defaultValue = "thumbnail") String format) {
        return media.galleryFor(code, null, format);
    }

    @PostMapping(value = "/media/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    MediaUploadService.UploadedMedia upload(@RequestParam("file") MultipartFile file) throws IOException {
        return merchandising.uploadMedia(file.getOriginalFilename(), file.getContentType(), file.getBytes());
    }

    @DeleteMapping("/products/{code}/media/{mediaId}")
    void detachMedia(@PathVariable String code, @PathVariable UUID mediaId) {
        merchandising.detachMedia(code, mediaId);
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

    // ------------------------------------------------- what a product is made of
    //
    // Reads for the tabs on the product edit screen. Each of these had a write
    // endpoint and no read, which is why editing them lived on a separate tools
    // page: with no way to show what a product already had, a screen could only
    // offer a box to type another one into.

    @GetMapping("/products/{code}/categories")
    List<ProductCompositionService.ProductCategoryView> categoriesOf(@PathVariable String code) {
        return composition.categoriesOf(code);
    }

    @GetMapping("/products/{code}/references")
    List<ProductCompositionService.ProductReferenceView> referencesOf(@PathVariable String code) {
        return composition.referencesOf(code);
    }

    /** Current values, not the vocabulary — the vocabulary is /attribute-definitions. */
    @GetMapping("/products/{code}/attributes")
    List<ProductAttribute> attributesOf(@PathVariable String code,
                                        @RequestParam(defaultValue = "en-IN") String locale) {
        return attributes.valuesFor(code, locale);
    }
}
