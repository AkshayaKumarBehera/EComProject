package com.fashion.commerce.admin;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.pricing.api.PriceCommand;
import com.fashion.commerce.pricing.api.PriceMaintenanceService;
import com.fashion.commerce.tax.api.TaxAdminService;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Back-office writes, with the audit row in the same transaction.
 *
 * <p>A facade rather than controllers calling the modules directly, and the
 * reason is the transaction. {@link StaffAudit} joins its caller's transaction
 * on purpose — an audit row describing a price change that then rolled back is
 * worse than no row, because it asserts something happened that did not. A
 * controller is not transactional, so the boundary has to be here.
 *
 * <p>It also keeps the composition honest: publishing validates attributes,
 * repricing announces the product, receiving stock announces it too. Those are
 * module concerns already, and this layer adds only "who did it".
 */
@Service
public class MerchandisingService {

    private final ProductPublishingService publishing;
    private final AttributeService attributes;
    private final MediaService media;
    private final CategoryService categories;
    private final ProductReferenceService references;
    private final PriceMaintenanceService prices;
    private final InventoryService inventory;
    private final ProductAdminService productAdmin;
    private final VariantAdminService variantAdmin;
    private final MediaUploadService mediaUpload;
    private final TaxAdminService tax;
    private final StaffAudit audit;

    MerchandisingService(ProductPublishingService publishing, AttributeService attributes,
                         MediaService media, CategoryService categories,
                         ProductReferenceService references, PriceMaintenanceService prices,
                         InventoryService inventory, ProductAdminService productAdmin,
                         VariantAdminService variantAdmin, MediaUploadService mediaUpload,
                         TaxAdminService tax, StaffAudit audit) {
        this.publishing = publishing;
        this.attributes = attributes;
        this.media = media;
        this.categories = categories;
        this.references = references;
        this.prices = prices;
        this.inventory = inventory;
        this.productAdmin = productAdmin;
        this.variantAdmin = variantAdmin;
        this.mediaUpload = mediaUpload;
        this.tax = tax;
        this.audit = audit;
    }

    // ------------------------------------------------------------- catalogue

    @Transactional
    public ProductSummary createProduct(String code, ProductAdminService.ProductDetails details) {
        ProductSummary summary = productAdmin.create(code, details);
        audit.record("PRODUCT_CREATED", "PRODUCT", code, Map.of("name", details.name()));
        return summary;
    }

    @Transactional
    public void updateProduct(String code, ProductAdminService.ProductDetails details) {
        productAdmin.update(code, details);
        audit.record("PRODUCT_UPDATED", "PRODUCT", code, Map.of("name", details.name()));
    }

    @Transactional
    public void activateProduct(String code) {
        productAdmin.activate(code);
        audit.record("PRODUCT_ACTIVATED", "PRODUCT", code, Map.of());
    }

    @Transactional
    public void archiveProduct(String code) {
        productAdmin.archive(code);
        audit.record("PRODUCT_ARCHIVED", "PRODUCT", code, Map.of());
    }

    @Transactional
    public UUID createCategory(String code, String name, String description, String parentCode) {
        return createCategory(code, name, description, parentCode, null);
    }

    /**
     * @param catalogCode which catalog the category belongs to; null for the
     *        default. Offered because without it every category created here
     *        landed in the default catalog and could only be moved out
     *        afterwards.
     */
    @Transactional
    public UUID createCategory(String code, String name, String description, String parentCode,
                               String catalogCode) {
        UUID id = categories.create(code, catalogCode);
        categories.rename(code, name, description);
        if (parentCode != null && !parentCode.isBlank()) categories.addParent(code, parentCode);
        audit.record("CATEGORY_CREATED", "CATEGORY", code,
            catalogCode == null ? Map.of("name", name)
                                : Map.of("name", name, "catalog", catalogCode));
        return id;
    }

    @Transactional
    public void renameCategory(String code, String name, String description) {
        categories.rename(code, name, description);
        audit.record("CATEGORY_RENAMED", "CATEGORY", code, Map.of("name", name));
    }

    @Transactional
    public void archiveCategory(String code) {
        categories.archive(code);
        audit.record("CATEGORY_ARCHIVED", "CATEGORY", code, Map.of());
    }

    @Transactional
    public void addCategoryParent(String childCode, String parentCode) {
        categories.addParent(childCode, parentCode);
        audit.record("CATEGORY_PARENT_ADDED", "CATEGORY", childCode, Map.of("parent", parentCode));
    }

    @Transactional
    public void removeCategoryParent(String childCode, String parentCode) {
        categories.removeParent(childCode, parentCode);
        audit.record("CATEGORY_PARENT_REMOVED", "CATEGORY", childCode, Map.of("parent", parentCode));
    }

    // -------------------------------------------------------------- variants

