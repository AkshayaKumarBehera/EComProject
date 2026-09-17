package com.fashion.commerceapimocks.repository;

import com.fashion.commerceapimocks.fixture.MockFixtureLoader;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/**
 * 3PL-shaped bodies, matching the contract
 * {@code ThirdPartyLogisticsDispatcher} already speaks. Shapes live in
 * {@code mock-data/logistics/}.
 *
 * <p>A 3PL holds stock we already own, so it books and labels in one call:
 * {@code shipment-success} carries a carrier and an AWB. {@code shipment-prepared}
 * deliberately carries neither — that absence is what the adapter maps to
 * ACCEPTED_PENDING, so it is a property of the fixture, not an oversight.
 */
@Component
public class LogisticsMockDataProvider implements MockDataProvider {

    private static final String FIXTURE_STAGED_AT = "2025-01-01T00:00:00Z";

    private final MockFixtureLoader fixtures;

    LogisticsMockDataProvider(MockFixtureLoader fixtures) { this.fixtures = fixtures; }

    @Override
    public String integration() { return "logistics"; }

    public Map<String, Object> shipment(Map<String, Object> request) {
        String reference = String.valueOf(request.get("reference"));
        return fixtures.load(integration(), "shipment-success", Map.of(
            "shipmentId", deterministicId("3PL", reference),
            "awb", deterministicId("AWB", reference).toUpperCase(Locale.ROOT)));
    }

    public Map<String, Object> preparedShipment(Map<String, Object> request) {
        return fixtures.load(integration(), "shipment-prepared", Map.of(
            "shipmentId", deterministicId("3PL-PREP", String.valueOf(request.get("reference"))),
            "stagedAt", FIXTURE_STAGED_AT));
    }

    /** A refusal the operator answers with — a 200 carrying REJECTED, not a transport error. */
    public Map<String, Object> refusal(String reasonCode, String reason) {
        return fixtures.load(integration(), "shipment-rejected",
            Map.of("reasonCode", reasonCode, "reason", reason));
    }
}
