package com.fashion.commerce.it;

import com.fashion.commerce.shared.outbox.OutboxWriter;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-2 parity: "an event is durable exactly when the change that caused it is".
 *
 * <p>The whole reason the outbox exists is that it cannot drift from the business
 * data, so the tests that matter are the ones about atomicity rather than the
 * ones about dispatch.
 */
class OutboxIT extends AbstractIntegrationTest {

    @Autowired OutboxWriter outbox;
    @Autowired OutboxEventRepository events;
    @Autowired TransactionTemplate tx;

    UUID orderId;

    @BeforeEach
    void ids() {
        orderId = UUID.randomUUID();
    }

    @Test
    @DisplayName("a published event is persisted with its payload")
    void publishes() {
        tx.executeWithoutResult(s ->
            outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("total", "1299.00")));

        var stored = events.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", orderId);
        assertThat(stored).singleElement().satisfies(e -> {
            assertThat(e.getEventType()).isEqualTo("OrderPlaced");
            assertThat(e.getPayload()).contains("1299.00");
            assertThat(e.isProcessed()).isFalse();
            assertThat(e.getAttempts()).isZero();
        });
    }

    @Test
    @DisplayName("a rolled-back transaction leaves no event behind")
    void rollback_discards_the_event() {
        // THE invariant. If this ever fails, consumers act on changes that were
        // never committed — the exact failure a broker-based dual write produces.
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
            outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("total", "1299.00"));
            throw new IllegalStateException("business rule failed after publishing");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(events.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", orderId))
            .as("the event must not survive the transaction that produced it")
            .isEmpty();
    }

    @Test
    @DisplayName("publishing outside a transaction is rejected, not silently allowed")
    void publishing_without_a_transaction_fails() {
        assertThatThrownBy(() ->
            outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("total", "1")))
            .as("Propagation.MANDATORY makes the mistake loud at the call site")
            .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    }

    @Test
    @DisplayName("due events are claimed oldest-first; future retries are not claimed")
    void claims_only_due_events() {
        tx.executeWithoutResult(s -> {
            outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("n", 1));
            outbox.publish("ORDER", orderId, "OrderConfirmed", Map.of("n", 2));
        });

        var due = tx.execute(s -> events.claimDue(Instant.now(), Limit.of(10)));
        assertThat(due).extracting(OutboxEvent::getEventType)
            .containsExactly("OrderPlaced", "OrderConfirmed");

        // a failure pushes the event into the future, so it stops being claimable
        tx.executeWithoutResult(s -> {
            var first = events.claimDue(Instant.now(), Limit.of(1)).getFirst();
            first.markFailed("connection refused");
            events.save(first);
        });

        List<OutboxEvent> stillDue = tx.execute(s -> events.claimDue(Instant.now(), Limit.of(10)));
        assertThat(stillDue)
            .as("the backed-off event is no longer due")
            .extracting(OutboxEvent::getEventType)
            .containsExactly("OrderConfirmed");
    }

    @Test
    @DisplayName("a processed event is never claimed again")
    void processed_events_are_not_reclaimed() {
        tx.executeWithoutResult(s -> outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("n", 1)));

        tx.executeWithoutResult(s -> {
            var e = events.claimDue(Instant.now(), Limit.of(1)).getFirst();
            e.markProcessed();
            events.save(e);
        });

        List<OutboxEvent> remaining = tx.execute(s -> events.claimDue(Instant.now(), Limit.of(10)));
        assertThat(remaining).isEmpty();
    }

    @Test
    @DisplayName("repeated failures back off exponentially and retain the error")
    void failures_back_off() {
        tx.executeWithoutResult(s -> outbox.publish("ORDER", orderId, "OrderPlaced", Map.of("n", 1)));

        Instant firstRetry = tx.execute(s -> {
            var e = events.claimDue(Instant.now(), Limit.of(1)).getFirst();
            e.markFailed("timeout");
            return events.save(e).getNextAttemptAt();
        });

        var after = tx.execute(s -> {
            var e = events.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", orderId).getFirst();
            e.markFailed("timeout again");
            return events.save(e);
        });

        assertThat(after.getAttempts()).isEqualTo(2);
        assertThat(after.getLastError()).isEqualTo("timeout again");
        assertThat(after.getNextAttemptAt())
            .as("second failure must wait longer than the first")
            .isAfter(firstRetry);
    }

    @Test
    @DisplayName("an unserialisable payload fails at publish, not at dispatch")
    void bad_payload_fails_fast() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            outbox.publish("ORDER", orderId, "Bad", new Object())))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not serialisable");
    }
}
