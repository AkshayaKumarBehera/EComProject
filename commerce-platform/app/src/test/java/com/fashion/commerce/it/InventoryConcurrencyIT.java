package com.fashion.commerce.it;

import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The test that matters most in this module. Overselling the last unit is the
 * defining inventory failure, and it only appears under real concurrency against
 * a real database — a mock would happily pass a broken implementation.
 */
class InventoryConcurrencyIT extends AbstractIntegrationTest {

    @Autowired InventoryService inventory;
    @Autowired StockLevelRepository stock;
    @Autowired StockReservationRepository reservations;

    UUID variant, warehouse;

    @BeforeEach
    void setUp() {
        variant   = fixtures.variant(fixtures.product("TEE-BASIC-001"), "TEE-BASIC-001-BLK-L");
        warehouse = fixtures.warehouse("BLR-DC-01");
    }

    @Test
    @DisplayName("available = on_hand - reserved - safety_stock")
    void available_subtracts_safety_stock() {
        StockLevel l = new StockLevel(variant, warehouse, 10);
        l.setSafetyStock(2);
        stock.save(l);
        assertThat(inventory.available(variant, warehouse)).isEqualTo(8);
    }

    @Test
    @DisplayName("cannot reserve beyond availability")
    void cannot_oversell_serially() {
        stock.save(new StockLevel(variant, warehouse, 3));
        var ref = new InventoryService.ReservationRef("CART", UUID.randomUUID());

        assertThat(inventory.reserve(variant, warehouse, 3, ref, Duration.ofMinutes(15))).isTrue();
        assertThat(inventory.reserve(variant, warehouse, 1, ref, Duration.ofMinutes(15))).isFalse();
        assertThat(inventory.available(variant, warehouse)).isZero();
    }

    @Test
    @DisplayName("20 threads racing for 5 units: exactly 5 succeed, never 6")
    void does_not_oversell_under_concurrency() throws Exception {
        stock.save(new StockLevel(variant, warehouse, 5));

        int threads = 20;
        var pool = Executors.newFixedThreadPool(threads);
        var startLine = new CountDownLatch(1);
        var done = new CountDownLatch(threads);
        var succeeded = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    startLine.await();       // maximise genuine contention
                    boolean ok = inventory.reserve(variant, warehouse, 1,
                        new InventoryService.ReservationRef("CART", UUID.randomUUID()),
                        Duration.ofMinutes(15));
                    if (ok) succeeded.incrementAndGet();
                } catch (Exception ignored) {
                    // a lost optimistic race is a legitimate failure, not a test error
                } finally {
                    done.countDown();
                }
            });
        }
        startLine.countDown();
        assertThat(done.await(60, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();

        assertThat(succeeded.get())
            .as("exactly the available quantity may be reserved — never more")
            .isEqualTo(5);
        assertThat(inventory.available(variant, warehouse)).isZero();

        // THE invariant: reserved must equal the sum of active reservations
        StockLevel after = stock.findByVariantIdAndWarehouseId(variant, warehouse).orElseThrow();
        assertThat(after.getQuantityReserved())
            .isEqualTo(reservations.sumActive(after.getId()));
    }

    @Test
    @DisplayName("releasing returns stock and is idempotent")
    void release_is_idempotent() {
        stock.save(new StockLevel(variant, warehouse, 5));
        var ref = new InventoryService.ReservationRef("CART", UUID.randomUUID());
        assertThat(inventory.reserve(variant, warehouse, 2, ref, Duration.ofMinutes(15))).isTrue();
        assertThat(inventory.available(variant, warehouse)).isEqualTo(3);

        var res = reservations.findAll().getFirst();
        inventory.release(res.getId());
        assertThat(inventory.available(variant, warehouse)).isEqualTo(5);

        inventory.release(res.getId());   // second call must not double-credit
        assertThat(inventory.available(variant, warehouse)).isEqualTo(5);
    }
}
