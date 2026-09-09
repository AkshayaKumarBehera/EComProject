package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "variant_axis_value")
public class VariantAxisValue {

    @Id @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "axis_id", nullable = false)
    private VariantAxis axis;

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "position", nullable = false)
    private int position;

    protected VariantAxisValue() {}
    VariantAxisValue(VariantAxis axis, String code, int position) {
        this.axis = axis; this.code = code; this.position = position;
    }

    public UUID getId() { return id; }
    public VariantAxis getAxis() { return axis; }
    public String getCode() { return code; }
    public int getPosition() { return position; }
}
