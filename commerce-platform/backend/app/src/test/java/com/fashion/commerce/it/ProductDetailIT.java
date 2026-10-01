package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.AttributeService;
import com.fashion.commerce.catalog.api.AttributeValue;
import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantOption;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * What a product page needs beyond price and pictures: the sizes a customer can
 * pick, and whether each can actually be bought.
 */
class ProductDetailIT extends AbstractIntegrationTest {

    @Autowired ProductQueryService products;
    @Autowired AttributeService attributes;
    @Autowired CatalogNavigationService navigation;
    @Autowired com.fashion.commerce.catalog.api.CategoryService categories;
    @Autowired InventoryService inventory;
    @Autowired StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.catalog.api.ProductPublishingService publishing;

    UUID storeId, product, small, medium, kolkata, bhubaneswar;

    @BeforeEach
    void style() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        small  = fixtures.variant(product, "KURTA-001-S");
        medium = fixtures.variant(product, "KURTA-001-M");

        jdbc.update("INSERT INTO variant_axis (code, position) VALUES ('size', 20)"
                  + " ON CONFLICT (code) DO NOTHING");
        axisValue("size", "S", 10); axisValue("size", "M", 20);
        link(small, "size", "S"); link(medium, "size", "M");

        kolkata     = warehouse("KOL-DC");
        bhubaneswar = warehouse("BBS-DC");

