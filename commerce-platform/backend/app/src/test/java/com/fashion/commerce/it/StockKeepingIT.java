package com.fashion.commerce.it;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Moving stock, as opposed to reserving it.
 *
 * <p>Reservations were the only write path inventory had, which meant there was
 * no way to record a delivery arriving or a stock count finding fewer units than
 * expected — and nothing announced either to anything holding a projection.
 */
class StockKeepingIT extends AbstractIntegrationTest {

    @Autowired InventoryService inventory;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.context.ApplicationContext context;

    UUID storeId, product, small, warehouse;

    @BeforeEach
    void stockroom() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        small = fixtures.variant(product, "KURTA-001-S");
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('TEST-DC', 'Test DC', 'DISTRIBUTION_CENTER', 'West Bengal', '19', 'IN',
                    true, true, true)
            ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name
            RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?, ?)
            ON CONFLICT DO NOTHING
            """, storeId, warehouse);
    }

    private int onHand() {
        return jdbc.queryForObject(
            "SELECT quantity_on_hand FROM stock_level WHERE variant_id = ?", Integer.class, small);
    }

    // ------------------------------------------------- reservation release

    private int reservedQty() {
        return jdbc.queryForObject(
            "SELECT quantity_reserved FROM stock_level WHERE variant_id = ?", Integer.class, small);
    }

    private List<String> reservationStatuses() {
        return jdbc.queryForList(
            "SELECT status FROM stock_reservation ORDER BY created_at", String.class);
    }

    /**
     * The sweeper is a package-private scheduled component, so it is reached by
     * bean name rather than by type. Worth the reflection: the bug this guards
     * was invisible from outside — the stock came back, so nothing looked wrong
     * until the same row was swept again.
     */
    private void sweep() throws Exception {
        Object sweeper = context.getBean("reservationSweeper");
        var method = sweeper.getClass().getDeclaredMethod("sweep");
        method.setAccessible(true);
        method.invoke(sweeper);
    }

    @Test
    @DisplayName("the TTL sweeper expires a reservation once, and never releases the same one twice")
    void sweeper_releases_each_reservation_once() throws Exception {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 5,
            new InventoryService.ReservationRef("ORDER", UUID.randomUUID()), Duration.ofMinutes(15)));
        // Backdated rather than waited out.
        jdbc.update("UPDATE stock_reservation SET expires_at = now() - interval '1 minute'");

        sweep();

        assertThat(reservedQty()).isZero();
        assertThat(reservationStatuses()).containsExactly("EXPIRED");

        // A live reservation taken afterwards must survive the next sweep. Until
        // the status change was made durable, findExpired — which selects on
        // status = 'HELD' — matched the swept row forever and released its five
        // units again on every run, eating into whatever was legitimately held.
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 6,
            new InventoryService.ReservationRef("ORDER", UUID.randomUUID()), Duration.ofMinutes(15)));

        sweep();

        assertThat(reservedQty()).isEqualTo(6);
    }

    @Test
    @DisplayName("releasing by reference releases every line held against it, not just the first")
    void release_all_for_releases_every_line() {
        UUID orderRef = UUID.randomUUID();
        UUID large = fixtures.variant(product, "KURTA-001-L");
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.receive(large, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 5,
            new InventoryService.ReservationRef("ORDER", orderRef), Duration.ofMinutes(15)));
        tx.executeWithoutResult(s -> inventory.reserve(large, warehouse, 4,
            new InventoryService.ReservationRef("ORDER", orderRef), Duration.ofMinutes(15)));

        tx.executeWithoutResult(s -> inventory.releaseAllFor("ORDER", orderRef));

        // Both, not just the first: the bulk stock update detaches the whole
        // list it is looping over, so every line after the first used to lose
        // its status change.
        assertThat(reservationStatuses()).containsExactly("RELEASED", "RELEASED");
        assertThat(reservedQty()).isZero();
        assertThat(jdbc.queryForObject(
            "SELECT quantity_reserved FROM stock_level WHERE variant_id = ?", Integer.class, large))
            .isZero();
    }

    private List<String> stockEvents() {
        return jdbc.queryForList("""
            SELECT payload ->> 'reasons' FROM outbox_event
             WHERE event_type = 'StockChanged' ORDER BY created_at
            """, String.class);
    }

    // -------------------------------------------------------------- receiving

    @Test
    @DisplayName("the first receipt creates the stock row")
    void first_receipt_creates_the_row() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 12));

        // Never stocked here is a different thing from out of stock, so the row
        // comes into existence when the first delivery does.
        assertThat(onHand()).isEqualTo(12);
        assertThat(inventory.available(small, warehouse)).isEqualTo(12);
    }

    @Test
    @DisplayName("receipts add up rather than replace")
    void receipts_accumulate() {
        tx.executeWithoutResult(s -> {
            inventory.receive(small, warehouse, 10);
            inventory.receive(small, warehouse, 5);
        });

        // Two deliveries landing together must sum. Setting a total instead
        // makes the second silently discard the first.
        assertThat(onHand()).isEqualTo(15);
    }

    @Test
    @DisplayName("a receipt of nothing is refused")
    void empty_receipt_is_refused() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            inventory.receive(small, warehouse, 0)))
            .isInstanceOf(BusinessException.class);
    }

    // --------------------------------------------------------------- counting

    @Test
    @DisplayName("a stock count sets on-hand to what was actually found")
    void count_is_absolute() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.adjust(small, warehouse, 17, "shrinkage"));

        // Absolute, not a delta: a count is an assertion about reality.
        assertThat(onHand()).isEqualTo(17);
    }

    @Test
    @DisplayName("a count does not un-promise stock already reserved")
    void count_leaves_reservations_alone() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 5,
            new InventoryService.ReservationRef("ORDER", UUID.randomUUID()), Duration.ofMinutes(15)));

        tx.executeWithoutResult(s -> inventory.adjust(small, warehouse, 10, "count"));

        // Those five units are promised to an order that exists; a miscount on a
        // shelf does not release them.
        assertThat(jdbc.queryForObject(
            "SELECT quantity_reserved FROM stock_level WHERE variant_id = ?", Integer.class, small))
            .isEqualTo(5);
        assertThat(inventory.available(small, warehouse)).isEqualTo(5);
    }

    @Test
    @DisplayName("counting fewer units than are reserved reports honestly, not zero")
    void oversold_is_visible() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 20));
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 8,
            new InventoryService.ReservationRef("ORDER", UUID.randomUUID()), Duration.ofMinutes(15)));
        tx.executeWithoutResult(s -> inventory.adjust(small, warehouse, 3, "count"));

        // More has been sold than the count found. available() says so rather
        // than clamping, because somebody has to hear about it.
        assertThat(inventory.available(small, warehouse)).isEqualTo(-5);
        assertThat(inventory.availableInStore(small, storeId))
            .as("the storefront still shows zero, not a negative")
            .isZero();
    }

    @Test
    @DisplayName("a negative count is refused")
    void negative_count_is_refused() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 5));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            inventory.adjust(small, warehouse, -1, "typo")))
            .isInstanceOf(BusinessException.class);
    }

    // ----------------------------------------------------------- safety stock

    @Test
    @DisplayName("safety stock is withheld from online availability")
    void safety_stock_is_withheld() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 10));
        tx.executeWithoutResult(s -> inventory.setSafetyStock(small, warehouse, 4));

        assertThat(inventory.available(small, warehouse)).isEqualTo(6);
        assertThat(onHand()).as("the units are still physically there").isEqualTo(10);
    }

    // --------------------------------------------------------- announcements

    @Test
    @DisplayName("durable stock movements announce the product")
    void movements_announce() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 10));
        tx.executeWithoutResult(s -> inventory.adjust(small, warehouse, 8, "count"));
        tx.executeWithoutResult(s -> inventory.setSafetyStock(small, warehouse, 2));

        assertThat(stockEvents()).containsExactly("received", "counted", "safety-stock");
        assertThat(jdbc.queryForObject("""
            SELECT aggregate_id FROM outbox_event WHERE event_type = 'StockChanged' LIMIT 1
            """, UUID.class)).isEqualTo(product);
    }

    @Test
    @DisplayName("reserving and releasing announce nothing")
    void reservations_are_silent() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 10));
        tx.executeWithoutResult(s -> inventory.reserve(small, warehouse, 2,
            new InventoryService.ReservationRef("ORDER", UUID.randomUUID()), Duration.ofMinutes(15)));

        // Every checkout reserves and every abandoned one releases. Announcing
        // those would put an event on the outbox per cart and reindex the whole
        // catalogue on a busy afternoon.
        assertThat(stockEvents()).containsExactly("received");
    }

    @Test
    @DisplayName("a count that changes nothing announces nothing")
    void no_op_count_is_silent() {
        tx.executeWithoutResult(s -> inventory.receive(small, warehouse, 10));
        tx.executeWithoutResult(s -> inventory.adjust(small, warehouse, 10, "count"));

        // A nightly count of an unchanged warehouse would otherwise reindex every
        // product in it.
        assertThat(stockEvents()).containsExactly("received");
    }

    @Test
    @DisplayName("one delivery of many SKUs announces each product once")
    void bulk_receipt_coalesces() {
        UUID large = fixtures.variant(product, "KURTA-001-XXL");

        tx.executeWithoutResult(s -> {
            inventory.receive(small, warehouse, 10);
            inventory.receive(large, warehouse, 10);
        });

        // Two SKUs of one style, one product to reindex.
        assertThat(stockEvents()).containsExactly("received");
    }

    @Test
    @DisplayName("a rejected movement announces nothing and moves nothing")
    void rejected_movement_leaves_no_trace() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            inventory.receive(small, warehouse, -5)))
            .isInstanceOf(BusinessException.class);

        assertThat(stockEvents()).isEmpty();
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM stock_level WHERE variant_id = ?", Integer.class, small)).isZero();
    }
}
