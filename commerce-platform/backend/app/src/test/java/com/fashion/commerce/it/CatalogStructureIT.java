package com.fashion.commerce.it;

import com.fashion.commerce.admin.CatalogOperationsService;
import com.fashion.commerce.catalog.api.CatalogStructureService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.catalog.api.CatalogStructureService.CategoryNodeView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The catalog hierarchy: store → catalog → category → product.
 *
 * <p>What these pin is the shape the Backoffice screen depends on. Before the
 * catalog entity existed, a store's catalog screen had nothing structural to
 * show and listed every product on the platform — apparel kurtas on an
 * electronics store — so the property worth defending is that each level
 * answers only for what is actually beneath it.
 */
class CatalogStructureIT extends AbstractIntegrationTest {

    @Autowired CatalogStructureService structure;
    @Autowired CatalogOperationsService operations;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, otherStoreId, booksCatalog, toysCatalog;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CS-STORE");
        otherStoreId = fixtures.store("CS-OTHER");
        booksCatalog = catalog("cs-books", "Books", 0, storeId);
        toysCatalog  = catalog("cs-toys",  "Toys",  1, storeId);
        // Exists but is carried by nobody, so it can be assigned and archived.
        jdbc.update("INSERT INTO catalog (code, name, status) VALUES ('cs-orphan-x','Spare','ACTIVE') "
            + "ON CONFLICT (code) DO UPDATE SET status = 'ACTIVE'");
    }

    /**
     * Upserts, because `catalog` is deliberately not in the truncate list — the
     * default catalog has to survive between tests or every `INSERT INTO
     * category (code)` in the suite loses the row it would be assigned to.
     * `store_catalog` does go, cascading with `store`, so each test re-links.
     */
    private UUID catalog(String code, String name, int position, UUID forStore) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO catalog (code, name) VALUES (?, ?)
            ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class, code, name);
        jdbc.update("INSERT INTO store_catalog (store_id, catalog_id, position) VALUES (?,?,?) "
            + "ON CONFLICT DO NOTHING", forStore, id, position);
        return id;
    }

    private UUID category(String code, UUID catalogId, UUID parentId) {
        UUID id = jdbc.queryForObject(
            "INSERT INTO category (code, catalog_id) VALUES (?, ?) RETURNING id",
            UUID.class, code, catalogId);
        jdbc.update("INSERT INTO category_translation (category_id, locale, name) "
            + "VALUES (?, 'en-IN', ?)", id, code.toUpperCase());
        if (parentId != null) {
            jdbc.update("INSERT INTO category_parent (category_id, parent_id) VALUES (?,?)",
                id, parentId);
        }
        return id;
    }

    @Test
    @DisplayName("a store lists the catalogs it carries, in its own order")
    void catalogs_for_a_store() {
        assertThat(structure.catalogsForStore("CS-STORE"))
            .extracting(CatalogStructureService.CatalogView::code)
            .containsExactly("cs-books", "cs-toys");
    }


    // ------------------------------------------------------------------ writes

    @Test
    @DisplayName("a catalog can be added to a store and taken away again")
    void assigning_and_removing() {
        operations.assignToStore("cs-books", "CS-OTHER");
        assertThat(structure.catalogsForStore("CS-OTHER"))
            .extracting(CatalogStructureService.CatalogView::code).containsExactly("cs-books");

        operations.removeFromStore("cs-books", "CS-OTHER");
        assertThat(structure.catalogsForStore("CS-OTHER")).isEmpty();
    }

    @Test
    @DisplayName("assigning the same catalog twice is refused rather than duplicated")
    void assigning_twice_is_a_conflict() {
        assertThatThrownBy(() -> operations.assignToStore("cs-books", "CS-STORE"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already carries");
    }

    @Test
    @DisplayName("a catalog is appended to the end of a store's list")
    void assignment_appends() {
        operations.assignToStore("cs-orphan-x", "CS-STORE");
        assertThat(structure.catalogsForStore("CS-STORE"))
            .extracting(CatalogStructureService.CatalogView::code)
            .containsExactly("cs-books", "cs-toys", "cs-orphan-x");
    }

    @Test
    @DisplayName("a category moves to another catalog; its children stay where they are")
    void moving_a_category_leaves_its_children() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        category("cs-crime", booksCatalog, fiction);

        operations.moveCategory("cs-fiction", "cs-toys");

        // Deliberate: the taxonomy is a DAG, so dragging descendants along would
        // pull a shared child out from under a parent nobody touched.
        assertThat(structure.categoryTree("cs-toys"))
            .extracting(CategoryNodeView::code).contains("cs-fiction");
        assertThat(structure.categoryTree("cs-books"))
            .extracting(CategoryNodeView::code).contains("cs-crime");
    }

    @Test
    @DisplayName("a catalog a store still carries cannot be archived")
    void archiving_an_in_use_catalog_is_refused() {
        // Doing it silently takes merchandise off a live storefront.
        assertThatThrownBy(() -> operations.archive("cs-books"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("still carry");
    }

    @Test
    @DisplayName("the default catalog cannot be archived")
    void archiving_the_default_is_refused() {
        assertThatThrownBy(() -> operations.archive("apparel"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("default catalog cannot be archived");
    }

    @Test
    @DisplayName("making a catalog the default clears the previous one")
    void only_one_default_at_a_time() {
        operations.setDefault("cs-books");

        // A partial unique index allows exactly one, so this would fail outright
        // if the previous default were not cleared first.
        assertThat(structure.allCatalogs())
            .filteredOn(CatalogStructureService.CatalogSummary::defaultCatalog)
            .extracting(CatalogStructureService.CatalogSummary::code)
            .containsExactly("cs-books");

        operations.setDefault("apparel");
    }

    @Test
    @DisplayName("a category cannot be moved into an archived catalog")
    void moving_into_an_archived_catalog_is_refused() {
        category("cs-fiction", booksCatalog, null);
        operations.assignToStore("cs-orphan-x", "CS-OTHER");
        operations.removeFromStore("cs-orphan-x", "CS-OTHER");
        operations.archive("cs-orphan-x");

        assertThatThrownBy(() -> operations.moveCategory("cs-fiction", "cs-orphan-x"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("archived");
    }

    @Test
    @DisplayName("the platform list shows every catalog, with who carries each")
    void all_catalogs_names_its_stores() {
        var all = structure.allCatalogs();

        assertThat(all).extracting(CatalogStructureService.CatalogSummary::code)
            .contains("cs-books", "cs-toys");
        assertThat(all).filteredOn(c -> c.code().equals("cs-books"))
            .singleElement()
            .satisfies(c -> assertThat(c.storeCodes()).containsExactly("CS-STORE"));
    }

    @Test
    @DisplayName("a catalog no store carries is listed, with nobody named")
    void an_unused_catalog_still_appears() {
        jdbc.update("INSERT INTO catalog (code, name) VALUES ('cs-orphan', 'Orphan') "
            + "ON CONFLICT (code) DO NOTHING");

        // It holds merchandise nothing can sell, which is precisely why a
        // platform-wide list has to show it — no per-store view ever will.
        assertThat(structure.allCatalogs())
            .filteredOn(c -> c.code().equals("cs-orphan"))
            .singleElement()
            .satisfies(c -> assertThat(c.storeCodes()).isEmpty());
    }

    @Test
    @DisplayName("a store is not shown a catalog it does not carry")
    void catalogs_do_not_leak_between_stores() {
        // The whole reason the entity exists: an electronics store was being
        // shown every apparel product on the platform.
        assertThat(structure.catalogsForStore("CS-OTHER")).isEmpty();
    }

    @Test
    @DisplayName("a catalog counts its own categories and products, not the platform's")
    void counts_are_scoped_to_the_catalog() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        category("cs-puzzles", toysCatalog, null);
        UUID book = fixtures.product("CS-BOOK-1");
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
            book, fiction);

        var books = structure.catalogsForStore("CS-STORE").stream()
            .filter(c -> c.code().equals("cs-books")).findFirst().orElseThrow();
        assertThat(books.categoryCount()).isEqualTo(1);
        assertThat(books.productCount()).isEqualTo(1);

        var toys = structure.catalogsForStore("CS-STORE").stream()
            .filter(c -> c.code().equals("cs-toys")).findFirst().orElseThrow();
        assertThat(toys.productCount()).isZero();
    }

    @Test
    @DisplayName("a product in two categories counts once for its catalog")
    void a_product_is_counted_once() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        UUID offers  = category("cs-offers",  booksCatalog, null);
        UUID book = fixtures.product("CS-BOOK-1");
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
            book, fiction);
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
            book, offers);

        var books = structure.catalogsForStore("CS-STORE").get(0);
        assertThat(books.productCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("the tree nests children under their parent")
    void the_tree_is_assembled() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        category("cs-crime", booksCatalog, fiction);
        category("cs-scifi", booksCatalog, fiction);

        var roots = structure.categoryTree("cs-books");
        assertThat(roots).extracting(CategoryNodeView::code).containsExactly("cs-fiction");
        assertThat(roots.get(0).children()).extracting(CategoryNodeView::code)
            .containsExactlyInAnyOrder("cs-crime", "cs-scifi");
    }

    @Test
    @DisplayName("a tree drawn for one catalog does not sprout branches from another")
    void the_tree_stops_at_the_catalog_boundary() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        // Lives in Toys, but hangs under a Books category.
        category("cs-boardgames", toysCatalog, fiction);

        assertThat(structure.categoryTree("cs-books"))
            .flatExtracting(CategoryNodeView::children).isEmpty();
        // And it is a root of its own catalog rather than vanishing because its
        // parent is not in the result.
        assertThat(structure.categoryTree("cs-toys"))
            .extracting(CategoryNodeView::code).contains("cs-boardgames");
    }

    @Test
    @DisplayName("a category counts the products directly in it, not its children's")
    void product_counts_do_not_roll_up() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        UUID crime = category("cs-crime", booksCatalog, fiction);
        UUID book = fixtures.product("CS-BOOK-1");
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
            book, crime);

        var root = structure.categoryTree("cs-books").get(0);
        // Rolling the subtree up would make every ancestor claim the same book.
        assertThat(root.productCount()).isZero();
        assertThat(root.children().get(0).productCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("a category lists its products, with whether each is live in this store")
    void products_in_a_category() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        UUID live = fixtures.product("CS-LIVE");
        UUID dark = fixtures.product("CS-DARK");
        for (UUID p : new UUID[] { live, dark }) {
            jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
                p, fiction);
        }
        jdbc.update("INSERT INTO product_store (product_id, store_id, visible) VALUES (?,?,true)",
            live, storeId);

        var products = structure.productsInCategory("cs-fiction", "CS-STORE");
        assertThat(products).extracting(CatalogStructureService.CategoryProductView::code)
            .containsExactlyInAnyOrder("CS-LIVE", "CS-DARK");
        // Unpublished still appears — this is the catalog, not the storefront.
        assertThat(products).filteredOn(p -> p.code().equals("CS-DARK"))
            .allMatch(p -> !p.liveInStore());
        assertThat(products).filteredOn(p -> p.code().equals("CS-LIVE"))
            .allMatch(CatalogStructureService.CategoryProductView::liveInStore);
    }

    @Test
    @DisplayName("a product's variants are counted for the drill-down's last level")
    void variant_counts() {
        UUID fiction = category("cs-fiction", booksCatalog, null);
        UUID book = fixtures.product("CS-BOOK-1");
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?,?)",
            book, fiction);
        fixtures.variant(book, "CS-BOOK-1-HB");
        fixtures.variant(book, "CS-BOOK-1-PB");

        assertThat(structure.productsInCategory("cs-fiction", "CS-STORE").get(0).variantCount())
            .isEqualTo(2);
    }

    @Test
    @DisplayName("a category created without naming a catalog lands in the default one")
    void the_default_catalog_catches_categories_with_no_home() {
        // Every `INSERT INTO category (code)` written before catalogs existed
        // still has to work, and the row still has to belong somewhere.
        UUID id = jdbc.queryForObject(
            "INSERT INTO category (code) VALUES ('cs-orphan') RETURNING id", UUID.class);
        String catalogCode = jdbc.queryForObject("""
            SELECT cat.code FROM category c JOIN catalog cat ON cat.id = c.catalog_id
             WHERE c.id = ?
            """, String.class, id);

        assertThat(catalogCode).isEqualTo("apparel");
    }
}
