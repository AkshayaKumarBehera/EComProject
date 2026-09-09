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

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "category_parent",
        joinColumns = @JoinColumn(name = "category_id"),
        inverseJoinColumns = @JoinColumn(name = "parent_id"))
    private Set<Category> parents = new LinkedHashSet<>();

    protected Category() {}

    public Category(String code) { this.code = code; }

    public String getCode() { return code; }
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
