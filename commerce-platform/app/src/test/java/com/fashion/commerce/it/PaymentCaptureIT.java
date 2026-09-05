package com.fashion.commerce.it;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.outbox.OutboxEventProcessor;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Taking the money when the parcel goes out.
 *
 * <p>Nothing called {@code capture} before this, so every prepaid order sat on
 * an authorisation forever and a refund had nothing to reverse. The properties
 * worth pinning are that dispatch captures exactly once, that a redelivered
 * event does not charge twice, and that shipping against an unauthorised payment
 * stays visible rather than being swallowed.
 */
class PaymentCaptureIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService processes;
    @Autowired PaymentService payments;
    @Autowired OutboxEventProcessor processor;
    @Autowired OutboxEventRepository outbox;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fashion.commerce.pricing.persistence.TaxRateRepository taxRates;
    @Autowired com.fashion.commerce.pricing.persistence.PriceRowRepository prices;

    UUID storeId, variant, warehouse;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");

        UUID taxClass = fixtures.taxClass("GST-APPAREL");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        tx.executeWithoutResult(s -> {
            java.time.Instant from = java.time.Instant.now()
                .minus(365, java.time.temporal.ChronoUnit.DAYS);
            taxRates.save(new com.fashion.commerce.pricing.domain.TaxRate(
                taxClass, new BigDecimal("0.1200"), BigDecimal.ZERO, from));
            prices.save(com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                variant, "INR", new BigDecimal("1500")));
        });

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name, pan) VALUES ('E','E','AAACI1195H') "
          + "RETURNING id", UUID.class);
        UUID registration = jdbc.queryForObject("""
            INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,
                                          invoice_series_prefix)
            VALUES (?, '19', 'West Bengal', '19AAACI1195H1ZS', 'WB') RETURNING id
            """, UUID.class, entity);
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand) "
                  + "VALUES (?, ?, 50)", variant, warehouse);   // no reservation needed

        jdbc.update("INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id) "
                  + "VALUES (?, 'stub', 'acct_test')", entity);
        jdbc.update("INSERT INTO store_merchant_account (store_id, merchant_account_id, priority) "
                  + "VALUES (?, (SELECT id FROM merchant_account WHERE merchant_id='acct_test'), 0)",
            storeId);
    }

    private OrderView order(String paymentMethod) {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        carts.setPaymentMethod(cart.id(), paymentMethod);
        return tx.execute(s -> placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen",
            "9800000000", "12 Park Street", null, "Kolkata", "19", "700016",
            "a@example.com", null)));
    }

    /** Runs the outbox until it is empty, the way the dispatcher would. */
    private void drainOutbox() {
        for (UUID id : List.copyOf(processor.claimDue(50))) processor.processOne(id);
    }

    private void advanceTo(UUID orderId, String... events) {
        UUID processId = jdbc.queryForObject(
            "SELECT id FROM fulfilment_process WHERE order_id = ?", UUID.class, orderId);
        for (String event : events) {
            tx.executeWithoutResult(s -> processes.signal(processId,
                new FulfilmentSignal(event, event + "-" + orderId, java.util.Map.of())));
        }
    }

    private PaymentView paymentFor(UUID orderId) {
        return payments.forOrder(orderId).orElseThrow();
    }

    // ------------------------------------------------------------------ tests

    @Test
    @DisplayName("dispatch captures the authorised payment")
    void dispatch_captures() {
        OrderView order = order("PREPAID");
        drainOutbox();   // starts the fulfilment process
        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));
        assertThat(paymentFor(order.id()).status()).isEqualTo("AUTHORIZED");

        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED", "SHIPPED");
        drainOutbox();

        assertThat(paymentFor(order.id()).status()).isEqualTo("CAPTURED");
        assertThat(paymentFor(order.id()).capturedAmount())
            .isEqualByComparingTo(order.grandTotal());
    }

    @Test
    @DisplayName("nothing is captured before the parcel leaves")
    void earlier_states_do_not_capture() {
        OrderView order = order("PREPAID");
        drainOutbox();
        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));

        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED");
        drainOutbox();

        // An authorisation is a hold, and the charge should follow the goods.
        // Capturing at order time holds real money for something that may never
        // ship — and an uncaptured authorisation expires by itself, which is the
        // safe failure of the two.
        assertThat(paymentFor(order.id()).status()).isEqualTo("AUTHORIZED");
    }

    @Test
    @DisplayName("a redelivered dispatch does not charge twice")
    void redelivery_does_not_double_charge() {
        OrderView order = order("PREPAID");
        drainOutbox();
        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));
        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED", "SHIPPED");
        drainOutbox();

        // Outbox delivery is at-least-once, so the same dispatch is seen again.
        jdbc.update("UPDATE outbox_event SET processed_at = NULL "
                  + "WHERE event_type = 'FulfilmentStateChanged'");
        drainOutbox();

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM payment_transaction_entry e
              JOIN payment_transaction t ON t.id = e.transaction_id
             WHERE t.order_id = ? AND e.entry_type = 'CAPTURE'
            """, Integer.class, order.id()))
            .as("a second capture is a second charge on a real card")
            .isEqualTo(1);

        // Recognised as already done, not merely refused. Letting capture() reject
        // it would also avoid the second charge — but the event would then fail
        // and retry every half hour forever against a perfectly healthy order,
        // and a permanently-erroring outbox row is how genuine failures get
        // ignored.
        assertThat(jdbc.queryForList("""
            SELECT last_error FROM outbox_event
             WHERE event_type = 'FulfilmentStateChanged' AND processed_at IS NULL
            """, String.class))
            .as("a redelivered dispatch is a no-op, not an error")
            .isEmpty();
    }

    @Test
    @DisplayName("a cash order ships without anything to capture")
    void cod_ships_without_capture() {
        OrderView order = order("COD");
        drainOutbox();
        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED", "SHIPPED");
        drainOutbox();

        // The courier collects at the door. No authorisation exists, and that is
        // expected rather than an error to retry.
        assertThat(payments.forOrder(order.id())).isEmpty();
        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM outbox_event
             WHERE event_type = 'FulfilmentStateChanged' AND processed_at IS NULL
            """, Integer.class)).isZero();
    }

    @Test
    @DisplayName("shipping against an unauthorised payment stays visible")
    void unauthorised_dispatch_is_not_swallowed() {
        OrderView order = order("PREPAID");
        drainOutbox();
        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));
        // The authorisation is voided, so there is nothing to capture.
        tx.executeWithoutResult(s ->
            payments.voidAuthorization(paymentFor(order.id()).transactionId()));

        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED", "SHIPPED");
        drainOutbox();

        // Left unprocessed with the reason recorded rather than logged and
        // forgotten: goods went out against a payment that will never settle,
        // and somebody has to find out.
        assertThat(jdbc.queryForList("""
            SELECT last_error FROM outbox_event
             WHERE event_type = 'FulfilmentStateChanged' AND processed_at IS NULL
            """, String.class))
            .anySatisfy(error -> assertThat(error).contains("cannot be captured"));
    }

    @Test
    @DisplayName("a captured payment is what makes a refund possible")
    void capture_enables_refund() {
        OrderView order = order("PREPAID");
        drainOutbox();
        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));

        // Before dispatch there is nothing to give back.
        UUID transactionId = paymentFor(order.id()).transactionId();
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            payments.refund(transactionId, new BigDecimal("100"))))
            .hasMessageContaining("still refundable");

        advanceTo(order.id(), "PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED", "SHIPPED");
        drainOutbox();

        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            payments.refund(transactionId, new BigDecimal("100"))));
    }
}
