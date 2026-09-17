package com.fashion.commerce.it;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.inventory.persistence.WarehouseQueryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * §18: sourcing and availability differ by market, from one set of warehouses.
 *
 * <pre>
 *   INDIA → KOLKATA_WH, BANGALORE_WH
 *   USA   → NEW_JERSEY_WH
 * </pre>
 *
 * <p>The pairing is the point. Availability and sourcing have to agree: stock in
 * a warehouse a market does not source from is not stock the shopper can be
 * sold, and offering it produces an order that cannot be allocated.
 */
class MarketInventoryIT extends AbstractIntegrationTest {

    @Autowired InventoryService inventory;
    @Autowired WarehouseQueryRepository warehouses;
    @Autowired StockLevelRepository stock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID variantId;
    UUID kolkata;
    UUID bangalore;
    UUID newJersey;
    UUID indiaWm;
    UUID usaWm;

    @BeforeEach
    void world() {
        storeId = fixtures.store("INV-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'INV-WEB', 'Inv Web', 'inv.example.com',
                    'https://inv.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);

        UUID product = fixtures.product("INV-SHIRT");
        variantId = fixtures.variant(product, "INV-SHIRT-M");

        kolkata   = warehouse("KOLKATA_WH", 50);
        bangalore = warehouse("BANGALORE_WH", 40);
        newJersey = warehouse("NEW_JERSEY_WH", 30);

        // 10 units in each, so a wrong warehouse set shows as a wrong total.
        stockAt(kolkata, 10);
        stockAt(bangalore, 10);
        stockAt(newJersey, 10);

        indiaWm = websiteMarket("INV-IN", "IN");
        usaWm   = websiteMarket("INV-US", "US");
    }

    private UUID warehouse(String code, int priority) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, ships_orders,
                                   sourcing_enabled, active)
            VALUES (?, ?, 'DISTRIBUTION_CENTER', '19', true, true, true) RETURNING id
            """, UUID.class, code, code);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, id, priority);
        return id;
    }

    private void stockAt(UUID warehouseId, int onHand) {
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variantId, warehouseId, onHand)));
    }

    private UUID websiteMarket(String code, String country) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        return jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status)
            VALUES (?, ?, 'ACTIVE') RETURNING id
            """, UUID.class, websiteId, marketId);
    }

    private void sourcesFrom(UUID websiteMarketId, UUID warehouseId, int priority) {
        jdbc.update("""
            INSERT INTO website_market_warehouse
                   (website_market_id, warehouse_id, enabled, fulfillment_priority)
            VALUES (?, ?, true, ?)
            """, websiteMarketId, warehouseId, priority);
    }

    @Test
    @DisplayName("a market sources only from the warehouses it lists")
    void market_restricts_the_warehouse_set() {
        sourcesFrom(indiaWm, kolkata, 100);
        sourcesFrom(indiaWm, bangalore, 50);
        sourcesFrom(usaWm, newJersey, 100);

        assertThat(warehouses.sourcingCandidates(storeId, indiaWm))
            .extracting(r -> r.code())
            .containsExactly("KOLKATA_WH", "BANGALORE_WH");

        assertThat(warehouses.sourcingCandidates(storeId, usaWm))
            .extracting(r -> r.code())
            .containsExactly("NEW_JERSEY_WH");
    }

    @Test
    @DisplayName("availability counts only what the market can actually source")
    void availability_agrees_with_sourcing() {
        sourcesFrom(indiaWm, kolkata, 100);
        sourcesFrom(indiaWm, bangalore, 50);
        sourcesFrom(usaWm, newJersey, 100);

        assertThat(inventory.availableInMarket(variantId, storeId, indiaWm))
            .as("two Indian warehouses at ten units each")
            .isEqualTo(20);
        assertThat(inventory.availableInMarket(variantId, storeId, usaWm))
            .as("offering Indian stock to a US shopper produces an unallocatable order")
            .isEqualTo(10);
    }

    @Test
    @DisplayName("a market that restricts nothing inherits every store warehouse")
    void no_override_inherits() {
        assertThat(warehouses.sourcingCandidates(storeId, indiaWm))
            .extracting(r -> r.code())
            .containsExactlyInAnyOrder("KOLKATA_WH", "BANGALORE_WH", "NEW_JERSEY_WH");

        assertThat(inventory.availableInMarket(variantId, storeId, indiaWm)).isEqualTo(30);
    }

    @Test
    @DisplayName("the market's own priority decides sourcing order, not the store's")
    void market_priority_overrides_store_priority() {
        // The store prefers Kolkata (50) over Bangalore (40); this market inverts it.
        sourcesFrom(indiaWm, kolkata, 1);
        sourcesFrom(indiaWm, bangalore, 99);

        assertThat(warehouses.sourcingCandidates(storeId, indiaWm))
            .extracting(r -> r.code())
            .as("one set of warehouse records, a different order per market")
            .containsExactly("BANGALORE_WH", "KOLKATA_WH");

        assertThat(warehouses.sourcingCandidates(storeId, null))
            .extracting(r -> r.code())
            .as("the store's own order is untouched")
            .containsExactly("KOLKATA_WH", "BANGALORE_WH", "NEW_JERSEY_WH");
    }

    @Test
    @DisplayName("a disabled assignment removes a warehouse from that market only")
    void disabled_assignment_is_not_inheritance() {
        sourcesFrom(indiaWm, kolkata, 100);
        jdbc.update("""
            INSERT INTO website_market_warehouse
                   (website_market_id, warehouse_id, enabled, fulfillment_priority)
            VALUES (?, ?, false, 0)
            """, indiaWm, bangalore);

        assertThat(warehouses.sourcingCandidates(storeId, indiaWm))
            .extracting(r -> r.code())
            .as("rows present but disabled is a decision, not an absence")
            .containsExactly("KOLKATA_WH");
        assertThat(inventory.availableInMarket(variantId, storeId, indiaWm)).isEqualTo(10);
    }

    @Test
    @DisplayName("a null market behaves exactly as before markets existed")
    void null_market_is_store_wide() {
        sourcesFrom(indiaWm, kolkata, 100);

        assertThat(inventory.availableInMarket(variantId, storeId, null)).isEqualTo(30);
        assertThat(inventory.availableInStore(variantId, storeId)).isEqualTo(30);
    }

    @Test
    @DisplayName("the bulk read agrees with the single-variant read, market for market")
    void bulk_and_single_reads_agree() {
        sourcesFrom(indiaWm, kolkata, 100);
        sourcesFrom(usaWm, newJersey, 100);

        assertThat(inventory.availableInMarket(java.util.List.of(variantId), storeId, indiaWm))
            .as("one figure per variant, whichever read a page happens to use")
            .containsEntry(variantId, inventory.availableInMarket(variantId, storeId, indiaWm));

        assertThat(inventory.availableInMarket(java.util.List.of(variantId), storeId, usaWm))
            .containsEntry(variantId, 10);
    }

    @Test
    @DisplayName("a market only offers collection at warehouses it sources from")
    void collection_points_follow_the_market() {
        jdbc.update("UPDATE warehouse SET pickup_enabled = true WHERE id IN (?,?,?)",
            kolkata, bangalore, newJersey);
        sourcesFrom(indiaWm, kolkata, 100);

        assertThat(inventory.collectionPointsFor(variantId, storeId, indiaWm, null, null))
            .extracting(p -> p.code())
            .as("sending a shopper to collect from a shop the market never ships to is worse "
              + "than not offering collection at all")
            .containsExactly("KOLKATA_WH");

        assertThat(inventory.collectionPointsFor(variantId, storeId, null, null, null))
            .extracting(p -> p.code())
            .as("no market keeps every pickup point, as before markets existed")
            .hasSize(3);
    }
}
