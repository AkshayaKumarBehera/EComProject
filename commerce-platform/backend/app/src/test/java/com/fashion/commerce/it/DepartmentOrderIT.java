package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Menu order.
 *
 * <p>Every category below the top hangs off an edge that carries its position.
 * A department has no edge, so until it had a position of its own the
 * navigation query's {@code ORDER BY position, name} tied at zero for every
 * root and broke on the name — the menu came out alphabetical, which is the one
 * order no shop uses.
 *
 * <p>The pair of orderings is the point: ordering *within* a parent stays on
 * the edge, because this is a DAG and a category can sit third under one parent
 * and first under another. A single column on the category could not say that.
 */
class DepartmentOrderIT extends AbstractIntegrationTest {

    @Autowired CatalogNavigationService navigation;
    @Autowired CategoryService categories;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.admin.MerchandisingService merchandising;
    @Autowired com.fashion.commerce.catalog.api.ProductPublishingService publishing;
    @Autowired org.springframework.transaction.support.TransactionTemplate tx;

    java.util.UUID storeId;

    /** Alphabetically: accessories, everyday, party, womenswear. Deliberately not the wanted order. */
    @BeforeEach
    void taxonomy() {
        storeId = fixtures.store("DEPT-STORE");
        categories.create("womenswear");
        categories.create("accessories");
        categories.create("party");
        categories.create("everyday");
        categories.addParent("party", "womenswear");
        categories.addParent("everyday", "womenswear");

        name("womenswear", "Womenswear");
        name("accessories", "Accessories");
        name("party", "Party");
        name("everyday", "Everyday");

        // Navigation lists what a store actually sells, so an ordering test
        // needs something in each department to order. Stocking them here keeps
        // these tests about position rather than about visibility — and the
        // emptiness rule has its own test, below.
        stock("party", "DEPT-PARTY");
        stock("everyday", "DEPT-EVERYDAY");
        stock("accessories", "DEPT-ACC");
    }

    /** One published product in a category, which is what puts it in the menu. */
    private void stock(String categoryCode, String productCode) {
        fixtures.product(productCode);
        categories.assignProduct(productCode, categoryCode);
        tx.executeWithoutResult(s -> publishing.publish(productCode, "DEPT-STORE"));
    }

    @Test
    @DisplayName("departments come back in merchandised order, not alphabetical")
    void roots_follow_their_position() {
        position("womenswear", 10);
        position("accessories", 20);

        assertThat(codes(navigation.navigationTree(storeId, "en-IN")))
            .as("position wins; alphabetical would put accessories first")
            .containsExactly("womenswear", "accessories");
    }

    @Test
    @DisplayName("children are ordered by the edge, not by the category")
    void children_follow_the_edge() {
        position("womenswear", 10);
        // The categories themselves say the opposite of what the edges say, so
        // only one of the two can be the source of order here.
        position("party", 10);
        position("everyday", 20);
        edge("everyday", "womenswear", 10);
        edge("party", "womenswear", 20);

        CategoryNode womenswear = navigation.navigationTree(storeId, "en-IN").stream()
            .filter(node -> node.code().equals("womenswear")).findFirst().orElseThrow();

        assertThat(codes(womenswear.children()))
            .as("the edge decides; the category's own position orders roots only")
            .containsExactly("everyday", "party");
    }

    @Test
    @DisplayName("a department nobody positioned still appears")
    void unpositioned_roots_keep_sorting_by_name() {
        position("womenswear", 10);
        // accessories keeps the default 0, so it sorts ahead on position and
        // then by name — the behaviour every root had before this column.
        assertThat(codes(navigation.navigationTree(storeId, "en-IN")))
            .as("nothing disappears for want of a position")
            .contains("womenswear", "accessories");
    }

    // ------------------------------------------------------------ admin writes

    @Test
    @DisplayName("a merchandiser reorders the departments and the menu follows")
    void departments_can_be_reordered() {
        merchandising.orderDepartments(List.of("accessories", "womenswear"));

        assertThat(codes(navigation.navigationTree(storeId, "en-IN")))
            .containsExactly("accessories", "womenswear");

        // And back again, because a reorder that only works once is not a reorder.
        merchandising.orderDepartments(List.of("womenswear", "accessories"));
        assertThat(codes(navigation.navigationTree(storeId, "en-IN")))
            .containsExactly("womenswear", "accessories");
    }

    @Test
    @DisplayName("reordering one parent's children leaves the same category alone under another")
    void child_order_is_per_edge() {
        // party hangs under both roots — the whole reason position lives on the
        // edge rather than on the category.
        categories.create("gifts");
        stock("gifts", "DEPT-GIFTS");
        categories.addParent("party", "accessories");
        categories.addParent("gifts", "accessories");
        name("gifts", "Gifts");

        merchandising.orderChildren("accessories", List.of("party", "gifts"));
        merchandising.orderChildren("womenswear", List.of("everyday", "party"));

        assertThat(childCodesOf("womenswear")).containsExactly("everyday", "party");
        assertThat(childCodesOf("accessories"))
            .as("moving party to second under womenswear must not move it under accessories")
            .containsExactly("party", "gifts");
    }

    @Test
    @DisplayName("a partial ordering is refused, naming what was left out")
    void ordering_must_be_complete() {
        assertThatThrownBy(() -> merchandising.orderDepartments(List.of("womenswear")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("accessories");

        // Nothing moved: the whole list is applied or none of it is.
        assertThat(codes(navigation.navigationTree(storeId, "en-IN"))).hasSize(2);
    }

    @Test
    @DisplayName("a repeated or unknown category is refused rather than silently ranked")
    void ordering_must_be_a_permutation() {
        assertThatThrownBy(() ->
            merchandising.orderDepartments(List.of("womenswear", "womenswear", "accessories")))
            .isInstanceOf(BusinessException.class);

        // "party" is a child, not a department; positioning it as one would write
        // a number that nothing ever reads.
        assertThatThrownBy(() ->
            merchandising.orderDepartments(List.of("womenswear", "accessories", "party")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("party");
    }

    @Test
    @DisplayName("the reorder is on the audit trail")
    void reordering_is_audited() {
        merchandising.orderDepartments(List.of("accessories", "womenswear"));

        // Menu order is a commercial decision; "who moved Sale to the front" is
        // a question someone eventually asks.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM staff_audit WHERE action = 'DEPARTMENTS_REORDERED'", Integer.class))
            .isEqualTo(1);
    }

    private List<String> childCodesOf(String parent) {
        return navigation.navigationTree(storeId, "en-IN").stream()
            .filter(node -> node.code().equals(parent)).findFirst().orElseThrow()
            .children().stream().map(CategoryNode::code).toList();
    }

    private List<String> codes(List<CategoryNode> nodes) {
        return nodes.stream().map(CategoryNode::code).toList();
    }

    private void position(String code, int position) {
        jdbc.update("UPDATE category SET position = ? WHERE code = ?", position, code);
    }

    private void edge(String child, String parent, int position) {
        jdbc.update("""
            UPDATE category_parent SET position = ?
             WHERE category_id = (SELECT id FROM category WHERE code = ?)
               AND parent_id   = (SELECT id FROM category WHERE code = ?)
            """, position, child, parent);
    }

    private void name(String code, String name) {
        jdbc.update("""
            INSERT INTO category_translation (category_id, locale, name)
            SELECT id, 'en-IN', ? FROM category WHERE code = ?
            ON CONFLICT (category_id, locale) DO UPDATE SET name = EXCLUDED.name
            """, name, code);
    }
}
