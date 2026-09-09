package com.fashion.commerce.payment.web.razorpay;

import com.fashion.commerce.payment.api.WebhookIngestService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * The Razorpay callback endpoint.
 *
 * <p>Takes the body as a raw {@code String} deliberately: the signature is
 * computed over the exact bytes Razorpay sent, and binding to a DTO would
 * re-serialise it into something that never matches.
 *
 * <p>Always answers 200 for a verified event, including duplicates and event
 * types we ignore. A provider treats a non-2xx as "try again", so returning an
 * error for an event we have already handled produces an unending retry loop.
 * An invalid signature is the exception: that is 401, because it is not from
 * Razorpay at all.
 */
@RestController
@RequestMapping("/webhooks/payments")
class RazorpayWebhookController {

    private final WebhookIngestService webhooks;

    RazorpayWebhookController(@Qualifier("razorpay") WebhookIngestService webhooks) {
        this.webhooks = webhooks;
    }

    @PostMapping(value = "/razorpay", consumes = MediaType.APPLICATION_JSON_VALUE)
    Map<String, String> receive(@RequestBody String rawBody,
                                @RequestHeader(value = "X-Razorpay-Signature", required = false)
                                String signature,
                                @RequestHeader(value = "X-Razorpay-Event-Id", required = false)
                                String eventId) {
        return Map.of("result", webhooks.ingest(rawBody, signature, eventId).name());
    }
}
