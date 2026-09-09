package com.fashion.commerce.it;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.WebhookIngestService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The Razorpay callback path, end to end against the real ledger.
 *
 * <p>No call reaches Razorpay here. The adapter's outbound HTTP is exercised
 * separately; what matters at this level is that a <em>verified</em> callback
 * moves the ledger and the order, an unverified one moves nothing, and a
 * redelivery moves nothing twice — since providers retry for days.
 *
 * <p>The credentials below are fabricated test values. Real keys belong in the
 * environment, never in a repository.
 */
@TestPropertySource(properties = {
    "commerce.payment.razorpay.enabled=false",          // the stub creates the transaction
    "commerce.payment.razorpay.webhook-secret=whsec-integration-test"
})
class RazorpayWebhookIT extends AbstractIntegrationTest {

    private static final String WEBHOOK_SECRET = "whsec-integration-test";

    @Autowired @Qualifier("razorpay") WebhookIngestService webhooks;
    @Autowired PaymentService payments;
    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService processes;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant, orderId, transactionId;

    @BeforeEach
    void placedAndPending() {
        storeId = fixtures.store("IN-WEB");
        UUID product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('BRAND-A','Brand A') RETURNING id",
            UUID.class);
        // The account is labelled 'stub' rather than 'razorpay' because Razorpay
        // is disabled above — this is what actually authorises the transaction
        // below. RazorpayWebhookService itself never reads this label; it
        // resolves purely by matching gateway_reference, so the webhook half of
        // this test is unaffected by which gateway created the transaction.
        UUID merchant = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES (?, 'stub', 'acct_brand_a') RETURNING id
            """, UUID.class, entity);
        jdbc.update("INSERT INTO store_merchant_account (store_id, merchant_account_id, priority) "
                  + "VALUES (?, ?, 0)", storeId, merchant);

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

        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500.99"))));
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        orderId = placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen", "9800000001",
            "12 Park Street", null, "Kolkata", "19", "700016", "guest@example.com", null)).id();

        // .99 makes the stub return REVIEW — a genuinely pending payment, which is
        // the state Razorpay leaves us in while the customer is still in Checkout.
        transactionId = payments.authorize(orderId, storeId, "UPI",
            new BigDecimal("1500.99"), "INR").transactionId();

        // Stand in for the Razorpay order id the adapter would have recorded.
        jdbc.update("""
            UPDATE payment_transaction_entry SET gateway_reference = 'order_TESTORDER1'
             WHERE transaction_id = ?
            """, transactionId);
    }

    private String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String callback(String event, String paymentId, long amountPaise) {
        return ("""
            {"event":"%s","payload":{"payment":{"entity":{"id":"%s",\
            "order_id":"order_TESTORDER1","amount":%d,"currency":"INR","status":"authorized"}}}}"""
            ).formatted(event, paymentId, amountPaise);
    }

    // ------------------------------------------------------------- security

    @Test
    @DisplayName("an unsigned callback is rejected and changes nothing")
    void unsigned_callback_is_rejected() {
        String body = callback("payment.authorized", "pay_1", 150_099);

        assertThatThrownBy(() -> webhooks.ingest(body, null, null))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Signature verification failed");

        assertThat(entryCount("AUTHORIZATION", "ACCEPT")).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM webhook_event", Integer.class))
            .as("nothing is even landed: an unverified body is an anonymous request")
            .isZero();
    }

    @Test
    @DisplayName("a callback signed with the wrong secret is rejected")
    void wrong_secret_is_rejected() {
        String body = callback("payment.authorized", "pay_1", 150_099);
        String forged = sign(body).replace('a', 'b');

        assertThatThrownBy(() -> webhooks.ingest(body, forged, null))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a tampered amount invalidates the signature")
    void tampering_is_detected() {
        String original = callback("payment.authorized", "pay_1", 150_099);
        String signature = sign(original);
        String tampered = callback("payment.authorized", "pay_1", 1);

        assertThatThrownBy(() -> webhooks.ingest(tampered, signature, null))
            .isInstanceOf(BusinessException.class);
    }

    // ------------------------------------------------------------- ingestion

    @Test
    @DisplayName("a verified authorisation appends to the ledger and confirms the order")
    void authorization_drives_the_ledger_and_the_order() {
        String body = callback("payment.authorized", "pay_ABC", 150_099);

        assertThat(webhooks.ingest(body, sign(body), null))
            .isEqualTo(WebhookIngestService.Result.PROCESSED);

        assertThat(payments.byId(transactionId).status()).isEqualTo("AUTHORIZED");
        assertThat(jdbc.queryForObject("""
            SELECT amount FROM payment_transaction_entry
             WHERE transaction_id = ? AND outcome = 'ACCEPT'
            """, BigDecimal.class, transactionId))
            .as("150099 paise is ₹1500.99, not ₹150099")
            .isEqualByComparingTo("1500.99");

        dispatcher.drain();
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.CONFIRMED);
    }

    @Test
    @DisplayName("a redelivered callback is a no-op")
    void redelivery_is_ignored() {
        String body = callback("payment.authorized", "pay_ABC", 150_099);
        String signature = sign(body);

        assertThat(webhooks.ingest(body, signature, null))
            .isEqualTo(WebhookIngestService.Result.PROCESSED);
        assertThat(webhooks.ingest(body, signature, null))
            .as("providers retry for days; the second delivery must add nothing")
            .isEqualTo(WebhookIngestService.Result.DUPLICATE);

        assertThat(entryCount("AUTHORIZATION", "ACCEPT")).isEqualTo(1);
    }

    @Test
    @DisplayName("a failed payment is recorded and moves the order to PAYMENT_FAILED")
    void failure_is_recorded() {
        String body = callback("payment.failed", "pay_DEAD", 150_099);

        assertThat(webhooks.ingest(body, sign(body), null))
            .isEqualTo(WebhookIngestService.Result.PROCESSED);
        assertThat(payments.byId(transactionId).status()).isEqualTo("FAILED");

        dispatcher.drain();
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.PAYMENT_FAILED);
    }

    @Test
    @DisplayName("an unmodelled event type is landed for audit but not applied")
    void unmodelled_events_are_kept() {
        String body = """
            {"event":"payment.dispute.created","payload":{"payment":{"entity":{\
            "id":"pay_D","order_id":"order_TESTORDER1","amount":150099}}}}""";

        assertThat(webhooks.ingest(body, sign(body), null))
            .isEqualTo(WebhookIngestService.Result.IGNORED);

        assertThat(jdbc.queryForObject(
            "SELECT status FROM webhook_event WHERE event_type = 'payment.dispute.created'",
            String.class))
            .as("kept, so enabling this event later is a code change and not a lost history")
            .isEqualTo("IGNORED");
    }

    @Test
    @DisplayName("a callback for an unknown Razorpay order is ignored, not misapplied")
    void unknown_order_is_ignored() {
        String body = """
            {"event":"payment.authorized","payload":{"payment":{"entity":{\
            "id":"pay_X","order_id":"order_SOMEONE_ELSE","amount":150099}}}}""";

        assertThat(webhooks.ingest(body, sign(body), null))
            .isEqualTo(WebhookIngestService.Result.IGNORED);
        assertThat(entryCount("AUTHORIZATION", "ACCEPT")).isZero();
    }

    @Test
    @DisplayName("Razorpay's own event id deduplicates a retry with a changed body")
    void event_id_is_the_preferred_key() {
        // A retry repeats X-Razorpay-Event-Id. Deduplicating on it rather than on
        // anything derived from the body means a provider that re-serialises or
        // enriches a payload between attempts still produces one transition.
        String first = callback("payment.authorized", "pay_ABC", 150_099);
        assertThat(webhooks.ingest(first, sign(first), "evt_SAME"))
            .isEqualTo(WebhookIngestService.Result.PROCESSED);

        String enriched = first.replace("\"status\":\"authorized\"",
                                        "\"status\":\"authorized\",\"method\":\"upi\"");
        assertThat(webhooks.ingest(enriched, sign(enriched), "evt_SAME"))
            .isEqualTo(WebhookIngestService.Result.DUPLICATE);

        assertThat(entryCount("AUTHORIZATION", "ACCEPT")).isEqualTo(1);
    }

    private int entryCount(String entryType, String outcome) {
        return jdbc.queryForObject("""
            SELECT count(*) FROM payment_transaction_entry
             WHERE transaction_id = ? AND entry_type = ? AND outcome = ?
            """, Integer.class, transactionId, entryType, outcome);
    }
}
