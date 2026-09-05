package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.*;

/**
 * Tier-3 descriptive facet: fabric, fit, occasion, craft_work.
 *
 * <p>These are EAV rather than columns because the vocabulary is merchandiser-owned
 * and category-specific — a saree exposes {@code craft_work}, a sneaker does not,
 * and adding "sleeve_length" must not require a migration. Tier-1 (size/colour)
 * and Tier-2 (brand/gender/season) deliberately stay as real columns, because
 * those are queried on every request and drive variant identity.
 */
@Entity
@Table(name = "attribute_definition")
public class AttributeDefinition extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "data_type", nullable = false, length = 20)
    private String dataType;

    @Column(name = "multi_valued", nullable = false) private boolean multiValued;
    @Column(name = "localized",    nullable = false) private boolean localized;
    @Column(name = "facetable",    nullable = false) private boolean facetable;
    @Column(name = "searchable",   nullable = false) private boolean searchable;

    @Column(name = "unit", length = 20)  private String unit;
    @Column(name = "position", nullable = false) private int position;

    @OneToMany(mappedBy = "attribute", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttributeOption> options = new ArrayList<>();

    protected AttributeDefinition() {}

    public AttributeDefinition(String code, String dataType) {
        this.code = code;
        this.dataType = dataType;
    }

    public String getCode() { return code; }
    public String getDataType() { return dataType; }
    public boolean isMultiValued() { return multiValued; }
    public boolean isLocalized() { return localized; }
    public boolean isFacetable() { return facetable; }
    public String getUnit() { return unit; }
    public List<AttributeOption> getOptions() { return Collections.unmodifiableList(options); }

    public AttributeDefinition multiValued(boolean v) { this.multiValued = v; return this; }
    public AttributeDefinition localized(boolean v)   { this.localized = v;   return this; }
    public AttributeDefinition facetable(boolean v)   { this.facetable = v;   return this; }
    public AttributeDefinition searchable(boolean v)  { this.searchable = v;  return this; }
    public AttributeDefinition unit(String v)         { this.unit = v;        return this; }

    public AttributeOption addOption(String optionCode) {
        AttributeOption o = new AttributeOption(this, optionCode, options.size() * 10);
        options.add(o);
        return o;
    }

    public Optional<AttributeOption> option(String optionCode) {
        return options.stream().filter(o -> o.getCode().equals(optionCode)).findFirst();
    }
}
