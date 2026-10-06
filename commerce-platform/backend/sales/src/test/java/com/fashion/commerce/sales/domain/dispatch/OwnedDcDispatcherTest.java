package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.DispatchRequest;
import com.fashion.commerce.sales.api.DispatchResult;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The platform's own warehouses, and the registry that picks a dispatcher by
 * mode. The external sources (3PL courier, drop-ship vendor) live in the
 * 3PIntegration module and are tested there.
 */
class OwnedDcDispatcherTest {

    private DispatchRequest request(String carrier, String trackingId) {
        return new DispatchRequest(UUID.randomUUID(), "CN-1001-1", "1001",
            UUID.randomUUID(), "KOL-DC",
            new DispatchRequest.PartnerEndpoint("ACME-3PL", "https://partner.example.com/api", "secret-ref"),
            new DispatchRequest.ShipTo("Ananya Sen", "9800000001", "12 Park Street", null,
                "Kolkata", "19", "700016", "IN"),
            List.of(new DispatchRequest.Line("KURTA-001-M", "Navy Kurta", 2)),
            carrier, trackingId, "dispatch:CN-1001-1");
    }

    @Test
    @DisplayName("an owned DC dispatches with the operator's own courier booking, no external call")
    void owned_dc_uses_the_operators_booking() {
        FulfilmentDispatcher dispatcher = new OwnedDcDispatcher();

        DispatchResult result = dispatcher.dispatch(request("BlueDart", "BD123456"));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ACCEPTED);
        assertThat(result.carrier()).isEqualTo("BlueDart");
        assertThat(result.trackingId()).isEqualTo("BD123456");
        assertThat(result.partnerReference()).isEqualTo("PL-CN-1001-1");
    }

    @Test
    @DisplayName("an owned DC refuses to dispatch without a carrier — nothing would be trackable")
    void owned_dc_requires_a_carrier() {
        DispatchResult result = new OwnedDcDispatcher().dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.REJECTED);
        assertThat(result.errorCode()).isEqualTo("carrier_required");
    }

    @Test
    @DisplayName("a repeated owned-DC dispatch replays the first outcome rather than booking twice")
    void owned_dc_is_idempotent() {
        FulfilmentDispatcher dispatcher = new OwnedDcDispatcher();
        DispatchRequest first = request("BlueDart", "BD1");

        DispatchResult one = dispatcher.dispatch(first);
        DispatchResult two = dispatcher.dispatch(request("Delhivery", "DL9"));  // same idempotency key

        assertThat(two.carrier()).isEqualTo(one.carrier()).isEqualTo("BlueDart");
        assertThat(two.trackingId()).isEqualTo("BD1");
    }

    @Test
    @DisplayName("an owned DC is single-step: no two-phase dispatch, and prepare is refused")
    void owned_dc_is_single_step() {
        assertThat(new OwnedDcDispatcher().supportsTwoPhaseDispatch()).isFalse();
        assertThatThrownBy(() -> new OwnedDcDispatcher().prepare(request(null, null)))
            .isInstanceOf(UnsupportedOperationException.class)
            .hasMessageContaining("single step");
    }

    /** Stands in for an external source: the registry only needs its mode. */
    private static FulfilmentDispatcher dispatcherFor(String mode) {
        return new FulfilmentDispatcher() {
            @Override public String mode() { return mode; }
            @Override public DispatchResult dispatch(DispatchRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Test
    @DisplayName("each mode resolves to its own dispatcher, and an unknown mode is refused")
    void registry_resolves_by_mode() {
        FulfilmentDispatcher thirdParty = dispatcherFor("THIRD_PARTY_3PL");
        FulfilmentDispatcher vendor = dispatcherFor("DROP_SHIP_VENDOR");
        FulfilmentDispatcherRegistry registry = new FulfilmentDispatcherRegistry(List.of(
            new OwnedDcDispatcher(), thirdParty, vendor));

        assertThat(registry.resolve("OWNED_DC")).isInstanceOf(OwnedDcDispatcher.class);
        assertThat(registry.resolve("THIRD_PARTY_3PL")).isSameAs(thirdParty);
        assertThat(registry.resolve("drop_ship_vendor")).isSameAs(vendor);
        assertThatThrownBy(() -> registry.resolve("TELEPORT"))
            .hasMessageContaining("No dispatcher is configured");
    }
}