    @Transactional
    public VariantAdminService.AxisView createVariantAxis(String code, String name) {
        VariantAdminService.AxisView axis = variantAdmin.createAxis(code, name);
        audit.record("VARIANT_AXIS_CREATED", "VARIANT_AXIS", code, Map.of("name", name));
        return axis;
    }

    @Transactional
    public VariantAdminService.AxisValueView addVariantAxisValue(String axisCode, String valueCode,
                                                                  String name) {
        VariantAdminService.AxisValueView value = variantAdmin.addAxisValue(axisCode, valueCode, name);
        audit.record("VARIANT_AXIS_VALUE_ADDED", "VARIANT_AXIS", axisCode,
            Map.of("value", valueCode, "name", name));
        return value;
    }

    @Transactional
    public VariantOption createVariant(String productCode, String sku, String ean,
                                       Map<String, String> axisValues) {
        VariantOption created = variantAdmin.createVariant(productCode, sku, ean, axisValues);
        audit.record("VARIANT_CREATED", "PRODUCT", productCode,
            Map.of("sku", sku, "axisValues", axisValues.toString()));
        return created;
    }

    @Transactional
    public void discontinueVariant(UUID variantId) {
        variantAdmin.discontinueVariant(variantId);
        audit.record("VARIANT_DISCONTINUED", "VARIANT", variantId.toString(), Map.of());
    }

    @Transactional
    public void publish(String productCode, String storeCode) {
        publishing.publish(productCode, storeCode);
        audit.record("PRODUCT_PUBLISHED", "PRODUCT", productCode, Map.of("store", storeCode));
    }

    @Transactional
    public void unpublish(String productCode, String storeCode) {
        publishing.unpublish(productCode, storeCode);
        audit.record("PRODUCT_UNPUBLISHED", "PRODUCT", productCode, Map.of("store", storeCode));
    }

    @Transactional
    public void setAttribute(String productCode, String attributeCode,
                             String locale, AttributeValue value) {
        if (locale == null) attributes.setValue(productCode, attributeCode, value);
        else attributes.setValue(productCode, attributeCode, locale, value);
        audit.record("ATTRIBUTE_SET", "PRODUCT", productCode,
            Map.of("attribute", attributeCode, "value", String.valueOf(value)));
    }

    @Transactional
    public void addAttribute(String productCode, String attributeCode, AttributeValue value) {
        attributes.addValue(productCode, attributeCode, value);
        audit.record("ATTRIBUTE_ADDED", "PRODUCT", productCode,
            Map.of("attribute", attributeCode, "value", String.valueOf(value)));
    }

    @Transactional
    public void assignCategory(String productCode, String categoryCode) {
        categories.assignProduct(productCode, categoryCode);
        audit.record("CATEGORY_ASSIGNED", "PRODUCT", productCode,
            Map.of("category", categoryCode));
    }

    /**
     * Reorders the departments in the main menu.
     *
     * <p>Audited like any other merchandising write, and worth auditing: menu
     * order is a commercial decision, and "who moved Sale to the front" is a
     * question someone eventually asks.
     */
    @Transactional
    public void orderDepartments(List<String> codes) {
        categories.orderDepartments(codes);
        audit.record("DEPARTMENTS_REORDERED", "CATEGORY", "*", Map.of("order", String.join(",", codes)));
    }

    @Transactional
    public void orderChildren(String parentCode, List<String> childCodes) {
        categories.orderChildren(parentCode, childCodes);
        audit.record("CATEGORY_CHILDREN_REORDERED", "CATEGORY", parentCode,
            Map.of("order", String.join(",", childCodes)));
    }

    @Transactional
    public UUID registerMedia(String storageKey, String mimeType, Integer width, Integer height) {
        UUID id = media.register(storageKey, mimeType, width, height);
        audit.record("MEDIA_REGISTERED", "MEDIA", id.toString(), Map.of("key", storageKey));
        return id;
    }

    @Transactional
    public MediaUploadService.UploadedMedia uploadMedia(String originalFilename, String contentType,
                                                         byte[] content) {
        MediaUploadService.UploadedMedia uploaded = mediaUpload.upload(originalFilename, contentType, content);
        audit.record("MEDIA_UPLOADED", "MEDIA", uploaded.mediaId().toString(),
            Map.of("filename", originalFilename == null ? "" : originalFilename));
        return uploaded;
    }

    @Transactional
    public void attachMedia(String productCode, UUID variantId, UUID mediaId,
                            String usage, int position) {
        media.attachToProduct(productCode, variantId, mediaId, usage, position);
        audit.record("MEDIA_ATTACHED", "PRODUCT", productCode,
            Map.of("media", mediaId.toString(), "usage", usage));
    }

