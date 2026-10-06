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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A 3PL operator running one of our sites: we own the stock, they pick, pack
 * and ship it.
 *
 * <p>A shipment is booked by POSTing to the partner's own endpoint, which
 * answers with its shipment id and the carrier and air waybill it assigned.
 * Unlike a drop-ship vendor, a 3PL is holding stock we already own and can
 * label immediately, so the tracking number comes back on this call rather
 * than later by callback.
 *
 * <p>The endpoint comes from the partner row rather than configuration: one
 * deployment routinely uses several 3PLs at once, so "which URL" is a
 * per-partner question, not a per-environment one. Until a real operator is
 * contracted these point at the in-process simulator (see
 * {@code DispatchSimulatorController}), which speaks the same contract.
 *
 * <p>A transport failure is {@code ERROR}, not {@code REJECTED}: the parcel
 * has not moved and the call can be retried. A 4xx is the operator genuinely
 * refusing — a bad pincode, an unserviceable area — and retrying that forever
 * would hide a parcel that is never going to ship.
 */
class ThirdPartyLogisticsDispatcher implements FulfilmentDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyLogisticsDispatcher.class);

    private final RestTemplate http;
    private final ResilientHttpExecutor resilience;
    private final ExternalApiEndpointResolver endpoints;

    ThirdPartyLogisticsDispatcher(RestTemplate http, ResilientHttpExecutor resilience,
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
    private String baseUrlFor(DispatchRequest.PartnerEndpoint partner) {
        return endpoints.isMocked("logistics")
            ? endpoints.resolveBaseUrl("logistics")
            : partner.endpointUrl();
    }

    /**
     * One breaker per operator, not one for "logistics".
     *
     * <p>Endpoints come from {@code fulfilment_partner} rows and several
     * operators run at once. A shared breaker would let one failing operator
     * stop parcels going to a healthy one — the instance key is the partner
     * code precisely to prevent that.
     *
     * <p>Marked idempotent: every dispatch carries an {@code idempotencyKey}
     * the partner is contractually required to honour, so a retried booking
     * replays rather than putting a second parcel on the road.
     */
    private OutboundCall call(DispatchRequest request, String operation) {
        return OutboundCall.idempotent("logistics", request.partner().code(), operation);
    }

    @Override
    public String mode() { return FulfilmentSourceModes.THIRD_PARTY_3PL; }

    /**
     * A 3PL holds stock we already own and has staff who can stage a parcel on
     * the dock, so "pick it now, release it later" is a real instruction here —
     * unlike an owned DC (one act) or a vendor (its own schedule).
     */
    @Override
    public boolean supportsTwoPhaseDispatch() { return true; }

    @Override
    public DispatchResult prepare(DispatchRequest request) {
        DispatchRequest.PartnerEndpoint partner = request.partner();
        if (partner == null) {
            return DispatchResult.error("partner_missing",
                "A 3PL warehouse must name the operator that runs it");
        }
        return resilience.execute(call(request, "prepare"),
            () -> {
                JsonNode response = http.postForObject(baseUrlFor(partner) + "/shipments/prepare",
                    new HttpEntity<>(body(request), headers(partner)), JsonNode.class);
                if (response == null) {
                    return DispatchResult.error("empty_response", "3PL returned no body");
                }
                if ("REJECTED".equals(text(response, "status"))) {
                    return DispatchResult.rejected(text(response, "reasonCode"), text(response, "reason"));
                }
                // Prepared, not gone: the parcel is staged and carries the operator's
                // own handle for it, but has no carrier or AWB until it is released.
                return DispatchResult.acceptedPending(text(response, "shipmentId"));
            },
            failure -> toFailureResult(partner, request, "prepare", failure));
    }

    @Override
    public DispatchResult dispatch(DispatchRequest request) {
        DispatchRequest.PartnerEndpoint partner = request.partner();
        if (partner == null) {
            return DispatchResult.error("partner_missing",
                "A 3PL warehouse must name the operator that runs it");
        }
        return resilience.execute(call(request, "dispatch"),
            () -> {
                JsonNode response = http.postForObject(baseUrlFor(partner) + "/shipments",
                    new HttpEntity<>(body(request), headers(partner)), JsonNode.class);
                if (response == null) {
                    return DispatchResult.error("empty_response", "3PL returned no body");
                }
                String status = text(response, "status");
                if ("REJECTED".equals(status)) {
                    return DispatchResult.rejected(text(response, "reasonCode"), text(response, "reason"));
                }
                return DispatchResult.accepted(text(response, "shipmentId"),
                    text(response, "carrier"), text(response, "awb"));
            },
            failure -> toFailureResult(partner, request, "dispatch", failure));
    }

    /**
     * Never reports a parcel as accepted when it was not. A refusal stays
     * REJECTED (the operator answered, and will not carry it); everything else
     * is ERROR, which the dispatch service treats as "nothing moved, safe to
     * try again" rather than marking the consignment dispatched.
     */
    private DispatchResult toFailureResult(DispatchRequest.PartnerEndpoint partner,
                                           DispatchRequest request, String operation,
                                           Throwable failure) {
        if (failure instanceof HttpStatusCodeException e) {
            log.warn("3PL {} refused to {} consignment {}: {}", partner.code(), operation,
                request.consignmentCode(), e.getStatusCode());
            return e.getStatusCode().is4xxClientError()
                ? DispatchResult.rejected("partner_refused", e.getResponseBodyAsString())
                : DispatchResult.error("partner_unavailable", e.getStatusCode().toString());
        }
        if (failure instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
            log.warn("3PL {} circuit open; {} for consignment {} not attempted", partner.code(),
                operation, request.consignmentCode());
            return DispatchResult.error("partner_circuit_open",
                "3PL " + partner.code() + " is unavailable; the circuit breaker is open");
        }
        log.warn("3PL {} unreachable for consignment {}", partner.code(), request.consignmentCode());
        return DispatchResult.error("partner_unreachable", String.valueOf(failure.getMessage()));
    }

    private static Map<String, Object> body(DispatchRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("reference", request.consignmentCode());
        body.put("orderNumber", request.orderNumber());
        body.put("warehouseCode", request.warehouseCode());
        body.put("idempotencyKey", request.idempotencyKey());
        body.put("shipTo", shipTo(request));
        body.put("lines", lines(request));
        return body;
    }

    static Map<String, Object> shipTo(DispatchRequest request) {
        DispatchRequest.ShipTo to = request.shipTo();
        Map<String, Object> map = new HashMap<>();
        map.put("name", to.recipientName());
        map.put("phone", to.phone());
        map.put("line1", to.line1());
        map.put("line2", to.line2());
        map.put("city", to.city());
        map.put("state", to.stateCode());
        map.put("postalCode", to.postalCode());
        map.put("country", to.country());
        return map;
    }

    static List<Map<String, Object>> lines(DispatchRequest request) {
        return request.lines().stream()
            .<Map<String, Object>>map(line -> Map.of(
                "sku", line.sku(), "description", line.productName(), "quantity", line.quantity()))
            .toList();
    }

    static HttpHeaders headers(DispatchRequest.PartnerEndpoint partner) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        // The credential is resolved from the secret manager by reference; the
        // reference itself is what the partner row stores (see V27's own note).
        if (partner.credentialsRef() != null) {
            headers.set("X-Partner-Credential-Ref", partner.credentialsRef());
        }
        return headers;
    }

    static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
