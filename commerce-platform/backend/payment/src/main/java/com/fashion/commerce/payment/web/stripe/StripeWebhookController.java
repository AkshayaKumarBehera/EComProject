package com.fashion.commerce.payment.web.stripe;

import com.fashion.commerce.payment.api.WebhookIngestService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * The Stripe callback endpoint.
 *
 * <p>Takes the body as a raw {@code String} deliberately: the signature is
 * computed over the exact bytes Stripe sent, and binding to a DTO would
 * re-serialise it into something that never matches.
 *
 * <p>Always answers 200 for a verified event, including duplicates and event
 * types we ignore. A provider treats a non-2xx as "try again", so returning an
 * error for an event we have already handled produces an unending retry loop.
 * An invalid signature is the exception: that is 401, because it is not from
 * Stripe at all.
 *
 * <p>A separate path from Razorpay's callback ({@code .../stripe} vs
 * {@code .../razorpay}) is how each provider's delivery finds its way to the
 * implementation that actually understands its payload shape — the same
 * routing role a {@code merchant_account.gateway} value plays for outbound
 * calls in {@code payment.domain}.
 */
@RestController
@RequestMapping("/webhooks/payments")
class StripeWebhookController {

    private final WebhookIngestService webhooks;

    StripeWebhookController(@Qualifier("stripe") WebhookIngestService webhooks) {
        this.webhooks = webhooks;
    }

    @PostMapping(value = "/stripe", consumes = MediaType.APPLICATION_JSON_VALUE)
    Map<String, String> receive(@RequestBody String rawBody,
                                @RequestHeader(value = "Stripe-Signature", required = false)
                                String signature) {
        // Stripe carries its own event id in the body (unlike Razorpay's
        // X-Razorpay-Event-Id header), so no eventId header is passed here —
        // StripeWebhookService reads it from the payload instead.
        return Map.of("result", webhooks.ingest(rawBody, signature, null).name());
    }
}
