package com.fashion.commerce.integration.payment.stripe;

import com.fashion.commerce.payment.api.*;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fashion.commerce.payment.api.Paise;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Stripe adapter.
 *
 * <p>Deliberately not written to look like the sibling {@code payment.domain.razorpay}
 * package wherever Stripe's own shape genuinely differs — that difference is
 * the point of having a port at all. Stripe takes form-encoded bodies, not
 * JSON; authenticates with a bearer token, not HTTP Basic; and honours its own
 * {@code Idempotency-Key} header natively rather than needing one folded
 * into a business field the way Razorpay's {@code receipt} does. A command
 * built for one gateway still runs unchanged against this one — only this
 * class's own request-building and response-parsing know Stripe exists.
 *
 * <p>Like Razorpay, authorisation happens partly in the browser: this adapter
 * creates a <em>PaymentIntent</em> with {@code capture_method=manual} and
 * returns {@code REVIEW}, carrying the client secret Stripe.js needs to
 * confirm the payment. The definitive outcome arrives by webhook.
 *
 * <p>Amounts are integer minor units (paise for INR, cents for USD — see
 * {@link Paise}, which is misnamed for a multi-currency adapter but correct
 * for every currency this platform currently prices in).
 *
 * <p>Endpoint shapes here follow Stripe's documented API; validate them
 * against the current documentation before going live, since a provider's
 * payload details are theirs to change.
 *
 * <p>Public, not package-private: {@code payment.domain.PaymentGatewayConfiguration}
 * constructs this directly, and lives one package up from every provider's own
 * folder so adding a provider never means touching another provider's code.
 */
public class StripeGateway implements PaymentGateway {

    private static final ObjectMapper ERROR_READER = new ObjectMapper();

    private final StripeProperties properties;
    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;

    /**
     * Unlike Razorpay, every call here carries an {@code Idempotency-Key}, and
     * Stripe guarantees a repeat with the same key replays the original outcome
     * rather than acting twice. That is what earns these calls a retry — the
     * {@code true} on each {@link OutboundCall} below is a statement about
     * Stripe's contract, not a preference.
     */
    private static final String INTEGRATION = "payment";
    private static final String INSTANCE = "stripe";

    public StripeGateway(StripeProperties properties, RestTemplate http,
                         ResilientHttpExecutor resilience,
                         ExternalApiEndpointResolver endpoints) {
        this.properties = properties;
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
    }

    @Override
    public String name() { return "stripe"; }

    @Override
    public GatewayResult authorize(GatewayRequest request) {
        MultiValueMap<String, String> body = form();
        body.add("amount", String.valueOf(Paise.fromRupees(request.amount())));
        body.add("currency", request.currency().toLowerCase(Locale.ROOT));
        body.add("capture_method", "manual");
        body.add("automatic_payment_methods[enabled]", "true");
        // Stripe has no equivalent of Razorpay's `receipt`; the idempotency key
        // travels in its own header instead (see #headers), and the order id
        // goes into metadata purely for the dashboard and for reconciliation.
        body.add("metadata[orderId]", String.valueOf(request.orderId()));
        body.add("metadata[merchantId]", String.valueOf(request.merchantId()));

        return call(OutboundCall.idempotent(INTEGRATION, INSTANCE, "authorize"),
            "/payment_intents", request.idempotencyKey(), body, json -> {
            String paymentIntentId = json.path("id").asText();
            return GatewayResult.pending(paymentIntentId, Map.of(
                "stripePaymentIntentId", paymentIntentId,
                "stripeClientSecret", json.path("client_secret").asText(),
                // Publishable, not secret: Stripe.js needs it in the browser.
                "stripePublishableKey", properties.publishableKey(),
                "amountMinorUnits", String.valueOf(json.path("amount").asLong()),
                "currency", json.path("currency").asText()));
        });
    }

