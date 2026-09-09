package com.fashion.commerce.user.domain;

import jakarta.persistence.*;

/**
 * One grantable capability — {@code PRODUCT_PUBLISH}, {@code ORDER_REFUND},
 * and so on.
 *
 * <p>Fixed reference data, not administrator-editable: a permission only
 * means something because some endpoint's authorization check names it, so
 * the set of codes that exist is a code-level decision, not a data-entry
 * one. {@link Role} is the layer an administrator actually configures.
 */
@Entity
@Table(name = "permission")
public class Permission {

    @Id
    @Column(name = "code", length = 60)
    private String code;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    protected Permission() {}

    public String getCode() { return code; }
    public String getDescription() { return description; }
}
