package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-1 parity: "the category hierarchy is a DAG and stays acyclic".
 *
 * <p>The two failure modes worth testing are the ones a tree could never have:
 * a cycle (which makes recursive navigation unbounded) and a diamond (which
 * duplicates products on a listing page).
 */
class CategoryDagIT extends AbstractIntegrationTest {

    @Autowired CategoryService categories;

    @BeforeEach
    void hierarchy() {
        // women ─┬─ ethnic ─── kurtas
        //        └─ festive ──┘         (kurtas has TWO parents: a diamond)
        categories.create("women");
        categories.create("ethnic");
        categories.create("festive");
        categories.create("kurtas");
        categories.addParent("ethnic", "women");
        categories.addParent("festive", "women");
        categories.addParent("kurtas", "ethnic");
        categories.addParent("kurtas", "festive");
    }

    @Test
    @DisplayName("descendants reach through every branch, and a diamond node appears once")
    void descendants_traverse_the_dag() {
        assertThat(categories.descendantsOf("women"))
            .as("root reaches all four nodes including itself")
            .hasSize(4);

        assertThat(categories.descendantsOf("ethnic")).hasSize(2);   // ethnic + kurtas
        assertThat(categories.descendantsOf("kurtas")).hasSize(1);   // leaf: itself only
    }

    @Test
    @DisplayName("ancestors of a multi-parent node include both branches")
    void ancestors_traverse_upward() {
        assertThat(categories.ancestorsOf("kurtas"))
            .as("kurtas, ethnic, festive, women")
            .hasSize(4);
    }

    @Test
    @DisplayName("a link that would close a cycle is rejected")
    void cycle_is_rejected() {
        // women is already an ancestor of kurtas; making it a child closes the loop
        assertThatThrownBy(() -> categories.addParent("women", "kurtas"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cycle");
    }

    @Test
    @DisplayName("a category cannot be its own parent")
    void self_parent_is_rejected() {
        assertThatThrownBy(() -> categories.addParent("women", "women"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot be its own parent");
    }

    @Test
    @DisplayName("an indirect cycle several levels deep is still caught")
    void deep_cycle_is_rejected() {
        categories.create("anarkali");
        categories.addParent("anarkali", "kurtas");
        // women → ethnic → kurtas → anarkali; women must not become anarkali's child
        assertThatThrownBy(() -> categories.addParent("women", "anarkali"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cycle");
    }

    @Test
    @DisplayName("a product reachable by two paths is listed once, not twice")
    void diamond_does_not_duplicate_products() {
        fixtures.product("KURTA-A");
        categories.assignProduct("KURTA-A", "kurtas");

        // kurtas sits under both ethnic and festive, so "women" reaches it twice
        java.util.List<ProductSummary> listing = categories.productsIn("women", true);

        assertThat(listing).extracting(ProductSummary::code).containsExactly("KURTA-A");
    }

    @Test
    @DisplayName("excluding subcategories lists only direct assignments")
    void direct_assignment_only() {
        fixtures.product("KURTA-B");
        categories.assignProduct("KURTA-B", "kurtas");

        assertThat(categories.productsIn("women", false)).isEmpty();
        assertThat(categories.productsIn("kurtas", false)).hasSize(1);
    }
}
