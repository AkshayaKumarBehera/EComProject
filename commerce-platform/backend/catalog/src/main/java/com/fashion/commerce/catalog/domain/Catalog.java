package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A named body of merchandise.
 *
 * <p>The level the hierarchy was missing. Without it a "catalog" was only ever
 * implied — whatever a store happened to have published — so a store's catalog
 * screen had no structure to show and fell back to listing every product on the
 * platform. Structure is now store → catalog → category → product → variant.
 *
 * <p>A category belongs to exactly one catalog. That is what makes the hierarchy
 * answer a question: "which catalog is this in" has one answer, so a drill-down
 * terminates and a product's place does not depend on the path taken to reach
 * it.
 *
 * <p>A store carries several ({@code store_catalog}), which is how two
 * storefronts share departments without duplicating them — "Home & lifestyle"
 * and "Sale" live in one catalog that both carry, rather than existing twice and
 * having to be edited twice.
 *
 * <p>Catalog is structure, not visibility. What is live in a store remains
 * {@code product_store}, and which departments reach a storefront's menu remains
 * {@code category_store}. A category can sit in a store's catalog and still be
 * hidden from its menu — which is exactly what "Kids" is on the electronics
 * site.
 */
@Entity
@Table(name = "catalog")
public class Catalog extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    /**
     * Where a category goes when its creator names no catalog.
     *
     * <p>At most one row may set this, enforced by a partial unique index rather
     * than by convention. It exists because a category cannot be created outside
     * a catalog, and requiring every call site to choose one would make the
     * ordinary single-catalog case pay for the rare multi-catalog one.
     */
    @Column(name = "is_default", nullable = false)
    private boolean defaultCatalog;

    protected Catalog() {}

    public Catalog(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getStatus() { return status; }
    public boolean isDefaultCatalog() { return defaultCatalog; }

    public void rename(String name) { this.name = name; }
}