    @Transactional
    public void detachMedia(String productCode, UUID mediaId) {
        media.detachFromProduct(productCode, mediaId);
        audit.record("MEDIA_DETACHED", "PRODUCT", productCode, Map.of("media", mediaId.toString()));
    }

    @Transactional
    public void link(String sourceCode, String targetCode, String type, int position) {
        references.link(sourceCode, targetCode, type, position);
        audit.record("REFERENCE_LINKED", "PRODUCT", sourceCode,
            Map.of("target", targetCode, "type", type));
    }

    @Transactional
    public void unlink(String sourceCode, String targetCode, String type) {
        references.unlink(sourceCode, targetCode, type);
        audit.record("REFERENCE_UNLINKED", "PRODUCT", sourceCode,
            Map.of("target", targetCode, "type", type));
    }

    // ---------------------------------------------------------------- prices

    @Transactional
    public UUID priceVariant(UUID variantId, PriceCommand command) {
        UUID rowId = prices.priceVariant(variantId, command);
        // The amount is recorded here as well as in price_row, because a
        // withdrawn or superseded row is hard to correlate later and the
        // question asked weeks afterwards is "who set 499", not "which row".
        audit.record("PRICE_SET", "VARIANT", variantId.toString(),
            Map.of("amount", command.amount().toPlainString(),
                   "currency", command.currency(), "row", rowId.toString()));
        return rowId;
    }

    @Transactional
    public UUID priceProduct(UUID productId, PriceCommand command) {
        UUID rowId = prices.priceProduct(productId, command);
        audit.record("PRICE_SET", "PRODUCT", productId.toString(),
            Map.of("amount", command.amount().toPlainString(),
                   "currency", command.currency(), "row", rowId.toString()));
        return rowId;
    }

    @Transactional
    public void reprice(UUID priceRowId, long expectedVersion, BigDecimal amount, BigDecimal mrp) {
        String actor = CurrentStaff.require().email();
        prices.reprice(priceRowId, expectedVersion, amount, mrp, actor);
        audit.record("PRICE_CHANGED", "PRICE_ROW", priceRowId.toString(),
            Map.of("amount", amount.toPlainString()));
    }

    @Transactional
    public void withdrawPrice(UUID priceRowId, long expectedVersion) {
        prices.withdraw(priceRowId, expectedVersion, CurrentStaff.require().email());
        audit.record("PRICE_WITHDRAWN", "PRICE_ROW", priceRowId.toString(), Map.of());
    }

    // ------------------------------------------------------------------- tax

    @Transactional
    public TaxAdminService.TaxClassView createTaxClass(String code, String name, String hsnCode) {
        TaxAdminService.TaxClassView created = tax.createClass(code, name, hsnCode);
        audit.record("TAX_CLASS_CREATED", "TAX_CLASS", code, Map.of("name", name));
        return created;
    }

    @Transactional
    public void renameTaxClass(String code, String name, String hsnCode) {
        tax.renameClass(code, name, hsnCode);
        audit.record("TAX_CLASS_RENAMED", "TAX_CLASS", code, Map.of("name", name));
    }

    @Transactional
    public TaxAdminService.TaxRateView addTaxRate(String taxClassCode, String country, String region,
                                                  BigDecimal rate, BigDecimal minItemValue,
                                                  Instant validFrom, Instant validTo) {
        TaxAdminService.TaxRateView created = tax.addRate(taxClassCode, country, region, rate,
            minItemValue, validFrom, validTo);
        audit.record("TAX_RATE_ADDED", "TAX_CLASS", taxClassCode,
            Map.of("rate", rate.toPlainString()));
        return created;
    }

    // ----------------------------------------------------------------- stock

    @Transactional
    public void receiveStock(UUID variantId, UUID warehouseId, int quantity, String reference) {
        inventory.receive(variantId, warehouseId, quantity);
        audit.record("STOCK_RECEIVED", "VARIANT", variantId.toString(),
            Map.of("warehouse", warehouseId.toString(), "quantity", quantity,
                   "reference", reference == null ? "" : reference));
    }

    @Transactional
    public void countStock(UUID variantId, UUID warehouseId, int counted, String reason) {
        inventory.adjust(variantId, warehouseId, counted, reason);
        audit.record("STOCK_COUNTED", "VARIANT", variantId.toString(),
            Map.of("warehouse", warehouseId.toString(), "counted", counted,
                   "reason", reason == null ? "" : reason));
    }

    @Transactional
    public void setSafetyStock(UUID variantId, UUID warehouseId, int safetyStock) {
        inventory.setSafetyStock(variantId, warehouseId, safetyStock);
        audit.record("SAFETY_STOCK_SET", "VARIANT", variantId.toString(),
            Map.of("warehouse", warehouseId.toString(), "safetyStock", safetyStock));
    }
}
