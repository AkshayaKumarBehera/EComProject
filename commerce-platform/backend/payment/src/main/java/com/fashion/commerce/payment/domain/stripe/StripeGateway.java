package com.fashion.commerce.payment.domain.stripe;

import com.fashion.commerce.payment.api.*;
import com.fashion.commerce.payment.domain.Paise;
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

    public StripeGateway(StripeProperties properties, RestTemplate http) {
        this.properties = properties;
        this.http = http;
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

        return call("/payment_intents", request.idempotencyKey(), body, json -> {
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

        return call("/payment_intents/" + paymentIntentId + "/capture",
            request.idempotencyKey(), body, json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult refund(GatewayRequest request) {
        String paymentIntentId = requireReference(request, "refund");
        MultiValueMap<String, String> body = form();
        body.add("payment_intent", paymentIntentId);
        body.add("amount", String.valueOf(Paise.fromRupees(request.amount())));

        return call("/refunds", request.idempotencyKey(), body,
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    @Override
    public GatewayResult voidAuthorization(GatewayRequest request) {
        // Unlike Razorpay, Stripe supports this directly — the contrast is
        // exactly why voidAuthorization exists as its own gateway method
        // rather than being folded into refund.
        String paymentIntentId = requireReference(request, "void");
        return call("/payment_intents/" + paymentIntentId + "/cancel",
            request.idempotencyKey(), form(),
            json -> GatewayResult.accepted(json.path("id").asText()));
    }

    // ------------------------------------------------------------- transport

    private GatewayResult call(String path, String idempotencyKey, MultiValueMap<String, String> body,
                               Function<JsonNode, GatewayResult> onSuccess) {
        try {
            JsonNode json = http.postForObject(properties.baseUrl() + path,
                new HttpEntity<>(body, headers(idempotencyKey)), JsonNode.class);
            return json == null
                ? GatewayResult.error("empty_response", "Stripe returned no body")
                : onSuccess.apply(json);

        } catch (HttpStatusCodeException e) {
            // A 4xx is Stripe's considered answer — a decline or a bad request —
            // and retrying it will not change the outcome.
            JsonNode error = readError(e.getResponseBodyAsString());
            String code = error.path("error").path("code").asText("gateway_error");
            String description = error.path("error").path("message").asText(e.getStatusText());
            return e.getStatusCode().is4xxClientError()
                ? GatewayResult.declined(code, description)
                : GatewayResult.error(code, description);

        } catch (ResourceAccessException e) {
            // A timeout is the dangerous case: Stripe may well have acted. The
            // idempotency key is what makes the retry safe, and ERROR rather
            // than DECLINE keeps that retry on the table.
            return GatewayResult.error("network_error", e.getMessage());
        }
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
