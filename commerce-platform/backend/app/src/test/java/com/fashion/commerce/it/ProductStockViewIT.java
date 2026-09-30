package com.fashion.commerce.it;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.InventoryService.ProductStockLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One product's stock across every warehouse holding it.
 *
 * <p>The screen that edits a product had no way to ask this: stock could only be
 * read one variant at a time, so a style in five sizes and three colours meant
 * fifteen requests to answer "is this sellable".
 */
class ProductStockViewIT extends AbstractIntegrationTest {

    @Autowired InventoryService inventory;
    @Autowired JdbcTemplate jdbc;

    UUID product, small, large, kolkata, bengaluru;

    @BeforeEach
    void stockroom() {
        product = fixtures.product("PSV-KURTA");
        small = fixtures.variant(product, "PSV-KURTA-S");
        large = fixtures.variant(product, "PSV-KURTA-L");
        kolkata = warehouse("PSV-KOL", "Kolkata DC", true);
        bengaluru = warehouse("PSV-BLR", "Bengaluru DC", true);
    }

    private UUID warehouse(String code, String name, boolean active) {
        return jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                                   ships_orders, sourcing_enabled, active)
            VALUES (?, ?, 'DISTRIBUTION_CENTER', 'West Bengal', '19', 'IN', true, true, ?)
            ON CONFLICT (code) DO UPDATE SET active = EXCLUDED.active
            RETURNING id
            """, UUID.class, code, name, active);
    }

    private void stock(UUID variant, UUID warehouse, int onHand, int reserved, int safety) {
        jdbc.update("""
            INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand,
                                     quantity_reserved, safety_stock)
            VALUES (?,?,?,?,?)
            ON CONFLICT (variant_id, warehouse_id) DO UPDATE
               SET quantity_on_hand = EXCLUDED.quantity_on_hand,
                   quantity_reserved = EXCLUDED.quantity_reserved,
                   safety_stock = EXCLUDED.safety_stock
            """, variant, warehouse, onHand, reserved, safety);
    }

    @Test
    @DisplayName("every variant in every warehouse, in one call")
    void the_whole_grid() {
        stock(small, kolkata, 10, 0, 0);
        stock(small, bengaluru, 5, 0, 0);
        stock(large, kolkata, 3, 0, 0);

        assertThat(inventory.levelsForProduct("PSV-KURTA"))
            .extracting(l -> l.sku() + "@" + l.warehouseCode())
            .containsExactly("PSV-KURTA-L@PSV-KOL", "PSV-KURTA-S@PSV-BLR", "PSV-KURTA-S@PSV-KOL");
    }

    @Test
    @DisplayName("available is on hand minus reserved minus safety stock")
    void availability_matches_the_domain() {
        stock(small, kolkata, 20, 5, 3);

        ProductStockLevel level = inventory.levelsForProduct("PSV-KURTA").get(0);
        assertThat(level.quantityOnHand()).isEqualTo(20);
        assertThat(level.quantityReserved()).isEqualTo(5);
        assertThat(level.safetyStock()).isEqualTo(3);
        assertThat(level.quantityAvailable()).isEqualTo(12);
    }

    @Test
    @DisplayName("a negative available figure is reported, not clamped")
    void oversold_is_visible() {
        // More has been sold than a stock count found. Sourcing clamps this at
        // zero when deciding what can be sold; a screen showing the discrepancy
        // must not, or the thing needing attention is the thing hidden.
        stock(small, kolkata, 2, 5, 0);

        assertThat(inventory.levelsForProduct("PSV-KURTA").get(0).quantityAvailable())
            .isEqualTo(-3);
    }

    @Test
    @DisplayName("stock in a switched-off warehouse is shown, and marked")
    void an_inactive_warehouse_still_reports() {
        UUID closed = warehouse("PSV-OLD", "Closed DC", false);
        stock(small, closed, 40, 0, 0);

        // "We have none" and "we have 40 in a warehouse that is switched off"
        // are different problems with different answers.
        assertThat(inventory.levelsForProduct("PSV-KURTA"))
            .singleElement()
            .satisfies(level -> {
                assertThat(level.quantityOnHand()).isEqualTo(40);
                assertThat(level.warehouseActive()).isFalse();
            });
    }

    @Test
    @DisplayName("a product with no stock anywhere comes back empty, not missing")
    void no_stock_is_an_empty_list() {
        assertThat(inventory.levelsForProduct("PSV-KURTA")).isEmpty();
    }

    @Test
    @DisplayName("another product's stock is not counted")
    void stock_does_not_leak_between_products() {
        UUID other = fixtures.product("PSV-SAREE");
        stock(fixtures.variant(other, "PSV-SAREE-1"), kolkata, 99, 0, 0);
        stock(small, kolkata, 4, 0, 0);

        assertThat(inventory.levelsForProduct("PSV-KURTA"))
            .singleElement()
            .satisfies(level -> assertThat(level.quantityOnHand()).isEqualTo(4));
    }
}
