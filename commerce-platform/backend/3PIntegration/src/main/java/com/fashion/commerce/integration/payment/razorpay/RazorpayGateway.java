package com.fashion.commerce.integration.payment.razorpay;

import com.fashion.commerce.payment.api.*;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.payment.api.Paise;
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
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;

    /**
     * Razorpay sends no idempotency key on any of these calls, so none of them
     * may be retried automatically — a timed-out capture may well have taken
     * the money. {@code ResilientHttpExecutor} enforces that from the
     * {@code false} on each {@link OutboundCall} below.
     */
    private static final String INTEGRATION = "payment";
    private static final String INSTANCE = "razorpay";

    public RazorpayGateway(RazorpayProperties properties, RestTemplate http,
                           ResilientHttpExecutor resilience,
                           ExternalApiEndpointResolver endpoints) {
        this.properties = properties;
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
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

        return call(OutboundCall.nonIdempotent(INTEGRATION, INSTANCE, "authorize"), "/orders", body, json -> {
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
        return call(OutboundCall.nonIdempotent(INTEGRATION, INSTANCE, "capture"),
            "/payments/" + paymentId + "/capture",
            Map.of("amount", Paise.fromRupees(request.amount()), "currency", request.currency()),
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult refund(GatewayRequest request) {
        String paymentId = requireReference(request, "refund");
        return call(OutboundCall.nonIdempotent(INTEGRATION, INSTANCE, "refund"),
            "/payments/" + paymentId + "/refund",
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

    /**
     * Runs the call through the resilience layer.
     *
     * <p>Failures are deliberately allowed to escape the supplier rather than
     * being caught here and turned into a {@code GatewayResult}: a breaker that
     * only ever sees a successfully-returned object can never open, and a retry
     * policy can never fire. Mapping to a result is the fallback's job, below,
     * which runs only once the resilience layer has had its say.
     *
     * <p>A 4xx is configured as an ignored exception on the breaker
     * (see {@code resilience4j.circuitbreaker.configs.payment.ignore-exceptions}):
     * a declined card is Razorpay working correctly, and counting it toward the
     * failure rate would open the breaker on a busy day of legitimate declines.
     */
    private GatewayResult call(OutboundCall meta, String path, Map<String, Object> body,
                               java.util.function.Function<JsonNode, GatewayResult> onSuccess) {
        return resilience.execute(meta,
            () -> {
                JsonNode json = http.postForObject(endpoints.resolveBaseUrl(INSTANCE) + path,
                    new org.springframework.http.HttpEntity<>(body, headers()), JsonNode.class);
                return json == null
                    ? GatewayResult.error("empty_response", "Razorpay returned no body")
                    : onSuccess.apply(json);
            },
            this::toFailureResult);
    }

    /**
     * Never fabricates a success. Every branch returns DECLINE or ERROR, so a
     * provider that did not answer can never be read as a payment that worked.
     */
    private GatewayResult toFailureResult(Throwable failure) {
        if (failure instanceof HttpStatusCodeException e) {
            JsonNode error = readError(e.getResponseBodyAsString());
            String code = error.path("error").path("code").asText("gateway_error");
            String description = error.path("error").path("description").asText(e.getStatusText());
            // A 4xx is Razorpay's considered answer — a decline or a bad request.
            return e.getStatusCode().is4xxClientError()
                ? GatewayResult.declined(code, description)
                : GatewayResult.error(code, description);
        }
        if (failure instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
            // Never reached Razorpay at all. ERROR, not DECLINE: nothing about
            // this customer's card was rejected.
            return GatewayResult.error("circuit_open",
                "Razorpay is unavailable; the circuit breaker is open");
        }
        // Timeout or connect failure. Razorpay may well have acted, so this is
        // ERROR rather than DECLINE — the caller must treat the outcome as
        // unknown and reconcile, not assume the payment failed.
        return GatewayResult.error("network_error", String.valueOf(failure.getMessage()));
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
