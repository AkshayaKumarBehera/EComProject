package com.fashion.commerceapimocks.controller;

import com.fashion.commerceapimocks.repository.PaymentMockDataProvider;
import com.fashion.commerceapimocks.service.MockCorrelation;
import com.fashion.commerceapimocks.service.MockResponseBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Razorpay and Stripe, at the paths and in the shapes their adapters already
 * call.
 *
 * <p>Two providers on one controller because they are one integration for
 * configuration purposes ({@code mock.integrations.payment}) — a scenario set
 * for "payment" should make both fail, which is how a real outage of a shared
 * dependency behaves.
 *
 * <p>Stripe's endpoints consume <b>form-urlencoded</b>, not JSON. That is what
 * the real API takes and what {@code StripeGateway} sends; accepting JSON here
 * would leave the adapter's encoding untested, which is half the value of
 * calling a mock over HTTP at all.
 */
@RestController
@Tag(name = "Payment mocks", description = "Razorpay and Stripe stand-ins")
class PaymentMockController {

    private static final String INTEGRATION = "payment";

    private final MockResponseBuilder responses;
    private final PaymentMockDataProvider data;

    PaymentMockController(MockResponseBuilder responses, PaymentMockDataProvider data) {
        this.responses = responses;
        this.data = data;
    }

    // ------------------------------------------------------------ Razorpay

    @Operation(summary = "Razorpay: create order (authorize)")
    @PostMapping(value = "/mock/razorpay/v1/orders", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Object> createOrder(@RequestBody Map<String, Object> body,
                                       HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "razorpay.orders", request),
            () -> data.razorpayOrder(body));
    }

    @Operation(summary = "Razorpay: capture an authorised payment")
    @PostMapping(value = "/mock/razorpay/v1/payments/{paymentId}/capture",
                 consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Object> capture(@PathVariable String paymentId,
                                   @RequestBody(required = false) Map<String, Object> body,
                                   HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "razorpay.capture", request),
            () -> data.razorpayCapture(paymentId));
    }

    @Operation(summary = "Razorpay: refund a captured payment")
    @PostMapping(value = "/mock/razorpay/v1/payments/{paymentId}/refund",
                 consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Object> refund(@PathVariable String paymentId,
                                  @RequestBody(required = false) Map<String, Object> body,
                                  HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "razorpay.refund", request),
            () -> data.razorpayRefund(paymentId, body == null ? Map.of() : body));
    }

    // -------------------------------------------------------------- Stripe

    @Operation(summary = "Stripe: create a PaymentIntent (authorize)")
    @PostMapping(value = "/mock/stripe/v1/payment_intents",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Object> createPaymentIntent(@RequestParam MultiValueMap<String, String> form,
                                               HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "stripe.payment_intents", request),
            () -> data.stripePaymentIntent(idempotencyKey(request), form.getFirst("amount"),
                form.getFirst("currency"), "requires_capture"));
    }

    @Operation(summary = "Stripe: capture a PaymentIntent")
    @PostMapping(value = "/mock/stripe/v1/payment_intents/{id}/capture",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Object> captureIntent(@PathVariable String id,
                                         @RequestParam MultiValueMap<String, String> form,
                                         HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "stripe.capture", request),
            () -> data.stripePaymentIntent(id, form.getFirst("amount"), null, "succeeded"));
    }

    @Operation(summary = "Stripe: cancel a PaymentIntent (void)")
    @PostMapping(value = "/mock/stripe/v1/payment_intents/{id}/cancel",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Object> cancelIntent(@PathVariable String id,
                                        @RequestParam(required = false) MultiValueMap<String, String> form,
                                        HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "stripe.cancel", request),
            () -> data.stripePaymentIntent(id, null, null, "canceled"));
    }

    @Operation(summary = "Stripe: refund")
    @PostMapping(value = "/mock/stripe/v1/refunds",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<Object> refundIntent(@RequestParam MultiValueMap<String, String> form,
                                        HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor(INTEGRATION, "stripe.refunds", request),
            () -> data.stripeRefund(idempotencyKey(request)));
    }

    /** Stripe's dedupe key. Used as the deterministic seed so a retry replays the same id. */
    private static String idempotencyKey(HttpServletRequest request) {
        String key = request.getHeader("Idempotency-Key");
        return key == null ? "no-key" : key;
    }
}
