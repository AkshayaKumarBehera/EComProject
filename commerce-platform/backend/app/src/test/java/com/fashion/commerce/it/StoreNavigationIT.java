package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each storefront's menu shows what that storefront sells.
 *
 * <p>Categories are one shared taxonomy — deliberately, because two brands
 * describing "Audio" differently is worse than sharing the word. What is not
 * shared is which part of it a site offers, and the menu was built from the
 * whole table: an apparel header carried "Electronics", and an electronics
 * header carried Women, Men and Kids.
 *
 * <p>Membership is derived rather than assigned, and the test is exclusion
 * rather than inclusion: a category is dropped only when something in it sells
 * somewhere else and nothing in it sells here. A department with no products
 * anywhere stays, because emptiness is a merchandising gap rather than evidence
 * that it belongs to another store — an earlier version required stock to
 * appear at all and deleted "New in", "Kids" and "Sale" from every menu.
 */
class StoreNavigationIT extends AbstractIntegrationTest {

    @Autowired CatalogNavigationService navigation;
    @Autowired CategoryService categories;
    @Autowired com.fashion.commerce.catalog.api.CategoryNavigationService menus;
    @Autowired ProductPublishingService publishing;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID apparelStore;
    UUID electronicsStore;

    @BeforeEach
    void world() {
        apparelStore = fixtures.store("NAV-APPAREL");
        electronicsStore = fixtures.store("NAV-ELEC");

        for (String code : List.of("women", "kurtas", "electronics", "audio")) {
            categories.create(code);
        }
        categories.addParent("kurtas", "women");
        categories.addParent("audio", "electronics");

        sell("NAV-KURTA", "kurtas", "NAV-APPAREL");
        sell("NAV-HEADPHONES", "audio", "NAV-ELEC");
    }

    private void sell(String productCode, String categoryCode, String storeCode) {
        fixtures.product(productCode);
        categories.assignProduct(productCode, categoryCode);
        tx.executeWithoutResult(s -> publishing.publish(productCode, storeCode));
    }

    private List<String> menu(UUID storeId) {
        return navigation.navigationTree(storeId, "en-IN").stream().map(CategoryNode::code).toList();
    }

    @Test
    @DisplayName("an apparel store's menu carries no electronics department")
    void apparel_menu_excludes_electronics() {
        assertThat(menu(apparelStore)).containsExactly("women");
    }

    @Test
    @DisplayName("an electronics store's menu carries no apparel department")
    void electronics_menu_excludes_apparel() {
        assertThat(menu(electronicsStore)).containsExactly("electronics");
    }

