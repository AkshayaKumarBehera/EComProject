package com.fashion.commerceapimocks.repository;

import com.fashion.commerceapimocks.fixture.MockFixtureLoader;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/**
 * Drop-ship vendor bodies, matching what {@code DropShipVendorDispatcher}
 * speaks. Shapes live in {@code mock-data/vendor/}.
 *
 * <p>Two success fixtures, not one, because the difference matters: the vendor
 * owns the stock, so it usually only acknowledges the purchase order and labels
 * it later — {@code order-acknowledged} therefore has no {@code trackingId}, and
 * that absence is what the adapter maps to ACCEPTED_PENDING. Collapsing the two
 * into one fixture with an optional field would hide the asynchronous half of
 * drop-shipping.
 */
@Component
public class VendorMockDataProvider implements MockDataProvider {

    private static final String FIXTURE_ACKNOWLEDGED_AT = "2025-01-01T00:00:00Z";

    private final MockFixtureLoader fixtures;

    VendorMockDataProvider(MockFixtureLoader fixtures) { this.fixtures = fixtures; }

    @Override
    public String integration() { return "vendor"; }

    public Map<String, Object> acknowledgedOrder(Map<String, Object> request, boolean labelImmediately) {
        String reference = String.valueOf(request.get("purchaseOrderReference"));
        String vendorOrderId = deterministicId("VND", reference);

        if (!labelImmediately) {
            return fixtures.load(integration(), "order-acknowledged", Map.of(
                "vendorOrderId", vendorOrderId,
                "acknowledgedAt", FIXTURE_ACKNOWLEDGED_AT));
        }
        return fixtures.load(integration(), "order-labelled", Map.of(
            "vendorOrderId", vendorOrderId,
            "acknowledgedAt", FIXTURE_ACKNOWLEDGED_AT,
            "trackingId", deterministicId("VS", reference).toUpperCase(Locale.ROOT)));
    }

    public Map<String, Object> refusal(String reasonCode, String reason) {
        return fixtures.load(integration(), "order-rejected",
            Map.of("reasonCode", reasonCode, "reason", reason));
    }
}
