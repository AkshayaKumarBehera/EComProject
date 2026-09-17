package com.fashion.commerceapimocks.repository;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Drop-ship vendor bodies, matching what {@code DropShipVendorDispatcher}
 * speaks.
 *
 * <p>The vendor owns the stock, so it is being sent a purchase order and
 * usually only acknowledges it — tracking follows later by callback. That is
 * why the default response carries no {@code trackingId}: its absence is what
 * the adapter maps to ACCEPTED_PENDING, and mocking it away would hide the
 * whole asynchronous half of drop-shipping.
 */
@Component
public class VendorMockDataProvider implements MockDataProvider {

    @Override
    public String integration() { return "vendor"; }

    public Map<String, Object> acknowledgedOrder(Map<String, Object> request, boolean labelImmediately) {
        String reference = String.valueOf(request.get("purchaseOrderReference"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ACCEPTED");
        body.put("vendorOrderId", deterministicId("VND", reference));
        if (labelImmediately) {
            body.put("carrier", "VendorShip Direct");
            body.put("trackingId", deterministicId("VS", reference).toUpperCase(Locale.ROOT));
        }
        return body;
    }

    public Map<String, Object> refusal(String reasonCode, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "REJECTED");
        body.put("reasonCode", reasonCode);
        body.put("reason", reason);
        return body;
    }
}