        // Published to the store, because a breadcrumb is a walk through that
        // store's navigation and navigation lists only what the store sells.
        // Unpublished, this product's categories are not in the tree and the
        // trail comes back empty.
        tx.executeWithoutResult(s -> publishing.publish("KURTA-001", "IN-WEB"));
    }

    private void axisValue(String axis, String value, int position) {
        jdbc.update("""
            INSERT INTO variant_axis_value (axis_id, code, position)
            SELECT id, ?, ? FROM variant_axis WHERE code = ?
            ON CONFLICT (axis_id, code) DO NOTHING
            """, value, position, axis);
    }

    private void link(UUID variantId, String axis, String value) {
        jdbc.update("""
            INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
            SELECT ?, va.id, vav.id FROM variant_axis va
              JOIN variant_axis_value vav ON vav.axis_id = va.id AND vav.code = ?
             WHERE va.code = ?
            """, variantId, value, axis);
    }

    private UUID warehouse(String code) {
        UUID id = fixtures.warehouse(code);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, id);
        return id;
    }

    @Test
    @DisplayName("variants carry their axis values, so a size picker can be rendered")
    void variants_expose_their_axes() {
        assertThat(products.variantsOf("KURTA-001"))
            .extracting(v -> v.axis("size"))
            .containsExactlyInAnyOrder("S", "M");
    }

    @Test
    @DisplayName("a variant with no axis values still appears rather than vanishing")
    void axisless_variants_survive() {
        fixtures.variant(product, "KURTA-001-FREE");

        // A free-size saree has no size axis at all. An inner join would have
        // dropped it and left the product unbuyable.
        assertThat(products.variantsOf("KURTA-001"))
            .extracting(VariantOption::sku)
            .contains("KURTA-001-FREE");
    }

    @Test
    @DisplayName("availability sums across every location the store sources from")
    void availability_is_store_wide() {
        tx.executeWithoutResult(s -> {
            stock.save(new StockLevel(medium, kolkata, 3));
            stock.save(new StockLevel(medium, bhubaneswar, 4));
        });

        // A customer asks whether a size can be bought, not from which warehouse.
        assertThat(inventory.availableInStore(medium, storeId)).isEqualTo(7);
    }

    @Test
    @DisplayName("safety stock is withheld from what the page offers")
    void safety_stock_is_subtracted() {
        tx.executeWithoutResult(s -> {
            StockLevel level = new StockLevel(medium, kolkata, 10);
            level.setSafetyStock(4);
            stock.save(level);
        });

        assertThat(inventory.availableInStore(medium, storeId)).isEqualTo(6);
    }

    @Test
    @DisplayName("an over-reserved location cannot subtract from a healthy one")
    void negative_locations_are_clamped() {
        tx.executeWithoutResult(s -> {
            StockLevel thin = new StockLevel(medium, kolkata, 1);
            thin.setSafetyStock(5);            // notionally -4 available
            stock.save(thin);
            stock.save(new StockLevel(medium, bhubaneswar, 6));
        });

        assertThat(inventory.availableInStore(medium, storeId))
            .as("clamping each location at zero keeps one bad row from hiding real stock")
            .isEqualTo(6);
    }

    @Test
    @DisplayName("a size stocked nowhere reads as zero, not as an error")
    void unstocked_variant_is_zero() {
        assertThat(inventory.availableInStore(small, storeId)).isZero();
    }

    @Test
    @DisplayName("stock in a warehouse this store cannot source from does not count")
    void other_stores_stock_is_excluded() {
        UUID otherWarehouse = fixtures.warehouse("DEL-DC");   // deliberately unlinked
        tx.executeWithoutResult(s -> stock.save(new StockLevel(medium, otherWarehouse, 50)));

        assertThat(inventory.availableInStore(medium, storeId))
            .as("a store must not offer stock it has no route to")
            .isZero();
    }

    // ------------------------------------------------------ copy & breadcrumb

    /** Copy lives on product_translation, which the product fixture does not create. */
    private void copy(String locale, String name, String summary, String description) {
        jdbc.update("""
            INSERT INTO product_translation (product_id, locale, name, summary, description)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (product_id, locale)
            DO UPDATE SET name = EXCLUDED.name, summary = EXCLUDED.summary,
                          description = EXCLUDED.description
            """, product, locale, name, summary, description);
    }

    @Test
    @DisplayName("the page carries its summary and description, not just a name")
    void copy_reaches_the_page() {
        copy("en-IN", "Chikankari kurta", "Hand-embroidered on cotton.",
             "Chikankari is shadow work.");

        var found = products.copyFor("KURTA-001", "en-IN").orElseThrow();

        assertThat(found.name()).isEqualTo("Chikankari kurta");
        assertThat(found.summary()).isEqualTo("Hand-embroidered on cotton.");
        assertThat(found.description()).isEqualTo("Chikankari is shadow work.");
    }

    @Test
    @DisplayName("a translated name survives an untranslated description")
    void copy_falls_back_per_column() {
        copy("en-IN", "Chikankari kurta", "The default summary.", "The default description.");
        // Locales are a constrained table, not free text — a translation for a
        // locale the platform does not offer is rejected at the FK.
        jdbc.update("INSERT INTO locale (code, name, active) VALUES ('hi-IN', 'Hindi', true) "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name) VALUES (?, ?, ?)",
            product, "hi-IN", "\u091a\u093f\u0915\u0928\u0915\u093e\u0930\u0940 \u0915\u0941\u0930\u094d\u0924\u093e");

        var found = products.copyFor("KURTA-001", "hi-IN").orElseThrow();

        // Falling back row-wise would throw away the translated name to recover
        // the description. Per column, the customer gets both.
        assertThat(found.name()).isEqualTo("\u091a\u093f\u0915\u0928\u0915\u093e\u0930\u0940 \u0915\u0941\u0930\u094d\u0924\u093e");
        assertThat(found.description()).isEqualTo("The default description.");
    }

    @Test
    @DisplayName("a product with no copy still loads, named by its code")
    void missing_copy_is_not_an_error() {
        var found = products.copyFor("KURTA-001", "en-IN").orElseThrow();

        // A merchandising gap, not a failure: it has a price and can be bought.
        assertThat(found.name()).isEqualTo("KURTA-001");
        assertThat(found.summary()).isNull();
        assertThat(found.description()).isNull();
    }

    @Test
    @DisplayName("the breadcrumb follows the product's primary category")
    void breadcrumb_uses_the_primary_category() {
        categories.create("women");
        categories.create("kurtas");
        categories.create("festive");
        categories.addParent("kurtas", "women");
        categories.addParent("festive", "women");

        // Pinned to both, kurtas at the lower position. A festive kurta genuinely
        // belongs in each, so one has to win — and it must be the one a
        // merchandiser ordered, not whichever row came back first.
        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 20 FROM category WHERE code = 'festive'", product);
        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 10 FROM category WHERE code = 'kurtas'", product);

        var trail = navigation.breadcrumbForProduct("KURTA-001", storeId, "en-IN");

        assertThat(trail).isNotEmpty();
        assertThat(trail.getLast().code()).isEqualTo("kurtas");
    }

    @Test
    @DisplayName("a cross-cutting collection never wins the breadcrumb from a type category")
    void breadcrumb_prefers_the_unambiguous_trail() {
        categories.create("women");        categories.create("men");
        categories.create("collections");  categories.create("sarees");
        categories.create("festive");
        categories.addParent("collections", "women");
        categories.addParent("sarees", "women");
        // Festive genuinely hangs under both departments — that is the DAG working.
        categories.addParent("festive", "collections");
        categories.addParent("festive", "men");

        // Both pinned at the same position, so the merchandiser has expressed no
        // preference and the tiebreak has to do something sensible.
        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 0 FROM category WHERE code = 'festive'", product);
        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 0 FROM category WHERE code = 'sarees'", product);

        var trail = navigation.breadcrumbForProduct("KURTA-001", storeId, "en-IN");

        // Alphabetically 'festive' beats 'sarees', which put a saree under
        // "Men > Collections > Festive Edit". The single-parent category is the
        // only one with a trail that is not arbitrary.
        assertThat(trail.getLast().code()).isEqualTo("sarees");
        assertThat(trail).extracting("code").doesNotContain("men");
    }

    @Test
    @DisplayName("a merchandiser's position still outranks the tiebreak")
    void breadcrumb_respects_an_explicit_position() {
        categories.create("women");  categories.create("collections");
        categories.create("sarees"); categories.create("festive");
        categories.addParent("collections", "women");
        categories.addParent("sarees", "women");
        categories.addParent("festive", "collections");

        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 0 FROM category WHERE code = 'festive'", product);
        jdbc.update("INSERT INTO product_category (product_id, category_id, position) "
                  + "SELECT ?, id, 10 FROM category WHERE code = 'sarees'", product);

        assertThat(navigation.breadcrumbForProduct("KURTA-001", storeId, "en-IN").getLast().code())
            .as("position is the field merchandising controls, so it wins")
            .isEqualTo("festive");
    }

    @Test
    @DisplayName("a product pinned to no category has an empty trail, not an error")
    void breadcrumb_tolerates_an_orphan() {
        assertThat(navigation.breadcrumbForProduct("KURTA-001", storeId, "en-IN")).isEmpty();
    }

    // ------------------------------------------------------------- attributes

    @Test
    @DisplayName("attributes are labelled for reading and coded for filtering")
    void attributes_carry_both_code_and_label() {
        UUID craft = fixtures.attribute("craft_work", "ENUM", false, "chikankari", "gota");
        jdbc.update("INSERT INTO attribute_definition_translation (attribute_id, locale, name) "
                  + "VALUES (?, 'en-IN', 'Craft')", craft);
        jdbc.update("""
            INSERT INTO attribute_option_translation (option_id, locale, label)
            SELECT id, 'en-IN', 'Chikankari' FROM attribute_option
             WHERE attribute_id = ? AND code = 'chikankari'
            """, craft);
        tx.executeWithoutResult(s ->
            attributes.setValue("KURTA-001", "craft_work", AttributeValue.option("chikankari")));

        var attribute = attributes.valuesFor("KURTA-001", "en-IN").stream()
            .filter(a -> a.code().equals("craft_work")).findFirst().orElseThrow();

        // The code is what a facet URL is built from and must stay stable; the
        // label is what a customer reads and is free to be re-translated.
        assertThat(attribute.code()).isEqualTo("craft_work");
        assertThat(attribute.name()).isEqualTo("Craft");
        assertThat(attribute.values()).containsExactly("Chikankari");
    }

    @Test
    @DisplayName("an untranslated attribute shows its code rather than a blank row")
    void missing_label_falls_back_to_the_code() {
        fixtures.attribute("fabric", "ENUM", false, "cotton");
        tx.executeWithoutResult(s ->
            attributes.setValue("KURTA-001", "fabric", AttributeValue.option("cotton")));

        var attribute = attributes.valuesFor("KURTA-001", "en-IN").stream()
            .filter(a -> a.code().equals("fabric")).findFirst().orElseThrow();

        // Ugly, obvious and fixable by a merchandiser — better than a blank cell
        // in a spec table the customer is relying on.
        assertThat(attribute.name()).isEqualTo("fabric");
        assertThat(attribute.values()).containsExactly("cotton");
    }
}
