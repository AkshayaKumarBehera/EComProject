package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Variant axes (size, colour, fit…) and the SKUs built from them — the one
 * piece of Product Management that had no admin surface at all: nothing in
 * this codebase had ever created a {@code VariantAxis} or a
 * {@code ProductVariant} outside a test fixture's raw SQL.
 */
public interface VariantAdminService {

    record AxisValueView(UUID id, String code, String name, int position) {}

    record AxisView(UUID id, String code, String name, int position, List<AxisValueView> values) {}

    /** Every axis, with its values, in display order — populates a create-variant form's dropdowns. */
    List<AxisView> listAxes();

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    AxisView createAxis(String code, String name);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the axis is unknown or the value code already exists on it */
    AxisValueView addAxisValue(String axisCode, String valueCode, String name);

    /**
     * @param axisValues axis code → value code, e.g. {@code {"size": "M", "color": "navy-blue"}}
     * @throws com.fashion.commerce.shared.error.BusinessException if the SKU is taken, the product is
     *         unknown, or an axis or value code does not exist
     */
    VariantOption createVariant(String productCode, String sku, String ean, Map<String, String> axisValues);

    /** One-way, like {@code Product.archive} — a discontinued SKU is not brought back, a new one is cut. */
    void discontinueVariant(UUID variantId);
}
