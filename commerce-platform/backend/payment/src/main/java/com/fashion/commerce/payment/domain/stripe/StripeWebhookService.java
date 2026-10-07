package com.fashion.commerce.payment.domain.stripe;

import com.fashion.commerce.payment.api.WebhookSignatureVerifier;
import com.fashion.commerce.payment.api.WebhookIngestService;
import com.fashion.commerce.payment.api.Paise;
import com.fashion.commerce.payment.domain.PaymentTransaction;
import com.fashion.commerce.payment.domain.WebhookEvent;
import com.fashion.commerce.payment.persistence.PaymentTransactionRepository;
import com.fashion.commerce.payment.persistence.WebhookEventRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Turns a verified Stripe callback into ledger entries.
 *
 * <p>This is where a Stripe payment actually becomes authorised or captured
 * as far as this system is concerned. Stripe.js confirming a PaymentIntent in
 * the browser is a convenience for the customer; the webhook is the fact.
 * Trusting the browser instead would let anyone who can call the client-side
 * confirm mark an order paid.
 *
 * <p>{@code @Qualifier("stripe")} disambiguates this from Razorpay's
 * implementation of the same port, in the sibling {@code payment.domain.razorpay}
 * package — two providers can be configured at once (see
 * {@code payment.domain.PaymentGatewayRegistry}), and each webhook controller
 * is wired to its own provider's implementation by name, the same way a URL
 * path (here, {@code /webhooks/payments/stripe} vs {@code .../razorpay}) is
 * already how a provider's callback finds its way to this system at all.
 */
