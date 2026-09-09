package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.persistence.*;

import java.util.*;

/**
 * The "style". Variants live inside this aggregate (see §4.3 of the bounded-context
 * doc): a SKU has no meaning outside its style and they change together.
 */
@Entity
@Table(name = "product")
public class Product extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "gender", length = 20)
    private String gender;

    @Column(name = "age_group", length = 20)
    private String ageGroup;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    /** GST slab this product falls into; drives the tax extracted from its gross price. */
    @Column(name = "tax_class_id")
    private java.util.UUID taxClassId;

    /**
     * Many-to-many by design: a kurta belongs in "Women > Kurtas" and in
     * "Festive Edit" at the same time, and both must list it.
     */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "product_category",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new LinkedHashSet<>();

    protected Product() {}

    public Product(String code) { this.code = code; }

    public String getCode() { return code; }
    public String getStatus() { return status; }
    public String getGender() { return gender; }
    public String getAgeGroup() { return ageGroup; }
    public int getReviewCount() { return reviewCount; }
    public java.util.UUID getTaxClassId() { return taxClassId; }

    public void setGender(String gender) { this.gender = gender; }
    public void setAgeGroup(String ageGroup) { this.ageGroup = ageGroup; }

    public Set<Category> getCategories() { return Collections.unmodifiableSet(categories); }

    public Set<UUID> getCategoryIds() {
        return categories.stream().map(BaseEntity::getId)
            .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    void assignTo(Category category) { categories.add(category); }

    /** Lifecycle transitions are behaviour on the aggregate, not setters on a bag of fields. */
    @jakarta.persistence.Column(name = "returnable", nullable = false)
    private boolean returnable = true;

    public boolean isReturnable() { return returnable; }
    public void setReturnable(boolean returnable) { this.returnable = returnable; }

    public void activate() {
        if (!"DRAFT".equals(status) && !"PENDING_APPROVAL".equals(status)) {
            // A business rule a caller can be told about, not a programming error —
            // an admin's "activate" button and an archived-product republish both
            // reach this and need a 409 with a reason, not a 500.
            throw BusinessException.conflict("product.invalid_status",
                "Cannot activate a product in status " + status);
        }
        this.status = "ACTIVE";
    }

    public void archive() { this.status = "ARCHIVED"; }
}
