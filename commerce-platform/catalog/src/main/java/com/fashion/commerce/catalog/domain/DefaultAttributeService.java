package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.catalog.persistence.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultAttributeService implements AttributeService {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final AttributeDefinitionRepository definitions;
    private final ProductAttributeValueRepository values;
    private final CategoryAttributeRepository templates;
    private final AttributeLabelRepository labels;
    private final CatalogEvents events;

    DefaultAttributeService(ProductRepository products,
                            CategoryRepository categories,
                            AttributeDefinitionRepository definitions,
                            ProductAttributeValueRepository values,
                            CategoryAttributeRepository templates, AttributeLabelRepository labels,
                            CatalogEvents events) {
        this.products = products;
        this.categories = categories;
        this.definitions = definitions;
        this.values = values;
        this.templates = templates;
        this.labels = labels;
        this.events = events;
    }

    @Override
    @Transactional
    public void setValue(String productCode, String attributeCode, AttributeValue value) {
        setValue(productCode, attributeCode, null, value);
    }

    @Override
    @Transactional
    public void setValue(String productCode, String attributeCode, String locale, AttributeValue value) {
        Product product = requireProduct(productCode);
        AttributeDefinition attribute = requireAttribute(attributeCode);
        checkLocale(attribute, locale);
        checkType(attribute, value);

        values.deleteByProductIdAndAttributeId(product.getId(), attribute.getId());
        values.save(row(product.getId(), attribute, locale, value));
        events.changed(product.getId(), productCode, "attributes");
    }

    @Override
    @Transactional
    public void addValue(String productCode, String attributeCode, AttributeValue value) {
        Product product = requireProduct(productCode);
        AttributeDefinition attribute = requireAttribute(attributeCode);

        if (!attribute.isMultiValued()) {
            throw BusinessException.unprocessable("attribute.single_valued",
                "Attribute %s is single-valued; use setValue to replace it".formatted(attributeCode));
        }
        checkLocale(attribute, null);
        checkType(attribute, value);

        var existing = values.findByProductIdAndAttributeId(product.getId(), attribute.getId());
        ProductAttributeValue added = row(product.getId(), attribute, null, value);
        added.setPosition(existing.size() * 10);
        values.save(added);
        events.changed(product.getId(), productCode, "attributes");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductAttribute> valuesFor(String productCode, String locale) {
        Product product = requireProduct(productCode);

        // Group by attribute so a multi-valued attribute renders as one row with
        // several values, which is how a PDP spec table is actually laid out.
        Map<String, List<ProductAttributeValue>> byCode = new LinkedHashMap<>();
        Map<String, AttributeDefinition> defs = new LinkedHashMap<>();
        for (var v : values.findByProductIdOrderByPositionAsc(product.getId())) {
            String code = v.getAttribute().getCode();
            byCode.computeIfAbsent(code, k -> new ArrayList<>()).add(v);
            defs.putIfAbsent(code, v.getAttribute());
        }

        // Both label maps are fetched once for the whole spec table rather than
        // per row: seven attributes with several options each would otherwise be
        // a query apiece.
        Map<String, String> attributeLabels = labels.attributeLabels(locale);
        Map<String, String> optionLabels = labels.optionLabels(locale);

        return byCode.entrySet().stream()
            .map(e -> {
                AttributeDefinition d = defs.get(e.getKey());
                return new ProductAttribute(d.getCode(),
                    attributeLabels.getOrDefault(d.getCode(), d.getCode()),
                    d.getDataType(), d.getUnit(), d.isFacetable(),
                    e.getValue().stream().map(v -> display(d, v, optionLabels)).toList());
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributeRequirement> templateFor(String categoryCode) {
        Category category = categories.findByCode(categoryCode)
            .orElseThrow(() -> BusinessException.notFound("Category", categoryCode));
        return requirements(categories.findAncestorIds(category.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public void validate(String productCode) {
        Product product = requireProduct(productCode);

        // Template inheritance: walk up from every category the product sits in.
        Set<UUID> scope = new LinkedHashSet<>();
        for (UUID categoryId : product.getCategoryIds()) {
            scope.addAll(categories.findAncestorIds(categoryId));
        }
        if (scope.isEmpty()) return;   // uncategorised product has nothing to satisfy

        Set<UUID> present = values.findByProductIdOrderByPositionAsc(product.getId()).stream()
            .map(v -> v.getAttribute().getId())
            .collect(java.util.stream.Collectors.toSet());

        List<String> missing = requirements(scope).stream()
            .filter(AttributeRequirement::mandatory)
            .filter(r -> definitions.findByCode(r.code())
                .map(d -> !present.contains(d.getId())).orElse(false))
            .map(AttributeRequirement::code)
            .toList();

        if (!missing.isEmpty()) {
            throw BusinessException.unprocessable("attribute.mandatory_missing",
                "Product %s is missing mandatory attributes: %s"
                    .formatted(productCode, String.join(", ", missing)));
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Merges the templates of several categories. When the same attribute is
     * declared by more than one ancestor, mandatory wins — a stricter ancestor
     * must not be weakened by a laxer sibling branch.
     */
    private List<AttributeRequirement> requirements(Collection<UUID> categoryIds) {
        Map<UUID, CategoryAttribute> merged = new LinkedHashMap<>();
        for (var ca : templates.findByCategoryIdInOrderByPositionAsc(categoryIds)) {
            merged.merge(ca.getAttributeId(), ca,
                (a, b) -> a.isMandatory() ? a : b);
        }
        return definitions.findByIdInOrderByPositionAsc(merged.keySet()).stream()
            .map(d -> new AttributeRequirement(d.getCode(), d.getDataType(),
                merged.get(d.getId()).isMandatory(), merged.get(d.getId()).getPosition()))
            .toList();
    }

    private ProductAttributeValue row(UUID productId, AttributeDefinition a,
                                      String locale, AttributeValue v) {
        return switch (v) {
            case AttributeValue.Text t   -> ProductAttributeValue.text(productId, a, locale, t.value());
            case AttributeValue.Number n -> ProductAttributeValue.number(productId, a, locale, n.value());
            case AttributeValue.Flag f   -> ProductAttributeValue.flag(productId, a, locale, f.value());
            case AttributeValue.Date d   -> ProductAttributeValue.date(productId, a, locale, d.value());
            case AttributeValue.Option o -> ProductAttributeValue.option(productId, a, locale,
                a.option(o.optionCode())
                 .orElseThrow(() -> BusinessException.unprocessable("attribute.unknown_option",
                     "%s is not a valid option for %s".formatted(o.optionCode(), a.getCode())))
                 .getId());
        };
    }

    private void checkType(AttributeDefinition a, AttributeValue v) {
        String supplied = switch (v) {
            case AttributeValue.Text t   -> "STRING";
            case AttributeValue.Number n -> "NUMBER";
            case AttributeValue.Flag f   -> "BOOLEAN";
            case AttributeValue.Date d   -> "DATE";
            case AttributeValue.Option o -> "ENUM";
        };
        if (!a.getDataType().equals(supplied)) {
            throw BusinessException.unprocessable("attribute.type_mismatch",
                "Attribute %s is declared %s but a %s value was supplied"
                    .formatted(a.getCode(), a.getDataType(), supplied));
        }
    }

    private void checkLocale(AttributeDefinition a, String locale) {
        if (a.isLocalized() && locale == null) {
            throw BusinessException.unprocessable("attribute.locale_required",
                "Attribute %s is localized and requires a locale".formatted(a.getCode()));
        }
        if (!a.isLocalized() && locale != null) {
            throw BusinessException.unprocessable("attribute.not_localized",
                "Attribute %s is not localized; a locale must not be supplied".formatted(a.getCode()));
        }
    }

    private String display(AttributeDefinition d, ProductAttributeValue v,
                           Map<String, String> optionLabels) {
        if (v.getOptionId() != null) {
            return d.getOptions().stream()
                .filter(o -> o.getId().equals(v.getOptionId()))
                .map(o -> optionLabels.getOrDefault(d.getCode() + "/" + o.getCode(), o.getCode()))
                .findFirst().orElse("?");
        }
        if (v.getStringValue()  != null) return v.getStringValue();
        if (v.getNumberValue()  != null) return v.getNumberValue().stripTrailingZeros().toPlainString();
        if (v.getBooleanValue() != null) return String.valueOf(v.getBooleanValue());
        if (v.getDateValue()    != null) return v.getDateValue().toString();
        return "";
    }

    private Product requireProduct(String code) {
        return products.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    private AttributeDefinition requireAttribute(String code) {
        return definitions.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Attribute", code));
    }
}
