package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.DispatchRequest;
import com.fashion.commerce.sales.api.DispatchResult;
import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import com.fashion.commerce.shared.resilience.ExternalApiResilienceProperties;
import com.fashion.commerce.shared.resilience.ResilientHttpExecutor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * The three fulfilment sources, each against its own contract.
 *
 * <p>Driven through a mocked transport rather than the in-process simulator:
 * these assert what each adapter does with a partner's answer, including the
 * answers a healthy simulator never gives (a 500, a timeout), which is the
 * half that matters when a real operator misbehaves.
 */
class FulfilmentDispatcherTest {

    private static final String ENDPOINT = "https://partner.example.com/api";

    /**
     * A real executor over real registries — these tests assert adapter
     * behaviour, so the wrapping has to be genuinely present rather than
     * stubbed, or they would stop proving the adapter still works once wrapped.
     *
     * <p>Retry is disabled here on purpose: each test asserts the adapter's
     * response to one answer, and a retrying executor would issue three
     * requests against a MockRestServiceServer expecting one. Retry has its own
     * tests in {@code ResilientHttpExecutorTest}, where it is the subject.
     */
    /**
     * Resolver that always reports "not mocked", so these tests exercise the
     * partner's own endpoint from the request — the production path. Mock
     * redirection has its own test in ExternalApiEndpointResolverTest.
     */
    static com.fashion.commerce.shared.integration.ExternalApiEndpointResolver realEndpoints() {
        return new com.fashion.commerce.shared.integration.ExternalApiEndpointResolver() {
            @Override public java.net.URI resolve(String integration) {
                throw new UnsupportedOperationException("not mocked in this test");
            }
            @Override public boolean isMocked(String integration) { return false; }
        };
    }

    static ResilientHttpExecutor executor() {
        var policy = new ExternalApiResilienceProperties();
        policy.getDefaults().setRetryEnabled(false);
        return new ResilientHttpExecutor(
            io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry.ofDefaults(),
            io.github.resilience4j.retry.RetryRegistry.ofDefaults(),
            io.github.resilience4j.bulkhead.BulkheadRegistry.ofDefaults(),
            io.github.resilience4j.timelimiter.TimeLimiterRegistry.ofDefaults(),
            policy,
            Executors.newSingleThreadScheduledExecutor());
    }

    private DispatchRequest request(String carrier, String trackingId) {
        return new DispatchRequest(UUID.randomUUID(), "CN-1001-1", "1001",
            UUID.randomUUID(), "KOL-DC",
            new DispatchRequest.PartnerEndpoint("ACME-3PL", ENDPOINT, "secret-ref"),
            new DispatchRequest.ShipTo("Ananya Sen", "9800000001", "12 Park Street", null,
                "Kolkata", "19", "700016", "IN"),
            List.of(new DispatchRequest.Line("KURTA-001-M", "Navy Kurta", 2)),
            carrier, trackingId, "dispatch:CN-1001-1");
    }

    // ------------------------------------------------------------ owned DC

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

    // ----------------------------------------------------------------- 3PL

    @Test
    @DisplayName("a 3PL books and labels in one call, returning its carrier and AWB")
    void third_party_returns_carrier_and_awb() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/shipments"))
            .andExpect(method(org.springframework.http.HttpMethod.POST))
            .andExpect(header("X-Partner-Credential-Ref", "secret-ref"))
            .andExpect(jsonPath("$.reference").value("CN-1001-1"))
            .andExpect(jsonPath("$.lines[0].sku").value("KURTA-001-M"))
            .andRespond(withSuccess("""
                {"status":"ACCEPTED","shipmentId":"3PL-abc","carrier":"SimuEx","awb":"AWB77"}
                """, MediaType.APPLICATION_JSON));

