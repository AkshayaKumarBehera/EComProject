package com.fashion.commerce.it;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The payment ledger, and the loop it closes.
 *
 * <p>The ledger is append-only, so the assertions here are about what the
 * entries say rather than about a status field. A status that can be written
 * independently of its entries eventually disagrees with them, and at that point
 * nobody can answer what happened to a customer's money — which is the one
 * question a payment system exists to answer.
 */
class PaymentLedgerIT extends AbstractIntegrationTest {

    @Autowired PaymentService payments;
    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService processes;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant, merchantAccount;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('BRAND-A','Brand A') RETURNING id",
            UUID.class);
        merchantAccount = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES (?, 'stub', 'acct_brand_a') RETURNING id
            """, UUID.class, entity);
        jdbc.update("INSERT INTO store_merchant_account (store_id, merchant_account_id, priority) "
                  + "VALUES (?, ?, 0)", storeId, merchantAccount);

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
    }

    /** Places a real order at the given unit price; the stub decides by amount. */
    private UUID placeOrderAt(String unitPrice) {
        tx.executeWithoutResult(s -> {
            jdbc.update("DELETE FROM price_row WHERE variant_id = ?", variant);
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal(unitPrice)));
        });
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        return placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen", "9800000001",
            "12 Park Street", null, "Kolkata", "19", "700016", "guest@example.com", null)).id();
    }

    private int entryCount(UUID transactionId, String entryType) {
        return jdbc.queryForObject("""
            SELECT count(*) FROM payment_transaction_entry
             WHERE transaction_id = ? AND entry_type = ?
            """, Integer.class, transactionId, entryType);
    }

    // --------------------------------------------------------------- ledger

    @Test
    @DisplayName("an authorisation appends one entry and derives the status")
    void authorization_appends_an_entry() {
        UUID orderId = placeOrderAt("1500.00");
        PaymentView payment = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR");

        assertThat(payment.status()).isEqualTo("AUTHORIZED");
        assertThat(payment.capturedAmount()).isEqualByComparingTo("0");
        assertThat(entryCount(payment.transactionId(), "AUTHORIZATION")).isEqualTo(1);
    }

    @Test
    @DisplayName("a decline is recorded as an entry, not discarded")
    void declines_are_recorded() {
        UUID orderId = placeOrderAt("1500.13");     // the stub declines on .13
        PaymentView payment = payments.authorize(orderId, storeId, "CARD",
            new BigDecimal("1500.13"), "INR");

        assertThat(payment.status()).isEqualTo("FAILED");
        assertThat(entryCount(payment.transactionId(), "AUTHORIZATION"))
            .as("a failed attempt is part of the history, not an absence of one")
            .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
            SELECT outcome FROM payment_transaction_entry WHERE transaction_id = ?
            """, String.class, payment.transactionId())).isEqualTo("DECLINE");
    }

    @Test
    @DisplayName("capture moves the status without mutating any entry")
    void capture_appends() {
        UUID orderId = placeOrderAt("1500.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR").transactionId();

        PaymentView captured = payments.capture(transactionId);

        assertThat(captured.status()).isEqualTo("CAPTURED");
        assertThat(captured.capturedAmount()).isEqualByComparingTo("1500.00");
        assertThat(entryCount(transactionId, "AUTHORIZATION")).isEqualTo(1);
        assertThat(entryCount(transactionId, "CAPTURE")).isEqualTo(1);
    }

    @Test
    @DisplayName("the status is derived from the entries, not stored independently")
    void status_follows_the_ledger() {
        UUID orderId = placeOrderAt("1000.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1000.00"), "INR").transactionId();
        payments.capture(transactionId);
        payments.refund(transactionId, new BigDecimal("400.00"));

        assertThat(payments.byId(transactionId).status()).isEqualTo("PARTIALLY_REFUNDED");

        payments.refund(transactionId, new BigDecimal("600.00"));
        assertThat(payments.byId(transactionId).status())
            .as("fully refunded once the refunds equal the capture")
            .isEqualTo("REFUNDED");
    }

    @Test
    @DisplayName("partial refunds accumulate against the captured amount")
    void refunds_accumulate() {
        UUID orderId = placeOrderAt("1000.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1000.00"), "INR").transactionId();
        payments.capture(transactionId);

        payments.refund(transactionId, new BigDecimal("300.00"));
        PaymentView after = payments.refund(transactionId, new BigDecimal("200.00"));

        assertThat(after.refundedAmount()).isEqualByComparingTo("500.00");
        assertThat(entryCount(transactionId, "REFUND")).isEqualTo(2);
    }

    @Test
    @DisplayName("a refund larger than what remains is refused")
    void refund_cannot_exceed_capture() {
        UUID orderId = placeOrderAt("1000.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1000.00"), "INR").transactionId();
        payments.capture(transactionId);
        payments.refund(transactionId, new BigDecimal("800.00"));

        // Over-refunding is a straight loss, and the ledger is the only place
        // that knows how much of the capture is left.
        assertThatThrownBy(() -> payments.refund(transactionId, new BigDecimal("300.00")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("exceeds the 200.0000 still refundable");
    }

    @Test
    @DisplayName("capture is refused unless the payment is authorised")
    void capture_requires_authorization() {
        UUID orderId = placeOrderAt("1500.13");
        UUID transactionId = payments.authorize(orderId, storeId, "CARD",
            new BigDecimal("1500.13"), "INR").transactionId();

        assertThatThrownBy(() -> payments.capture(transactionId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("this one is FAILED");
    }

    @Test
    @DisplayName("a void releases the authorisation")
    void void_releases() {
        UUID orderId = placeOrderAt("1500.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR").transactionId();

        assertThat(payments.voidAuthorization(transactionId).status()).isEqualTo("VOIDED");
    }

    @Test
    @DisplayName("the refund is issued through the account that took the money")
    void refund_uses_the_original_merchant_account() {
        UUID orderId = placeOrderAt("1000.00");
        UUID transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1000.00"), "INR").transactionId();
        payments.capture(transactionId);

        // The store is re-pointed at a different brand's account, as a
        // configuration change would do.
        UUID otherEntity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('BRAND-B','Brand B') RETURNING id",
            UUID.class);
        UUID otherAccount = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES (?, 'stub', 'acct_brand_b') RETURNING id
            """, UUID.class, otherEntity);
        jdbc.update("UPDATE store_merchant_account SET merchant_account_id = ? "
                  + "WHERE store_id = ? AND priority = 0", otherAccount, storeId);

        payments.refund(transactionId, new BigDecimal("100.00"));

        assertThat(jdbc.queryForObject("""
            SELECT merchant_account_id FROM payment_transaction WHERE id = ?
            """, UUID.class, transactionId))
            .as("only the account that received the funds can return them")
            .isEqualTo(merchantAccount);
    }

    // ---------------------------------------------------------------- routing

    @Test
    @DisplayName("a candidate naming a disabled gateway is skipped for the next one, not fatal")
    void unavailable_candidate_is_skipped() {
        // Ahead of the working stub account in priority, so it is the one
        // actually tried first — and 'razorpay' isn't enabled in this test
        // context, so resolving it must fail over rather than blow up the
        // whole authorisation.
        UUID unavailable = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES ((SELECT legal_entity_id FROM merchant_account WHERE id = ?), 'razorpay', 'acct_disabled')
            RETURNING id
            """, UUID.class, merchantAccount);
        jdbc.update("INSERT INTO store_merchant_account (store_id, merchant_account_id, priority) "
                  + "VALUES (?, ?, -1)", storeId, unavailable);

        UUID orderId = placeOrderAt("1500.00");
        PaymentView payment = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR");

        assertThat(payment.status()).isEqualTo("AUTHORIZED");
        assertThat(jdbc.queryForObject("""
            SELECT merchant_account_id FROM payment_transaction WHERE id = ?
            """, UUID.class, payment.transactionId()))
            .as("the working account was used, not the unavailable one")
            .isEqualTo(merchantAccount);
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM payment_transaction WHERE order_id = ?", Integer.class, orderId))
            .as("a skipped candidate never resolves a gateway, so it never opens a ledger row")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a candidate scoped to a different payment method is not offered")
    void method_scoped_candidate_is_excluded_for_other_methods() {
        UUID scoped = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES ((SELECT legal_entity_id FROM merchant_account WHERE id = ?), 'stub', 'acct_card_only')
            RETURNING id
            """, UUID.class, merchantAccount);
        jdbc.update("""
            INSERT INTO store_merchant_account (store_id, merchant_account_id, priority, method_types)
            VALUES (?, ?, -1, '{CARD}'::text[])
            """, storeId, scoped);

        UUID orderId = placeOrderAt("1500.00");
        PaymentView payment = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR");

        assertThat(jdbc.queryForObject("""
            SELECT merchant_account_id FROM payment_transaction WHERE id = ?
            """, UUID.class, payment.transactionId()))
            .as("the CARD-only account is not a candidate for a UPI payment at all")
            .isEqualTo(merchantAccount);
    }

    // ------------------------------------------------------- the closed loop

    @Test
    @DisplayName("a successful payment carries the order through to CONFIRMED")
    void payment_confirms_the_order() {
        UUID orderId = placeOrderAt("1500.00");
        dispatcher.drain();                       // OrderPlaced starts the process
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.PLACED);

        payments.authorize(orderId, storeId, "UPI", new BigDecimal("1500.00"), "INR");
        dispatcher.drain();                       // PaymentAuthorized advances it

        assertThat(processes.currentState(orderId))
            .as("cart -> order -> payment -> fulfilment, with no direct call between them")
            .contains(FulfilmentState.CONFIRMED);
    }

    @Test
    @DisplayName("a declined payment moves the order to PAYMENT_FAILED, not CONFIRMED")
    void declined_payment_fails_the_order() {
        UUID orderId = placeOrderAt("1500.13");
        payments.authorize(orderId, storeId, "CARD", new BigDecimal("1500.13"), "INR");
        dispatcher.drain();

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.PAYMENT_FAILED);
    }

    @Test
    @DisplayName("a redelivered payment event does not advance the order twice")
    void payment_events_are_idempotent() {
        UUID orderId = placeOrderAt("1500.00");
        payments.authorize(orderId, storeId, "UPI", new BigDecimal("1500.00"), "INR");
        dispatcher.drain();

        // Simulate the provider's retry: the same outcome delivered again.
        jdbc.update("""
            UPDATE outbox_event SET processed_at = NULL, next_attempt_at = now()
             WHERE event_type = 'PaymentAuthorized'
            """);
        dispatcher.drain();

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.CONFIRMED);
        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM process_event_inbox WHERE event_name = 'PAYMENT_AUTHORIZED'
            """, Integer.class))
            .as("the transaction id deduplicates it")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("a store with no merchant account cannot take payment")
    void store_without_merchant_account_is_refused() {
        UUID orderId = placeOrderAt("1500.00");
        jdbc.update("DELETE FROM store_merchant_account WHERE store_id = ?", storeId);

        assertThatThrownBy(() -> payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.00"), "INR"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("no active merchant account");
    }
}
