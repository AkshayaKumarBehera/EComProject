package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.util.*;

/** 'size', 'color', 'fit' … Adding one is a data change, never a schema migration. */
@Entity
@Table(name = "variant_axis")
public class VariantAxis extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "position", nullable = false)
    private int position;

    @OneToMany(mappedBy = "axis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<VariantAxisValue> values = new ArrayList<>();

    protected VariantAxis() {}
    public VariantAxis(String code, int position) { this.code = code; this.position = position; }

    public String getCode() { return code; }
    public int getPosition() { return position; }
    public List<VariantAxisValue> getValues() { return Collections.unmodifiableList(values); }

    public VariantAxisValue addValue(String valueCode, int pos) {
        VariantAxisValue v = new VariantAxisValue(this, valueCode, pos);
        values.add(v);
        return v;
    }
}