@Service
@Qualifier("stripe")
class StripeWebhookService implements WebhookIngestService {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookService.class);
    private static final String SOURCE = "stripe";

    private final WebhookSignatureVerifier verifier;
    private final WebhookEventRepository webhooks;
    private final PaymentTransactionRepository transactions;
    private final OutboxWriter outbox;
    private final ObjectMapper json;

    StripeWebhookService(java.util.List<WebhookSignatureVerifier> verifiers,
                         WebhookEventRepository webhooks, PaymentTransactionRepository transactions,
                         OutboxWriter outbox, ObjectMapper json) {
        // Exactly one per provider, registered by the 3PIntegration module. A
        // missing one is a broken deployment, so startup fails rather than the
        // first callback.
        this.verifier = verifiers.stream().filter(v -> SOURCE.equals(v.provider())).findFirst()
            .orElseThrow(() -> new IllegalStateException(
                "No webhook signature verifier for " + SOURCE));
        this.webhooks = webhooks;
        this.transactions = transactions;
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    @Transactional
    public Result ingest(String rawBody, String signature, String eventId) {
        // Without a secret nothing can be verified, so the endpoint must refuse
        // rather than fall through. 503 rather than 401 because this is our
        // misconfiguration, not a bad caller — and Stripe retries a 5xx, so
        // deliveries during the gap land successfully once the secret is set.
        if (!verifier.isConfigured()) {
            throw BusinessException.unavailable("webhook.not_configured",
                "No Stripe webhook secret is configured; callbacks cannot be verified");
        }

        // Verified before anything is parsed or stored. An unverified payload is
        // an anonymous internet request, and this endpoint moves money.
        if (!verifier.isValid(rawBody, signature)) {
            throw BusinessException.unauthorized("webhook.invalid_signature",
                "Signature verification failed");
        }

        JsonNode body = parse(rawBody);
        String eventType = body.path("type").asText();
        // Stripe's own event id is always in the body (there is no separate
        // header the way Razorpay sends X-Razorpay-Event-Id) — `evt_...`,
        // repeated verbatim on every retry.
        String eventKey = body.path("id").asText();
        if (eventKey.isBlank()) eventKey = eventType + ":" + Integer.toHexString(rawBody.hashCode());

        // Providers retry: the same delivery must not append a second entry.
        if (webhooks.findBySourceAndEventKey(SOURCE, eventKey).isPresent()) {
            log.debug("Stripe webhook {} already handled", eventKey);
            return Result.DUPLICATE;
        }

        WebhookEvent landed = webhooks.save(new WebhookEvent(SOURCE, eventKey, eventType, null, rawBody));

        JsonNode paymentIntent = body.path("data").path("object");
        Result result = switch (eventType) {
            // Funds reserved and awaiting capture — the manual-capture flow's
            // equivalent of Razorpay's "payment.authorized".
            case "payment_intent.amount_capturable_updated" -> applyAuthorization(paymentIntent);
            case "payment_intent.succeeded" -> applyCapture(paymentIntent);
            case "payment_intent.payment_failed" -> applyFailure(paymentIntent);
            default -> {
                // Stripe sends many event types; the ones not modelled are kept
                // for audit rather than rejected, so enabling one later is a code
                // change and not a lost history.
                log.debug("Ignoring unmodelled Stripe event {}", eventType);
                yield Result.IGNORED;
            }
        };

        if (result == Result.IGNORED) landed.markIgnored(); else landed.markProcessed();
        return result;
    }

    private Result applyAuthorization(JsonNode paymentIntent) {
        return withTransaction(paymentIntent, (transaction, paymentIntentId, amount) -> {
            transaction.append("AUTHORIZATION", amount, "ACCEPT",
                "wh-auth-" + paymentIntentId, paymentIntentId, "{}");
            outbox.publish("PAYMENT", transaction.getOrderId(), "PaymentAuthorized", Map.of(
                "orderId", transaction.getOrderId().toString(),
                "transactionId", transaction.getId().toString(),
                "amount", amount.toPlainString(),
                "currency", transaction.getCurrency(),
                "reason", ""));
        });
    }

    private Result applyCapture(JsonNode paymentIntent) {
        return withTransaction(paymentIntent, (transaction, paymentIntentId, amount) ->
            transaction.append("CAPTURE", amount, "ACCEPT",
                "wh-cap-" + paymentIntentId, paymentIntentId, "{}"));
    }

    private Result applyFailure(JsonNode paymentIntent) {
        return withTransaction(paymentIntent, (transaction, paymentIntentId, amount) -> {
            transaction.append("AUTHORIZATION", amount, "DECLINE",
                "wh-fail-" + paymentIntentId, paymentIntentId, "{}");
            String reason = paymentIntent.path("last_payment_error").path("message").asText("");
            outbox.publish("PAYMENT", transaction.getOrderId(), "PaymentFailed", Map.of(
                "orderId", transaction.getOrderId().toString(),
                "transactionId", transaction.getId().toString(),
                "amount", amount.toPlainString(),
                "currency", transaction.getCurrency(),
                "reason", reason));
        });
    }

    /**
     * Resolves the transaction by the Stripe PaymentIntent id.
     *
     * <p>That id was written to our ledger as the gateway reference when the
     * PaymentIntent was created, so the lookup matches against our own record
     * rather than trusting a value the callback chooses to echo back.
     */
    private Result withTransaction(JsonNode paymentIntent, LedgerAction action) {
        String paymentIntentId = paymentIntent.path("id").asText("");
        if (paymentIntentId.isBlank()) {
            log.warn("Stripe callback carried no PaymentIntent id; cannot attribute it");
            return Result.IGNORED;
        }

        List<PaymentTransaction> found = transactions.findByGatewayReference(paymentIntentId);
        if (found.size() != 1) {
            // Zero means a callback for a PaymentIntent we did not create —
            // possible in a shared test account. More than one would mean the
            // reference is not unique, which is a defect rather than a routine
            // case.
            log.warn("Stripe PaymentIntent {} matched {} transactions; ignoring",
                paymentIntentId, found.size());
            return Result.IGNORED;
        }

        action.apply(found.getFirst(), paymentIntentId, Paise.toRupees(paymentIntent.path("amount").asLong()));
        return Result.PROCESSED;
    }

    private JsonNode parse(String rawBody) {
        try {
            return json.readTree(rawBody);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw BusinessException.badRequest("webhook.malformed", "Body is not valid JSON");
        }
    }

    @FunctionalInterface
    private interface LedgerAction {
        void apply(PaymentTransaction transaction, String paymentIntentId, BigDecimal amount);
    }
}
