package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.*;

/**
 * A node in the merchandising hierarchy.
 *
 * <p>Deliberately a DAG, not a tree: "Kurtas" legitimately hangs under both
 * "Women > Ethnic Wear" and "Festive Shop", and forcing a single parent would
 * mean duplicating the category and then duplicating every product assignment
 * under it. SAP's CategoryModel is likewise many-to-many, so this is parity,
 * not novelty.
 *
 * <p>The cost of a DAG is that cycles become possible and cheap to create by
 * accident — so cycle rejection lives in {@code DefaultCategoryService} and is
 * tested. The database CHECK only stops the trivial self-parent case.
 */
@Entity
@Table(name = "category")
public class Category extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    /**
     * Order among the root categories — the departments in the main menu.
     *
     * <p>Only meaningful for a root. Everything else is ordered by its edge
     * ({@code category_parent.position}), because in a DAG a category can sit
     * third under one parent and first under another, and a single field here
     * could never say both.
     */
    @Column(name = "position", nullable = false)
    private int position;

    /**
     * The catalog this category belongs to — exactly one, never none.
     *
     * <p>Single-valued rather than a join, which is the constraint that makes
     * the hierarchy navigable: a drill-down from a catalog reaches each category
     * once, and "which catalog is this in" has an answer. Categories shared
     * between storefronts live in a catalog both stores carry, rather than in
     * two catalogs at once.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_id", nullable = false)
    private Catalog catalog;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "category_parent",
        joinColumns = @JoinColumn(name = "category_id"),
        inverseJoinColumns = @JoinColumn(name = "parent_id"))
    private Set<Category> parents = new LinkedHashSet<>();

    protected Category() {}

    public Category(String code, Catalog catalog) {
        this.code = code;
        this.catalog = catalog;
    }

    public String getCode() { return code; }
    public Catalog getCatalog() { return catalog; }

    /**
     * Package-private: moving a category between catalogs goes through
     * {@code CatalogAdminService}, which checks the target is not archived and
     * records who did it.
     */
    void moveToCatalog(Catalog target) { this.catalog = target; }
    public String getStatus() { return status; }
    public int getPosition() { return position; }

    /** Package-private: ordering goes through CategoryService, which validates the whole list. */
    void moveTo(int position) { this.position = position; }
    public Set<Category> getParents() { return Collections.unmodifiableSet(parents); }

    /**
     * Package-private: callers go through CategoryService, which is the only
     * place that can afford the recursive descendant query a cycle check needs.
     */
    void linkParent(Category parent) { parents.add(parent); }

    void unlinkParent(Category parent) { parents.remove(parent); }

    public void archive() { this.status = "ARCHIVED"; }
}