    @Test
    @DisplayName("a department appears because something beneath it sells, not because it does")
    void ancestors_come_along() {
        // Nothing is pinned to "women" itself — a department never is. It is in
        // the menu because "kurtas" beneath it has stock, which is the whole
        // reason the rule walks up the tree rather than matching directly.
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM product_category pc
                  JOIN category c ON c.id = pc.category_id WHERE c.code = 'women'
                """, Integer.class))
            .isZero();

        assertThat(navigation.navigationTree(apparelStore, "en-IN"))
            .singleElement()
            .satisfies(women -> {
                assertThat(women.code()).isEqualTo("women");
                assertThat(women.children()).extracting(CategoryNode::code).containsExactly("kurtas");
            });
    }

    @Test
    @DisplayName("publishing the same product to both stores puts the department in both menus")
    void publishing_widens_the_menu() {
        tx.executeWithoutResult(s -> publishing.publish("NAV-KURTA", "NAV-ELEC"));

        assertThat(menu(electronicsStore))
            .as("one act — publishing — decides both the listing and the menu")
            .containsExactlyInAnyOrder("electronics", "women");
    }

    @Test
    @DisplayName("unpublishing takes the department back out of that store's menu")
    void unpublishing_narrows_it() {
        tx.executeWithoutResult(s -> publishing.publish("NAV-KURTA", "NAV-ELEC"));
        assertThat(menu(electronicsStore)).contains("women");

        tx.executeWithoutResult(s -> publishing.unpublish("NAV-KURTA", "NAV-ELEC"));

        assertThat(menu(electronicsStore))
            .as("it still sells in apparel, so it belongs there and not here")
            .doesNotContain("women");
        assertThat(menu(apparelStore)).contains("women");
    }

    @Test
    @DisplayName("unpublishing the last copy anywhere leaves the department as scaffolding")
    void the_last_unpublish_leaves_an_empty_department() {
        tx.executeWithoutResult(s -> publishing.unpublish("NAV-KURTA", "NAV-APPAREL"));

        // Nothing sells in "women" in any store now, so it stops being another
        // store's department and goes back to being an empty one — which every
        // menu keeps. Deleting it here would be deleting a merchandiser's
        // structure on the strength of a single unpublish.
        assertThat(menu(apparelStore)).contains("women");
        assertThat(menu(electronicsStore)).contains("women");
    }

    @Test
    @DisplayName("an empty department stays in every menu")
    void empty_departments_survive() {
        // Scaffolding a merchandiser builds before stocking it. Requiring stock
        // to appear deleted these everywhere, which is the regression this
        // pins: nothing sells in "sale" yet, in either store.
        categories.create("sale");
        categories.create("new-in");

        assertThat(menu(apparelStore)).contains("sale", "new-in");
        assertThat(menu(electronicsStore)).contains("sale", "new-in");
    }

    @Test
    @DisplayName("a department stocked only elsewhere is the one that disappears")
    void foreign_departments_are_the_exception() {
        // "electronics" sells in one store and not the other, so it is dropped
        // from the one that does not sell it — and only from that one.
        assertThat(menu(apparelStore)).doesNotContain("electronics");
        assertThat(menu(electronicsStore)).contains("electronics");
    }

    @Test
    @DisplayName("an empty department that later stocks elsewhere leaves this menu")
    void emptiness_is_not_permanent_protection() {
        categories.create("gadgets");
        assertThat(menu(apparelStore)).contains("gadgets");

        sell("NAV-GADGET", "gadgets", "NAV-ELEC");

        assertThat(menu(apparelStore))
            .as("once it belongs to another store it stops being neutral scaffolding")
            .doesNotContain("gadgets");
        assertThat(menu(electronicsStore)).contains("gadgets");
    }

    // ------------------------------------------------------------- overrides

    @Test
    @DisplayName("an empty department can be kept out of one store's menu")
    void an_empty_department_can_be_hidden() {
        // The case derivation cannot reach: "new-in" and "sale" are both empty
        // everywhere, so no rule reading the catalogue can know an electronics
        // site wants one and not the other. That is a decision, and it is
        // recorded rather than inferred.
        categories.create("new-in");
        categories.create("sale");

        menus.hide("new-in", electronicsStore, "merchandiser@example.com");

        assertThat(menu(electronicsStore)).contains("sale").doesNotContain("new-in");
        assertThat(menu(apparelStore))
            .as("a decision for one store says nothing about another")
            .contains("new-in", "sale");
    }

    @Test
    @DisplayName("a department stocked elsewhere can be forced into a menu")
    void a_foreign_department_can_be_shown() {
        assertThat(menu(apparelStore)).doesNotContain("electronics");

        menus.show("electronics", apparelStore, "merchandiser@example.com");

        assertThat(menu(apparelStore))
            .as("the override wins over what the catalogue implies")
            .contains("electronics");
    }

    @Test
    @DisplayName("clearing a decision returns the category to deriving, which may hide it")
    void clearing_returns_to_derivation() {
        menus.show("electronics", apparelStore, "merchandiser@example.com");
        assertThat(menu(apparelStore)).contains("electronics");

        menus.derive("electronics", apparelStore);

        assertThat(menu(apparelStore))
            .as("back to normal means derived, not shown — and derived hides this one")
            .doesNotContain("electronics");
    }

    @Test
    @DisplayName("only the decisions are listed, not the whole derived menu")
    void overrides_list_decisions_only() {
        menus.hide("electronics", electronicsStore, "merchandiser@example.com");

        assertThat(menus.overridesFor(electronicsStore))
            .singleElement()
            .satisfies(row -> {
                assertThat(row.categoryCode()).isEqualTo("electronics");
                assertThat(row.visible()).isFalse();
                assertThat(row.updatedBy()).isEqualTo("merchandiser@example.com");
            });
        assertThat(menus.overridesFor(apparelStore))
            .as("nothing was decided for the other store")
            .isEmpty();
    }
}
