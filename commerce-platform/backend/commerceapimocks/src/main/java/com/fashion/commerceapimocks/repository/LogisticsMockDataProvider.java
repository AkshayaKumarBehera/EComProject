package com.fashion.commerceapimocks.repository;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 3PL-shaped bodies, matching the contract
 * {@code ThirdPartyLogisticsDispatcher} already speaks.
 *
 * <p>A 3PL holds stock we already own, so it books and labels in one call:
 * {@code /shipments} returns a carrier and an AWB. {@code /shipments/prepare}
 * stages without labelling, so it deliberately returns neither — that absence
 * is what the adapter maps to ACCEPTED_PENDING.
 */
@Component
public class LogisticsMockDataProvider implements MockDataProvider {

    @Override
    public String integration() { return "logistics"; }

    public Map<String, Object> shipment(Map<String, Object> request) {
        String reference = String.valueOf(request.get("reference"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ACCEPTED");
        body.put("shipmentId", deterministicId("3PL", reference));
        body.put("carrier", "SimuEx Logistics");
        body.put("awb", deterministicId("AWB", reference).toUpperCase(Locale.ROOT));
        return body;
    }

    public Map<String, Object> preparedShipment(Map<String, Object> request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ACCEPTED");
        body.put("shipmentId", deterministicId("3PL-PREP", String.valueOf(request.get("reference"))));
        // No carrier, no AWB: staged on the dock, not on the road.
        return body;
    }

    /** A refusal the operator answers with — a 200 carrying REJECTED, not a transport error. */
    public Map<String, Object> refusal(String reasonCode, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "REJECTED");
        body.put("reasonCode", reasonCode);
        body.put("reason", reason);
        return body;
    }
}
