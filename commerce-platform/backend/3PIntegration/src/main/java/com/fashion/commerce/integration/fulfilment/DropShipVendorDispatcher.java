package com.fashion.commerce.integration.fulfilment;

import com.fashion.commerce.sales.api.DispatchRequest;
import com.fashion.commerce.sales.api.DispatchResult;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import com.fashion.commerce.sales.api.FulfilmentSourceModes;
import com.fashion.commerce.integration.endpoint.ExternalApiEndpointResolver;
import com.fashion.commerce.integration.resilience.OutboundCall;
import com.fashion.commerce.integration.resilience.ResilientHttpExecutor;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

import static com.fashion.commerce.integration.fulfilment.ThirdPartyLogisticsDispatcher.*;

/**
 * A vendor holding its own stock and shipping direct to the customer.
 *
 * <p>The difference from a 3PL is not the transport but the ownership: we
 * never hold this stock, so the vendor is being sent a purchase order, not a
 * pick instruction. That is why this posts to {@code /orders} rather than
 * {@code /shipments}, and why the usual answer is
 * {@link DispatchResult.Outcome#ACCEPTED_PENDING} — a vendor acknowledges the
 * order immediately but labels it on its own schedule, so the tracking number
 * arrives later by callback rather than on this call.
 *
 * <p>Because we do not hold the stock, the vendor is also the only authority
 * on whether it can be filled: a rejection here is a normal business outcome
 * ("out of stock at vendor"), not an integration failure, and it has to reach
 * the operator as such so the line can be re-sourced elsewhere.
 */
class DropShipVendorDispatcher implements FulfilmentDispatcher {

    private static final Logger log = LoggerFactory.getLogger(DropShipVendorDispatcher.class);

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;

    DropShipVendorDispatcher(RestTemplate http, ResilientHttpExecutor resilience,
                            ExternalApiEndpointResolver endpoints) {
        this.http = http;
        this.resilience = resilience;
        this.endpoints = endpoints;
    }

    /**
     * Where this partner's calls actually go.
     *
     * <p>Unlike the payment gateways, a partner's endpoint is <em>data</em> —
     * it lives on the {@code fulfilment_partner} row, because one deployment
     * uses several operators at once and an endpoint is per-partner, not per
     * environment. So the row wins by default.
     *
     * <p>The mock override still takes precedence when this integration is in
     * MOCK mode, and that ordering is deliberate: a database copied down from
     * production carries real partner URLs, and a sandbox must be able to
     * redirect all of them without editing rows. The safety switch has to be
     * able to win, or a test box quietly books real parcels.
     */
    private String baseUrlFor(DispatchRequest.PartnerEndpoint vendor) {
        return endpoints.isMocked("vendor")
            ? endpoints.resolveBaseUrl("vendor")
            : vendor.endpointUrl();
    }

    @Override
    public String mode() { return FulfilmentSourceModes.DROP_SHIP_VENDOR; }

    @Override
    public DispatchResult dispatch(DispatchRequest request) {
        DispatchRequest.PartnerEndpoint vendor = request.partner();
        if (vendor == null) {
            return DispatchResult.error("vendor_missing",
                "A drop-ship warehouse must name the vendor that fulfils it");
        }
        // One breaker per vendor, for the same reason the 3PL dispatcher keys on
        // partner code: vendors come from fulfilment_partner rows and several
        // are live at once. Idempotent because the purchase order carries an
        // idempotencyKey the vendor is required to honour.
        return resilience.execute(
            OutboundCall.idempotent("vendor", vendor.code(), "dispatch"),
            () -> {
                JsonNode response = http.postForObject(baseUrlFor(vendor) + "/orders",
                    new HttpEntity<>(body(request), headers(vendor)), JsonNode.class);
                if (response == null) {
                    return DispatchResult.error("empty_response", "Vendor returned no body");
                }
                String status = text(response, "status");
                if ("REJECTED".equals(status)) {
                    return DispatchResult.rejected(text(response, "reasonCode"), text(response, "reason"));
                }
                String vendorOrderId = text(response, "vendorOrderId");
                String tracking = text(response, "trackingId");
                // A vendor that already had it labelled is a genuine ACCEPTED; the
                // common case is an acknowledgement with tracking still to come.
                return tracking == null
                    ? DispatchResult.acceptedPending(vendorOrderId)
                    : DispatchResult.accepted(vendorOrderId, text(response, "carrier"), tracking);
            },
            failure -> toFailureResult(vendor, request, failure));
    }

    /** Never reports an order as placed with the vendor when it was not. */
    private DispatchResult toFailureResult(DispatchRequest.PartnerEndpoint vendor,
                                           DispatchRequest request, Throwable failure) {
        if (failure instanceof HttpStatusCodeException e) {
            log.warn("Vendor {} refused consignment {}: {}", vendor.code(),
                request.consignmentCode(), e.getStatusCode());
            return e.getStatusCode().is4xxClientError()
                ? DispatchResult.rejected("vendor_refused", e.getResponseBodyAsString())
                : DispatchResult.error("vendor_unavailable", e.getStatusCode().toString());
        }
        if (failure instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
            log.warn("Vendor {} circuit open; consignment {} not attempted", vendor.code(),
                request.consignmentCode());
            return DispatchResult.error("vendor_circuit_open",
                "Vendor " + vendor.code() + " is unavailable; the circuit breaker is open");
        }
        log.warn("Vendor {} unreachable for consignment {}", vendor.code(), request.consignmentCode());
        return DispatchResult.error("vendor_unreachable", String.valueOf(failure.getMessage()));
    }

    private static Map<String, Object> body(DispatchRequest request) {
        Map<String, Object> body = new HashMap<>();
        // The vendor's own reference for the purchase order it is being sent.
        body.put("purchaseOrderReference", request.consignmentCode());
        body.put("orderNumber", request.orderNumber());
        body.put("idempotencyKey", request.idempotencyKey());
        // Ship-to is the customer, not us — that is what makes it drop-shipping.
        body.put("shipTo", shipTo(request));
        body.put("lines", lines(request));
        return body;
    }
}
