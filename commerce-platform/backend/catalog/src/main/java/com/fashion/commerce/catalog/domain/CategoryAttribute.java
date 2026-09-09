package com.fashion.commerce.catalog.domain;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * The category "template" row: which attributes a category exposes, and which
 * of them a merchandiser must fill in before the product can go live.
 *
 * <p>Templates are inherited through the category DAG — see
 * {@code DefaultAttributeService.mandatoryFor}. Declaring "country_of_origin is
 * mandatory" once on the root category is the whole point; repeating it on every
 * leaf is how the SAP classification system became unmaintainable.
 */
@Entity
@Table(name = "category_attribute")
@IdClass(CategoryAttribute.Key.class)
public class CategoryAttribute {

    @Id @Column(name = "category_id",  nullable = false) private UUID categoryId;
    @Id @Column(name = "attribute_id", nullable = false) private UUID attributeId;

    @Column(name = "mandatory", nullable = false) private boolean mandatory;
    @Column(name = "position",  nullable = false) private int position;

    protected CategoryAttribute() {}

    public CategoryAttribute(UUID categoryId, UUID attributeId, boolean mandatory, int position) {
        this.categoryId = categoryId;
        this.attributeId = attributeId;
        this.mandatory = mandatory;
        this.position = position;
    }

    public UUID getCategoryId()  { return categoryId; }
    public UUID getAttributeId() { return attributeId; }
    public boolean isMandatory() { return mandatory; }
    public int getPosition()     { return position; }

    public static class Key implements Serializable {
        private UUID categoryId;
        private UUID attributeId;

        public Key() {}
        public Key(UUID categoryId, UUID attributeId) {
            this.categoryId = categoryId; this.attributeId = attributeId;
        }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(categoryId, k.categoryId)
                && Objects.equals(attributeId, k.attributeId);
        }
        @Override public int hashCode() { return Objects.hash(categoryId, attributeId); }
    }
}
