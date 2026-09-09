package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.util.UUID;

/** One allowed value of an ENUM attribute ('chikankari', 'georgette'). */
@Entity
@Table(name = "attribute_option")
public class AttributeOption {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private AttributeDefinition attribute;

    @Column(name = "code", nullable = false, length = 80)
    private String code;

    @Column(name = "position", nullable = false)
    private int position;

    protected AttributeOption() {}

    AttributeOption(AttributeDefinition attribute, String code, int position) {
        this.attribute = attribute;
        this.code = code;
        this.position = position;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public AttributeDefinition getAttribute() { return attribute; }
}