    @Override
    public GatewayResult capture(GatewayRequest request) {
        String paymentIntentId = requireReference(request, "capture");
        MultiValueMap<String, String> body = form();
        body.add("amount_to_capture", String.valueOf(Paise.fromRupees(request.amount())));

        return call(OutboundCall.idempotent(INTEGRATION, INSTANCE, "capture"),
            "/payment_intents/" + paymentIntentId + "/capture",
            request.idempotencyKey(), body, json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult refund(GatewayRequest request) {
        String paymentIntentId = requireReference(request, "refund");
        MultiValueMap<String, String> body = form();
        body.add("payment_intent", paymentIntentId);
        body.add("amount", String.valueOf(Paise.fromRupees(request.amount())));

        return call(OutboundCall.idempotent(INTEGRATION, INSTANCE, "refund"),
            "/refunds", request.idempotencyKey(), body,
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult voidAuthorization(GatewayRequest request) {
        // Unlike Razorpay, Stripe supports this directly — the contrast is
        // exactly why voidAuthorization exists as its own gateway method
        // rather than being folded into refund.
        String paymentIntentId = requireReference(request, "void");
        return call(OutboundCall.idempotent(INTEGRATION, INSTANCE, "void"),
            "/payment_intents/" + paymentIntentId + "/cancel",
            request.idempotencyKey(), form(),
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    // ------------------------------------------------------------- transport

    /**
     * Runs the call through the resilience layer. Failures escape the supplier
     * on purpose — see {@code RazorpayGateway.call} for why catching them here
     * would make the breaker and retry unreachable.
     *
     * <p>Because the same {@code idempotencyKey} is sent on every attempt, a
     * Resilience4j retry is genuinely safe here: Stripe replays the first
     * outcome rather than creating a second charge.
     */
    private GatewayResult call(OutboundCall meta, String path, String idempotencyKey,
                               MultiValueMap<String, String> body,
                               Function<JsonNode, GatewayResult> onSuccess) {
        return resilience.execute(meta,
            () -> {
                JsonNode json = http.postForObject(endpoints.resolveBaseUrl(INSTANCE) + path,
                    new HttpEntity<>(body, headers(idempotencyKey)), JsonNode.class);
                return json == null
                    ? GatewayResult.error("empty_response", "Stripe returned no body")
                    : onSuccess.apply(json);
            },
            this::toFailureResult);
    }

    /** Never fabricates a success — every branch is DECLINE or ERROR. */
    private GatewayResult toFailureResult(Throwable failure) {
        if (failure instanceof HttpStatusCodeException e) {
            JsonNode error = readError(e.getResponseBodyAsString());
            String code = error.path("error").path("code").asText("gateway_error");
            String description = error.path("error").path("message").asText(e.getStatusText());
            return e.getStatusCode().is4xxClientError()
                ? GatewayResult.declined(code, description)
                : GatewayResult.error(code, description);
        }
        if (failure instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
            return GatewayResult.error("circuit_open",
                "Stripe is unavailable; the circuit breaker is open");
        }
        return GatewayResult.error("network_error", String.valueOf(failure.getMessage()));
    }

    private HttpHeaders headers(String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setBearerAuth(properties.secretKey());
        // Stripe's own idempotency mechanism, keyed by the same value every
        // other gateway in this codebase is handed — the port's contract
        // (GatewayRequest#idempotencyKey) maps directly onto it here, where
        // Razorpay instead had to fold the same value into a business field.
        headers.set("Idempotency-Key", idempotencyKey);
        return headers;
    }

    private static MultiValueMap<String, String> form() {
        return new LinkedMultiValueMap<>();
    }

    private JsonNode readError(String body) {
        try {
            return ERROR_READER.readTree(body);
        } catch (Exception e) {
            return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
        }
    }

    private static String requireReference(GatewayRequest request, String operation) {
        if (request.gatewayReference() == null || request.gatewayReference().isBlank()) {
            throw new IllegalArgumentException(
                "A Stripe PaymentIntent id is required to " + operation);
        }
        return request.gatewayReference();
    }
}
