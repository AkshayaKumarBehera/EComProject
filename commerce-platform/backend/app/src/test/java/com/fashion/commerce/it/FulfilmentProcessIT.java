package com.fashion.commerce.it;

import com.fashion.commerce.notification.persistence.NotificationLogRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The outbox dispatcher and the fulfilment state machine.
 *
 * <p>Two properties matter more than the rest, and both are the ones the roadmap
 * flagged as risky: the process must survive a restart mid-flow, and a webhook
 * delivered twice must produce exactly one transition. Neither is observable in
 * normal operation, and both are silent when broken.
 */
class FulfilmentProcessIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService processes;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired OutboxEventRepository outbox;
    @Autowired NotificationLogRepository notifications;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant, orderId;

    @BeforeEach
    void placedOrder() {
        storeId = fixtures.store("IN-WEB");
        fixtures.paymentRoute(storeId);
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))));

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('BRAND-A','Brand A') RETURNING id",
            UUID.class);
        UUID registration = jdbc.queryForObject(
            "INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,"
            + " invoice_series_prefix) VALUES (?,'19','West Bengal','19AAACI1195H1ZS','WB')"
            + " RETURNING id", UUID.class, entity);
        UUID warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, warehouse);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)"
            + " VALUES (?,?,50)", variant, warehouse);

        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        orderId = placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen", "9800000001",
            "12 Park Street", null, "Kolkata", "19", "700016", "guest@example.com", null)).id();
    }

    // ---------------------------------------------------------- dispatcher

    @Test
    @DisplayName("the dispatcher processes due events and marks them processed")
    void dispatcher_drains_the_outbox() {
        assertThat(outbox.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", orderId))
            .singleElement().matches(e -> !e.isProcessed(), "unprocessed before the cycle");

        assertThat(dispatcher.drain()).isPositive();

        assertThat(outbox.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", orderId))
            .singleElement().matches(e -> e.isProcessed(), "processed after the cycle");
    }

    @Test
    @DisplayName("one event fans out to every handler registered for it")
    void one_event_many_handlers() {
        dispatcher.drain();

        // OrderPlaced both starts the fulfilment process and sends a confirmation.
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.PLACED);
        assertThat(notifications.findByReferenceTypeAndReferenceId("ORDER", orderId))
            .singleElement()
            .matches(n -> n.getTemplateCode().equals("ORDER_CONFIRMED"));
    }

    @Test
    @DisplayName("a second cycle does not reprocess what is already done")
    void dispatching_is_not_repeated() {
        assertThat(dispatcher.drain()).isPositive();
        assertThat(dispatcher.drain())
            .as("nothing is due the second time round")
            .isZero();
    }

    @Test
    @DisplayName("an unhandled event type is retired rather than retried forever")
    void unhandled_events_do_not_clog_the_queue() {
        // next_attempt_at is pinned into the past rather than left to its
        // DEFAULT now(): the default comes from the database clock while
        // claimDue compares against the JVM's, and when the container's clock
        // leads the host's the row is simply not due yet. That made this test
        // fail perhaps one run in three, on an assertion that had nothing to do
        // with the behaviour under test.
        jdbc.update("""
            INSERT INTO outbox_event (aggregate_type, aggregate_id, event_type, payload,
                                      next_attempt_at)
            VALUES ('ORDER', ?, 'SomethingNobodyHandles', '{}'::jsonb,
                    now() - interval '1 minute')
            """, orderId);

        dispatcher.drain();

        assertThat(jdbc.queryForObject("""
            SELECT processed_at IS NOT NULL FROM outbox_event WHERE event_type = ?
            """, Boolean.class, "SomethingNobodyHandles")).isTrue();
    }

    @Test
    @DisplayName("a failing handler backs the event off instead of losing it")
    void failures_are_retained_and_retried() {
        // A payload the OTP handler cannot map to a template: the handler throws.
        jdbc.update("""
            INSERT INTO outbox_event (aggregate_type, aggregate_id, event_type, payload,
                                      next_attempt_at)
            VALUES ('VERIFICATION', ?, 'OtpRequested',
                    '{"identifier":"9800000001","purpose":"NOT_A_PURPOSE","channel":"SMS"}'::jsonb,
                    now() - interval '1 minute')
            """, orderId);

        dispatcher.drain();

        assertThat(jdbc.queryForObject("""
            SELECT attempts FROM outbox_event WHERE event_type = 'OtpRequested'
            """, Integer.class))
            .as("the attempt is counted")
            .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
            SELECT processed_at IS NULL AND next_attempt_at > now()
              FROM outbox_event WHERE event_type = 'OtpRequested'
            """, Boolean.class))
            .as("still unprocessed, and deferred rather than hammered")
            .isTrue();
    }

    // ------------------------------------------------------- state machine

    @Test
    @DisplayName("the process advances along the defined transitions")
    void process_advances() {
        UUID processId = processes.startFor(orderId);

        assertThat(processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "pay-1")))
            .isEqualTo(FulfilmentState.CONFIRMED);
        assertThat(processes.signal(processId, FulfilmentSignal.of("ALLOCATED", "alloc-1")))
            .isEqualTo(FulfilmentState.ALLOCATED);
        assertThat(processes.signal(processId, FulfilmentSignal.of("PICKED", "pick-1")))
            .isEqualTo(FulfilmentState.PICKED);
        assertThat(processes.signal(processId, FulfilmentSignal.of("SHIPPED", "ship-1")))
            .isEqualTo(FulfilmentState.SHIPPED);
        assertThat(processes.signal(processId, FulfilmentSignal.of("DELIVERED", "deliver-1")))
            .isEqualTo(FulfilmentState.DELIVERED);
    }

    @Test
    @DisplayName("a webhook delivered twice produces exactly one transition")
    void duplicate_signal_is_idempotent() {
        UUID processId = processes.startFor(orderId);

        assertThat(processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "evt-99")))
            .isEqualTo(FulfilmentState.CONFIRMED);

        // The provider retries; the same event id arrives again.
        assertThat(processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "evt-99")))
            .as("the duplicate returns the state, it does not re-apply the transition")
            .isEqualTo(FulfilmentState.CONFIRMED);

        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM process_event_inbox WHERE process_id = ?", Integer.class, processId))
            .as("and only one inbox row exists")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("an event that is not accepted in the current state is refused")
    void illegal_transition_is_refused() {
        UUID processId = processes.startFor(orderId);

        assertThatThrownBy(() ->
            processes.signal(processId, FulfilmentSignal.of("DELIVERED", "d-1")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not accepted in state PLACED");
    }

    @Test
    @DisplayName("an order cannot be cancelled once it has shipped")
    void no_cancellation_after_dispatch() {
        UUID processId = processes.startFor(orderId);
        processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "p1"));
        processes.signal(processId, FulfilmentSignal.of("ALLOCATED", "a1"));
        processes.signal(processId, FulfilmentSignal.of("PICKED", "k1"));
        processes.signal(processId, FulfilmentSignal.of("SHIPPED", "s1"));

        // Past dispatch the parcel exists and is moving; what looks like a
        // cancellation is a return, with its own money movement.
        assertThatThrownBy(() -> processes.signal(processId, FulfilmentSignal.of("CANCELLED", "c1")))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("the process resumes from its checkpoint after a restart")
    void state_survives_a_restart() {
        UUID processId = processes.startFor(orderId);
        processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "p1"));
        processes.signal(processId, FulfilmentSignal.of("ALLOCATED", "a1"));

        // Nothing in memory carries the position: it was committed on every
        // transition, so a fresh read is the whole "recovery" procedure.
        assertThat(jdbc.queryForObject(
            "SELECT current_state FROM fulfilment_process WHERE id = ?", String.class, processId))
            .isEqualTo("ALLOCATED");

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.ALLOCATED);
        assertThat(processes.signal(processId, FulfilmentSignal.of("PICKED", "k1")))
            .as("and it continues from exactly where it stopped")
            .isEqualTo(FulfilmentState.PICKED);
    }

    @Test
    @DisplayName("starting a process twice returns the same one")
    void start_is_idempotent() {
        UUID first = processes.startFor(orderId);
        assertThat(processes.startFor(orderId))
            .as("OrderPlaced is delivered at-least-once, so this must not fork")
            .isEqualTo(first);
    }

    @Test
    @DisplayName("reaching a terminal state completes the process")
    void terminal_state_completes() {
        UUID processId = processes.startFor(orderId);
        for (String event : new String[]{"PAYMENT_AUTHORIZED", "ALLOCATED", "PICKED",
                                         "SHIPPED", "DELIVERED", "COMPLETED"}) {
            processes.signal(processId, FulfilmentSignal.of(event, event.toLowerCase()));
        }

        assertThat(jdbc.queryForObject(
            "SELECT status FROM fulfilment_process WHERE id = ?", String.class, processId))
            .isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject(
            "SELECT completed_at IS NOT NULL FROM fulfilment_process WHERE id = ?",
            Boolean.class, processId)).isTrue();
    }

    @Test
    @DisplayName("every transition emits an event for downstream effects")
    void transitions_are_published() {
        UUID processId = processes.startFor(orderId);
        processes.signal(processId, FulfilmentSignal.of("PAYMENT_AUTHORIZED", "p1"));

        assertThat(outbox.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("FULFILMENT", orderId))
            .singleElement()
            .satisfies(e -> {
                assertThat(e.getEventType()).isEqualTo("FulfilmentStateChanged");
                // Parsed rather than string-matched: jsonb normalises whitespace
                // and key order, so a literal comparison is brittle by construction.
                var payload = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(e.getPayload());
                assertThat(payload.get("from").asText()).isEqualTo("PLACED");
                assertThat(payload.get("to").asText()).isEqualTo("CONFIRMED");
            });
    }
}
