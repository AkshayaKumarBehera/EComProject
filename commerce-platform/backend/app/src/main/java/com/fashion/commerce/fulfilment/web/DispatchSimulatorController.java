package com.fashion.commerce.fulfilment.web;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stands in for a real 3PL operator and a real drop-ship vendor until either
 * is contracted.
 *
 * <p>This is the other company's server, simulated in-process: the seeded
 * partner rows point {@code endpoint_url} here, so
 * {@code ThirdPartyLogisticsDispatcher} and {@code DropShipVendorDispatcher}
 * make genuine HTTP calls over the real contract rather than being bypassed
 * by a mock. Swapping in a real partner is then a data change — one
 * {@code endpoint_url} — and touches no code, which is the whole reason the
 * dispatcher port exists before any partner does.
 *
 * <p>Outcomes are driven by the destination postcode so a test can force each
 * path deterministically, the same discipline {@code StubPaymentGateway}
 * applies to amounts:
 * <ul>
 *   <li>postcode ending {@code 99} — refused (unserviceable / out of stock)</li>
 *   <li>postcode ending {@code 01} — vendor labels immediately, tracking returned inline</li>
 *   <li>anything else — accepted; a 3PL returns an AWB, a vendor acknowledges
 *       and leaves tracking to follow by callback</li>
 * </ul>
 * A random or time-driven simulator would make the refusal and
 * pending-tracking paths untestable, which are exactly the paths worth testing.
 *
 * <p>Enabled by setting {@code commerce.fulfilment.simulator.enabled=true}.
 * Off unless {@code commerce.fulfilment.simulator.enabled=true}. It answers
 * dispatches with no authentication and moves no goods, so it is turned on only
 * where that is wanted (the {@code dev} profile, local runs), and a production
 * or staging deployment refuses to start with it on.
 */
@RestController
@RequestMapping("/simulator/v1")
@ConditionalOnProperty(prefix = "commerce.fulfilment.simulator", name = "enabled",
                       havingValue = "true", matchIfMissing = false)
class DispatchSimulatorController {

    private static final Logger log = LoggerFactory.getLogger(DispatchSimulatorController.class);

    private final Environment environment;

    DispatchSimulatorController(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    void warn() {
        String name = environment.getProperty("commerce.environment.name", "");
        if ("prod".equals(name) || "staging".equals(name)
                || environment.acceptsProfiles(Profiles.of("prod", "staging"))) {
            throw new IllegalStateException(
                "commerce.fulfilment.simulator.enabled must be false in production and staging: "
                + "the simulator answers dispatches unauthenticated and moves no goods.");
        }
        log.warn("""

            ****************************************************************
            Fulfilment partner SIMULATOR is enabled. 3PL and drop-ship
            dispatches are answered in-process and no goods will move.
            Set commerce.fulfilment.simulator.enabled=false once a real
            partner endpoint is configured.
            ****************************************************************
            """);
    }

    // ------------------------------------------------------------------ 3PL

    /**
     * A 3PL books and labels in one call: it is holding stock we already own,
     * so there is nothing to confirm with anyone before assigning an AWB.
     */
    @PostMapping("/3pl/shipments")
    Map<String, Object> bookShipment(@RequestBody Map<String, Object> request) {
        String postcode = postcodeOf(request);
        if (postcode.endsWith("99")) {
            return refusal("unserviceable_pincode", "No 3PL service to pincode " + postcode);
        }
        Map<String, Object> response = new HashMap<>();
        response.put("status", "ACCEPTED");
        response.put("shipmentId", "3PL-" + shortId());
        response.put("carrier", "SimuEx Logistics");
        response.put("awb", "AWB" + shortId().toUpperCase(java.util.Locale.ROOT));
        return response;
    }

    /**
     * Pick and pack without releasing. The parcel is staged on the operator's
     * dock and carries their handle for it, but has no carrier or AWB — those
     * are assigned when it is actually released.
     */
    @PostMapping("/3pl/shipments/prepare")
    Map<String, Object> prepareShipment(@RequestBody Map<String, Object> request) {
        String postcode = postcodeOf(request);
        if (postcode.endsWith("99")) {
            return refusal("unserviceable_pincode", "No 3PL service to pincode " + postcode);
        }
        Map<String, Object> response = new HashMap<>();
        response.put("status", "ACCEPTED");
        response.put("shipmentId", "3PL-PREP-" + shortId());
        return response;
    }

    // --------------------------------------------------------------- vendor

    /**
     * A vendor is being sent a purchase order against stock we do not own, so
     * the realistic answer is an acknowledgement — it allocates and labels on
     * its own schedule and reports tracking later, which is what the
     * {@code ACCEPTED_PENDING} path in the dispatcher exists to handle.
     */
    @PostMapping("/vendor/orders")
    Map<String, Object> placeVendorOrder(@RequestBody Map<String, Object> request) {
        String postcode = postcodeOf(request);
        if (postcode.endsWith("99")) {
            return refusal("out_of_stock", "Vendor cannot fill this order");
        }
        Map<String, Object> response = new HashMap<>();
        response.put("status", "ACCEPTED");
        response.put("vendorOrderId", "VND-" + shortId());
        if (postcode.endsWith("01")) {
            response.put("carrier", "VendorShip Direct");
            response.put("trackingId", "VS" + shortId().toUpperCase(java.util.Locale.ROOT));
        }
        return response;
    }

    private static Map<String, Object> refusal(String code, String reason) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "REJECTED");
        response.put("reasonCode", code);
        response.put("reason", reason);
        return response;
    }

    @SuppressWarnings("unchecked")
    private static String postcodeOf(Map<String, Object> request) {
        Object shipTo = request.get("shipTo");
        if (!(shipTo instanceof Map<?, ?> map)) return "";
        Object postcode = ((Map<String, Object>) map).get("postalCode");
        return postcode == null ? "" : postcode.toString();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }
}
