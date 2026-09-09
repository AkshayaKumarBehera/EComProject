package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.VariantAdminService;
import com.fashion.commerce.catalog.api.VariantOption;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductVariantRepository;
import com.fashion.commerce.catalog.persistence.VariantAxisRepository;
import com.fashion.commerce.catalog.persistence.VariantAxisTranslationRepository;
import com.fashion.commerce.catalog.persistence.VariantAxisValueRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class DefaultVariantAdminService implements VariantAdminService {

    private static final String DEFAULT_LOCALE = "en-IN";
    private static final int STEP = 10;

    private final VariantAxisRepository axes;
    private final VariantAxisValueRepository axisValueRepository;
    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final VariantAxisTranslationRepository translations;
    private final CatalogEvents events;

    DefaultVariantAdminService(VariantAxisRepository axes, VariantAxisValueRepository axisValueRepository,
                               ProductVariantRepository variants, ProductRepository products,
                               VariantAxisTranslationRepository translations, CatalogEvents events) {
        this.axes = axes;
        this.axisValueRepository = axisValueRepository;
        this.variants = variants;
        this.products = products;
        this.translations = translations;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AxisView> listAxes() {
        return axes.findAll().stream()
            .sorted(Comparator.comparing(VariantAxis::getPosition))
            .map(this::toView)
            .toList();
    }

    @Override
    @Transactional
    public AxisView createAxis(String code, String name) {
        axes.findByCode(code).ifPresent(a -> {
            throw BusinessException.conflict("axis.exists", "Axis " + code + " already exists");
        });
        int position = axes.findAll().size() * STEP;
        VariantAxis axis = axes.saveAndFlush(new VariantAxis(code, position));
        translations.upsertAxisName(axis.getId(), DEFAULT_LOCALE, name);
        return toView(axis);
    }

    @Override
    @Transactional
    public AxisValueView addAxisValue(String axisCode, String valueCode, String name) {
        VariantAxis axis = requireAxis(axisCode);
        if (axis.getValues().stream().anyMatch(v -> v.getCode().equals(valueCode))) {
            throw BusinessException.conflict("axis_value.exists",
                "Value " + valueCode + " already exists on axis " + axisCode);
        }
        VariantAxisValue value = axis.addValue(valueCode, axis.getValues().size() * STEP);
        // Saved directly rather than relying on the parent's cascade to have
        // flushed by now — see VariantAxisValueRepository's own note.
        VariantAxisValue saved = axisValueRepository.saveAndFlush(value);
        translations.upsertValueName(saved.getId(), DEFAULT_LOCALE, name);
        return new AxisValueView(saved.getId(), saved.getCode(), name, saved.getPosition());
    }

    @Override
    @Transactional
    public VariantOption createVariant(String productCode, String sku, String ean,
                                       Map<String, String> axisValues) {
        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        variants.findBySku(sku).ifPresent(v -> {
            throw BusinessException.conflict("variant.exists", "SKU " + sku + " already exists");
        });

        int position = variants.findByProductIdOrderByPositionAsc(product.getId()).size() * STEP;
        ProductVariant variant = new ProductVariant(product, sku);
        variant.setEan(ean);
        variant.place(position);

        Map<String, String> resolved = new LinkedHashMap<>();
        axisValues.forEach((axisCode, valueCode) -> {
            VariantAxis axis = requireAxis(axisCode);
            VariantAxisValue value = axis.getValues().stream()
                .filter(v -> v.getCode().equals(valueCode))
                .findFirst()
                .orElseThrow(() -> BusinessException.notFound("VariantAxisValue", axisCode + ":" + valueCode));
            variant.setAxisValue(axis, value);
            resolved.put(axisCode, valueCode);
        });

        ProductVariant saved = variants.save(variant);
        events.changed(product.getId(), productCode, "variants");
        return new VariantOption(saved.getId(), sku, resolved, position, saved.getStatus());
    }

    @Override
    @Transactional
    public void discontinueVariant(UUID variantId) {
        ProductVariant variant = variants.findById(variantId)
            .orElseThrow(() -> BusinessException.notFound("Variant", variantId));
        variant.discontinue();
        Product product = variant.getProduct();
        events.changed(product.getId(), product.getCode(), "variants");
    }

    private VariantAxis requireAxis(String code) {
        return axes.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("VariantAxis", code));
    }

    private AxisView toView(VariantAxis axis) {
        return new AxisView(axis.getId(), axis.getCode(),
            translations.axisName(axis.getId(), DEFAULT_LOCALE), axis.getPosition(),
            axis.getValues().stream()
                .map(v -> new AxisValueView(v.getId(), v.getCode(),
                    translations.valueName(v.getId(), DEFAULT_LOCALE), v.getPosition()))
                .toList());
    }
}
