package com.fashion.commerce.fulfilment;

import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.shared.outbox.OutboxEventHandler;
import com.fashion.commerce.shared.outbox.domain.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

/**
 * Takes the money when the parcel goes out.
 *
 * <p>Until this existed nothing ever called {@code capture}: every prepaid order
 * sat on an authorisation forever, and the returns flow — which can only refund
 * what was actually captured — had nothing to reverse.
 *
 * <p>Capture happens on dispatch rather than at checkout. An authorisation is a
 * hold, and card scheme rules expect the charge to follow the goods; capturing
 * at order time means holding real money for something that may never ship, and
 * an authorisation left uncaptured expires by itself, which is the safe failure.
 * The two are not symmetric, so the later moment is the right one.
 *
 * <p>Driven by the outbox rather than inline in the transition, because capture
 * is a call to someone else's server. Tying a database write to a network round
 * trip means a slow gateway holds a transaction open, and a failed one rolls
 * back a dispatch that physically happened.
 */
@Component
class PaymentCaptureOnDispatch implements OutboxEventHandler {

    private static final Logger log = LoggerFactory.getLogger(PaymentCaptureOnDispatch.class);

    /** Nothing left to do — the money is already ours, or has been given back. */
    private static final Set<String> SETTLED =
        Set.of("CAPTURED", "REFUNDED", "PARTIALLY_REFUNDED");

    private final PaymentService payments;
    private final ObjectMapper json;

    PaymentCaptureOnDispatch(PaymentService payments, ObjectMapper json) {
        this.payments = payments;
        this.json = json;
    }

    @Override
    public String eventType() { return "FulfilmentStateChanged"; }

    @Override
    public void handle(OutboxEvent event) {
        UUID orderId;
        String to;
        try {
            var payload = json.readTree(event.getPayload());
            orderId = UUID.fromString(payload.path("orderId").asText());
            to = payload.path("to").asText();
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Unreadable FulfilmentStateChanged payload", e);
        }

        // Every fulfilment transition arrives here; only dispatch is ours.
        if (!"SHIPPED".equals(to)) return;

        PaymentView payment = payments.forOrder(orderId).orElse(null);
        if (payment == null) {
            // Cash on delivery: there is no authorisation to capture, and the
            // courier collects at the door. Expected, not a failure.
            log.debug("Order {} shipped with no payment transaction; nothing to capture", orderId);
            return;
        }

        if (SETTLED.contains(payment.status())) {
            // Delivery is at-least-once, so this handler will see the same
            // dispatch again. Capturing twice would be a second charge.
            return;
        }

        if (!"AUTHORIZED".equals(payment.status())) {
            // Shipped against a payment that is not authorised. Thrown rather
            // than logged so the event backs off and retries: a provider still
            // to confirm by webhook will resolve on its own, and a genuinely
            // failed payment stays visible in the outbox's last_error instead of
            // disappearing into a log nobody greps.
            throw new IllegalStateException(
                "Order %s shipped but its payment is %s, so it cannot be captured"
                    .formatted(orderId, payment.status()));
        }

        payments.capture(payment.transactionId());
        log.info("Captured payment for order {} on dispatch", orderId);
    }
}
