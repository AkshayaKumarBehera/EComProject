package com.fashion.commerce.payment.domain.razorpay;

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
 * Turns a verified Razorpay callback into ledger entries.
 *
 * <p>This is where a Razorpay payment actually becomes authorised as far as this
 * system is concerned. The browser's own callback is a convenience for
 * redirecting the customer; the webhook is the fact. Trusting the browser
 * instead would let anyone who can post to the return URL mark an order paid.
 *
 * <p>{@code @Qualifier("razorpay")} disambiguates this from Stripe's
 * implementation of the same port, in the sibling {@code payment.domain.stripe}
 * package — each provider's own folder holds everything specific to it.
 */
@Service
@Qualifier("razorpay")
class RazorpayWebhookService implements WebhookIngestService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayWebhookService.class);
    private static final String SOURCE = "razorpay";

    private final WebhookSignatureVerifier verifier;
    private final WebhookEventRepository webhooks;
    private final PaymentTransactionRepository transactions;
    private final OutboxWriter outbox;
    private final ObjectMapper json;

    RazorpayWebhookService(java.util.List<WebhookSignatureVerifier> verifiers,
                         WebhookEventRepository webhooks,
                           PaymentTransactionRepository transactions,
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
        // misconfiguration, not a bad caller — and Razorpay retries a 5xx, so
        // deliveries during the gap land successfully once the secret is set.
        if (!verifier.isConfigured()) {
            throw BusinessException.unavailable("webhook.not_configured",
                "No Razorpay webhook secret is configured; callbacks cannot be verified");
        }

        // Verified before anything is parsed or stored. An unverified payload is
        // an anonymous internet request, and this endpoint moves money.
        if (!verifier.isValid(rawBody, signature)) {
            throw BusinessException.unauthorized("webhook.invalid_signature",
                "Signature verification failed");
        }

        JsonNode body = parse(rawBody);
        String eventType = body.path("event").asText();
        String eventKey = eventKeyFor(eventId, body, rawBody);

        // Providers retry: the same delivery must not append a second entry.
        if (webhooks.findBySourceAndEventKey(SOURCE, eventKey).isPresent()) {
            log.debug("Razorpay webhook {} already handled", eventKey);
            return Result.DUPLICATE;
        }

        WebhookEvent landed = webhooks.save(
            new WebhookEvent(SOURCE, eventKey, eventType, null, rawBody));

        JsonNode payment = body.path("payload").path("payment").path("entity");
        Result result = switch (eventType) {
            case "payment.authorized" -> applyAuthorization(payment);
            case "payment.captured"   -> applyCapture(payment);
            case "payment.failed"     -> applyFailure(payment);
            default -> {
                // Razorpay sends many event types; the ones not modelled are kept
                // for audit rather than rejected, so enabling one later is a code
                // change and not a lost history.
                log.debug("Ignoring unmodelled Razorpay event {}", eventType);
                yield Result.IGNORED;
            }
        };

        if (result == Result.IGNORED) landed.markIgnored(); else landed.markProcessed();
        return result;
    }

    private Result applyAuthorization(JsonNode payment) {
        return withTransaction(payment, (transaction, paymentId, amount) -> {
            transaction.append("AUTHORIZATION", amount, "ACCEPT",
                "wh-auth-" + paymentId, paymentId, "{}");
            outbox.publish("PAYMENT", transaction.getOrderId(), "PaymentAuthorized", Map.of(
                "orderId", transaction.getOrderId().toString(),
                "transactionId", transaction.getId().toString(),
                "amount", amount.toPlainString(),
                "currency", transaction.getCurrency(),
                "reason", ""));
        });
    }

    private Result applyCapture(JsonNode payment) {
        return withTransaction(payment, (transaction, paymentId, amount) ->
            transaction.append("CAPTURE", amount, "ACCEPT",
                "wh-cap-" + paymentId, paymentId, "{}"));
    }

    private Result applyFailure(JsonNode payment) {
        return withTransaction(payment, (transaction, paymentId, amount) -> {
            transaction.append("AUTHORIZATION", amount, "DECLINE",
                "wh-fail-" + paymentId, paymentId, "{}");
            outbox.publish("PAYMENT", transaction.getOrderId(), "PaymentFailed", Map.of(
                "orderId", transaction.getOrderId().toString(),
                "transactionId", transaction.getId().toString(),
                "amount", amount.toPlainString(),
                "currency", transaction.getCurrency(),
                "reason", payment.path("error_description").asText("")));
        });
    }

    /**
     * Resolves the transaction by the Razorpay order id.
     *
     * <p>That id was written to our ledger as the gateway reference when the
     * order was created, so the lookup matches against our own record rather
     * than trusting a value the callback chooses to echo back. Order notes would
     * have been the alternative, but a provider is under no obligation to
     * propagate them onto the payment entity.
     */
    private Result withTransaction(JsonNode payment, LedgerAction action) {
        String razorpayOrderId = payment.path("order_id").asText("");
        if (razorpayOrderId.isBlank()) {
            log.warn("Razorpay callback carried no order_id; cannot attribute it");
            return Result.IGNORED;
        }

        List<PaymentTransaction> found = transactions.findByGatewayReference(razorpayOrderId);
        if (found.size() != 1) {
            // Zero means a callback for an order we did not create — possible in a
            // shared test account. More than one would mean the reference is not
            // unique, which is a defect rather than a routine case.
            log.warn("Razorpay order {} matched {} transactions; ignoring",
                razorpayOrderId, found.size());
            return Result.IGNORED;
        }

        action.apply(found.getFirst(), payment.path("id").asText(),
            Paise.toRupees(payment.path("amount").asLong()));
        return Result.PROCESSED;
    }

    /**
     * Razorpay's own delivery id when the header is present.
     *
     * <p>It is repeated verbatim on every retry, which makes it a better key than
     * anything derived from the body. The fallbacks exist because a header is not
     * a guarantee: event plus payment id still deduplicates the same logical
     * outcome, and a body hash is the last resort.
     */
    private String eventKeyFor(String eventId, JsonNode body, String rawBody) {
        if (eventId != null && !eventId.isBlank()) return eventId;

        String paymentId = body.path("payload").path("payment").path("entity").path("id").asText("");
        String event = body.path("event").asText("event");
        return paymentId.isBlank()
            ? event + ":" + Integer.toHexString(rawBody.hashCode())
            : event + ":" + paymentId;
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
        void apply(PaymentTransaction transaction, String paymentId, BigDecimal amount);
    }
}
