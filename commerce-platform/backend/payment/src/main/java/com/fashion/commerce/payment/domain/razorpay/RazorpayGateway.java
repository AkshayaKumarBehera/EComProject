package com.fashion.commerce.payment.domain.razorpay;

import com.fashion.commerce.payment.api.*;
import com.fashion.commerce.payment.domain.Paise;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Razorpay adapter.
 *
 * <p><b>The flow differs from a classic auth/capture gateway, and the port bends
 * to fit it rather than the reverse.</b> Razorpay does not authorise from the
 * server: this adapter creates an <em>order</em>, the customer authorises it in
 * Checkout in their browser, and the outcome arrives asynchronously by webhook.
 * So {@link #authorize} returns {@code REVIEW} — genuinely pending — carrying the
 * order id and publishable key the browser needs. Anything else would be a lie
 * about where the money is.
 *
 * <p>Amounts are integer paise. See {@link Paise}.
 *
 * <p>Endpoint shapes here follow Razorpay's documented v1 API; validate them
 * against the current documentation before going live, since a provider's
 * payload details are theirs to change.
 *
 * <p>Public, not package-private: {@code payment.domain.PaymentGatewayConfiguration}
 * constructs this directly, and lives one package up from every provider's own
 * folder so adding a provider never means touching another provider's code.
 */
public class RazorpayGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(RazorpayGateway.class);

    private final RazorpayProperties properties;
    private final RestTemplate http;

    public RazorpayGateway(RazorpayProperties properties, RestTemplate http) {
        this.properties = properties;
        this.http = http;
    }

    @Override
    public String name() { return "razorpay"; }

    @Override
    public GatewayResult authorize(GatewayRequest request) {
        // `receipt` is our own reference and is what ties a Razorpay order back to
        // this transaction during reconciliation.
        Map<String, Object> body = Map.of(
            "amount", Paise.fromRupees(request.amount()),
            "currency", request.currency(),
            "receipt", request.idempotencyKey(),
            "notes", Map.of("orderId", String.valueOf(request.orderId()),
                            "merchantId", String.valueOf(request.merchantId())));

        return call("/orders", body, json -> {
            String razorpayOrderId = json.path("id").asText();
            return GatewayResult.pending(razorpayOrderId, Map.of(
                "razorpayOrderId", razorpayOrderId,
                // Publishable, not secret: Checkout needs it in the browser.
                "razorpayKeyId", properties.keyId(),
                "amountPaise", String.valueOf(json.path("amount").asLong()),
                "currency", json.path("currency").asText()));
        });
    }

    @Override
    public GatewayResult capture(GatewayRequest request) {
        String paymentId = requireReference(request, "capture");
        return call("/payments/" + paymentId + "/capture",
            Map.of("amount", Paise.fromRupees(request.amount()), "currency", request.currency()),
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult refund(GatewayRequest request) {
        String paymentId = requireReference(request, "refund");
        return call("/payments/" + paymentId + "/refund",
            Map.of("amount", Paise.fromRupees(request.amount()),
                   "notes", Map.of("idempotencyKey", request.idempotencyKey())),
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult voidAuthorization(GatewayRequest request) {
        // Razorpay has no void: an uncaptured authorisation is released by
        // Razorpay itself after its own window. Reporting success here would
        // record a release that never happened, so this says so plainly and the
        // caller decides — usually by letting it lapse or refunding after capture.
        log.info("Razorpay does not support explicit void; authorisation {} will lapse uncaptured",
            request.gatewayReference());
        return GatewayResult.error("void_unsupported",
            "Razorpay authorisations cannot be voided; they lapse or must be refunded after capture");
    }

    // ------------------------------------------------------------- transport

    private GatewayResult call(String path, Map<String, Object> body,
                               java.util.function.Function<JsonNode, GatewayResult> onSuccess) {
        try {
            JsonNode json = http.postForObject(properties.baseUrl() + path,
                new org.springframework.http.HttpEntity<>(body, headers()), JsonNode.class);
            return json == null
                ? GatewayResult.error("empty_response", "Razorpay returned no body")
                : onSuccess.apply(json);

        } catch (HttpStatusCodeException e) {
            // A 4xx is Razorpay's considered answer — a decline or a bad request —
            // and retrying it will not change the outcome.
            JsonNode error = readError(e.getResponseBodyAsString());
            String code = error.path("error").path("code").asText("gateway_error");
            String description = error.path("error").path("description")
                .asText(e.getStatusText());
            return e.getStatusCode().is4xxClientError()
                ? GatewayResult.declined(code, description)
                : GatewayResult.error(code, description);

        } catch (ResourceAccessException e) {
            // A timeout is the dangerous case: Razorpay may well have acted. The
            // idempotency key on the request is what makes the retry safe, and
            // ERROR rather than DECLINE keeps that retry on the table.
            return GatewayResult.error("network_error", e.getMessage());
        }
    }

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder().encodeToString(
            (properties.keyId() + ":" + properties.keySecret()).getBytes(StandardCharsets.UTF_8)));
        return headers;
    }

    private JsonNode readError(String body) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
        } catch (Exception e) {
            return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
        }
    }

    private static String requireReference(GatewayRequest request, String operation) {
        if (request.gatewayReference() == null || request.gatewayReference().isBlank()) {
            throw new IllegalArgumentException(
                "A Razorpay payment id is required to " + operation);
        }
        return request.gatewayReference();
    }
}