        DispatchResult result = new ThirdPartyLogisticsDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ACCEPTED);
        assertThat(result.partnerReference()).isEqualTo("3PL-abc");
        assertThat(result.carrier()).isEqualTo("SimuEx");
        assertThat(result.trackingId()).isEqualTo("AWB77");
        server.verify();
    }

    @Test
    @DisplayName("a 3PL refusal is REJECTED — the parcel will never ship from there")
    void third_party_refusal_is_rejected() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/shipments"))
            .andRespond(withSuccess("""
                {"status":"REJECTED","reasonCode":"unserviceable_pincode","reason":"No service"}
                """, MediaType.APPLICATION_JSON));

        DispatchResult result = new ThirdPartyLogisticsDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.REJECTED);
        assertThat(result.errorCode()).isEqualTo("unserviceable_pincode");
    }

    @Test
    @DisplayName("a 3PL server error is ERROR, not REJECTED — nothing was booked, so it can be retried")
    void third_party_server_error_is_retryable() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/shipments")).andRespond(withServerError());

        DispatchResult result = new ThirdPartyLogisticsDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ERROR);
        assertThat(result.errorCode()).isEqualTo("partner_unavailable");
    }

    // -------------------------------------------------------------- vendor

    @Test
    @DisplayName("a vendor that acknowledges without labelling is ACCEPTED_PENDING, not shipped")
    void vendor_without_tracking_is_pending() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/orders"))
            .andExpect(jsonPath("$.purchaseOrderReference").value("CN-1001-1"))
            // Ship-to is the customer, not us — that is what makes it drop-shipping.
            .andExpect(jsonPath("$.shipTo.name").value("Ananya Sen"))
            .andRespond(withSuccess("""
                {"status":"ACCEPTED","vendorOrderId":"VND-xyz"}
                """, MediaType.APPLICATION_JSON));

        DispatchResult result = new DropShipVendorDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ACCEPTED_PENDING);
        assertThat(result.partnerReference()).isEqualTo("VND-xyz");
        assertThat(result.trackingId()).isNull();
        server.verify();
    }

    @Test
    @DisplayName("a vendor that labels immediately is fully ACCEPTED")
    void vendor_with_tracking_is_accepted() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/orders")).andRespond(withSuccess("""
            {"status":"ACCEPTED","vendorOrderId":"VND-1","carrier":"VendorShip","trackingId":"VS9"}
            """, MediaType.APPLICATION_JSON));

        DispatchResult result = new DropShipVendorDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ACCEPTED);
        assertThat(result.trackingId()).isEqualTo("VS9");
    }

    @Test
    @DisplayName("a vendor out of stock is a business rejection the operator can re-source around")
    void vendor_out_of_stock_is_rejected() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/orders")).andRespond(withSuccess("""
            {"status":"REJECTED","reasonCode":"out_of_stock","reason":"Vendor cannot fill this order"}
            """, MediaType.APPLICATION_JSON));

        DispatchResult result = new DropShipVendorDispatcher(http, executor(), realEndpoints()).dispatch(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.REJECTED);
        assertThat(result.errorCode()).isEqualTo("out_of_stock");
    }

    // ------------------------------------------------- two-phase capability

    @Test
    @DisplayName("only a 3PL advertises two-phase dispatch — for the others the split is not real")
    void only_3pl_supports_two_phase() {
        assertThat(new OwnedDcDispatcher().supportsTwoPhaseDispatch()).isFalse();
        assertThat(new DropShipVendorDispatcher(new RestTemplate(), executor(), realEndpoints()).supportsTwoPhaseDispatch()).isFalse();
        assertThat(new ThirdPartyLogisticsDispatcher(new RestTemplate(), executor(), realEndpoints()).supportsTwoPhaseDispatch()).isTrue();
    }

    @Test
    @DisplayName("a single-step source refuses to prepare rather than pretending to stage something")
    void single_step_sources_refuse_prepare() {
        DispatchRequest request = request(null, null);

        org.assertj.core.api.Assertions
            .assertThatThrownBy(() -> new OwnedDcDispatcher().prepare(request))
            .isInstanceOf(UnsupportedOperationException.class)
            .hasMessageContaining("single step");
        org.assertj.core.api.Assertions
            .assertThatThrownBy(() -> new DropShipVendorDispatcher(new RestTemplate(), executor(), realEndpoints()).prepare(request))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("a prepared 3PL parcel is staged, not gone — no carrier or AWB yet")
    void third_party_prepare_stages_without_labelling() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(requestTo(ENDPOINT + "/shipments/prepare"))
            .andExpect(method(org.springframework.http.HttpMethod.POST))
            .andRespond(withSuccess(
                "{\"status\":\"ACCEPTED\",\"shipmentId\":\"3PL-PREP-1\"}",
                MediaType.APPLICATION_JSON));

        DispatchResult result = new ThirdPartyLogisticsDispatcher(http, executor(), realEndpoints()).prepare(request(null, null));

        assertThat(result.outcome()).isEqualTo(DispatchResult.Outcome.ACCEPTED_PENDING);
        assertThat(result.partnerReference()).isEqualTo("3PL-PREP-1");
        assertThat(result.carrier()).isNull();
        assertThat(result.trackingId()).isNull();
        server.verify();
    }

    // ------------------------------------------------------------ registry

    @Test
    @DisplayName("each mode resolves to its own dispatcher, and an unknown mode is refused")
    void registry_resolves_by_mode() {
        FulfilmentDispatcherRegistry registry = new FulfilmentDispatcherRegistry(List.of(
            new OwnedDcDispatcher(),
            new ThirdPartyLogisticsDispatcher(new RestTemplate(), executor(), realEndpoints()),
            new DropShipVendorDispatcher(new RestTemplate(), executor(), realEndpoints())));

        assertThat(registry.resolve("OWNED_DC")).isInstanceOf(OwnedDcDispatcher.class);
        assertThat(registry.resolve("THIRD_PARTY_3PL")).isInstanceOf(ThirdPartyLogisticsDispatcher.class);
        assertThat(registry.resolve("DROP_SHIP_VENDOR")).isInstanceOf(DropShipVendorDispatcher.class);
        org.assertj.core.api.Assertions
            .assertThatThrownBy(() -> registry.resolve("TELEPORT"))
            .hasMessageContaining("No dispatcher is configured");
    }
}
