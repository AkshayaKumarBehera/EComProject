package com.fashion.commerceapimocks.controller;

import com.fashion.commerceapimocks.repository.LogisticsMockDataProvider;
import com.fashion.commerceapimocks.repository.VendorMockDataProvider;
import com.fashion.commerceapimocks.service.MockCorrelation;
import com.fashion.commerceapimocks.service.MockResponseBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * The 3PL operator and the drop-ship vendor.
 *
 * <p>These contracts are the ones the platform's dispatchers already speak —
 * carried over from the in-process {@code DispatchSimulatorController} they
 * replace, so the adapters need no change at all, only a different
 * {@code fulfilment_partner.endpoint_url}.
 *
 * <p>Alongside the framework's scenario headers, both keep the postcode rules
 * that simulator established, so an existing test that drove a refusal by
 * shipping to a pincode ending 99 keeps working. Those rules are business
 * refusals — a 200 carrying REJECTED — which is a different thing from the
 * framework's HTTP failure scenarios, and both need to be reachable.
 */
@RestController
@Tag(name = "Fulfilment mocks", description = "3PL operator and drop-ship vendor stand-ins")
class FulfilmentMockController {

    private final MockResponseBuilder responses;
    private final LogisticsMockDataProvider logistics;
    private final VendorMockDataProvider vendor;

    FulfilmentMockController(MockResponseBuilder responses, LogisticsMockDataProvider logistics,
                             VendorMockDataProvider vendor) {
        this.responses = responses;
        this.logistics = logistics;
        this.vendor = vendor;
    }

    // ----------------------------------------------------------------- 3PL

    @Operation(summary = "3PL: book and label a shipment")
    @PostMapping("/mock/logistics/v1/shipments")
    ResponseEntity<Object> bookShipment(@RequestBody Map<String, Object> body,
                                        HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor("logistics", "shipments", request),
            () -> postcodeOf(body).endsWith("99")
                ? logistics.refusal("unserviceable_pincode",
                    "No 3PL service to pincode " + postcodeOf(body))
                : logistics.shipment(body));
    }

    @Operation(summary = "3PL: pick and pack without releasing (two-phase dispatch)")
    @PostMapping("/mock/logistics/v1/shipments/prepare")
    ResponseEntity<Object> prepareShipment(@RequestBody Map<String, Object> body,
                                           HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor("logistics", "shipments.prepare", request),
            () -> postcodeOf(body).endsWith("99")
                ? logistics.refusal("unserviceable_pincode",
                    "No 3PL service to pincode " + postcodeOf(body))
                : logistics.preparedShipment(body));
    }

    // -------------------------------------------------------------- vendor

    @Operation(summary = "Vendor: place a drop-ship purchase order")
    @PostMapping("/mock/vendor/v1/orders")
    ResponseEntity<Object> placeVendorOrder(@RequestBody Map<String, Object> body,
                                            HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor("vendor", "orders", request),
            () -> {
                String postcode = postcodeOf(body);
                if (postcode.endsWith("99")) {
                    return vendor.refusal("out_of_stock", "Vendor cannot fill this order");
                }
                // Ending 01 is the vendor that labels immediately; everything
                // else acknowledges and reports tracking later by callback.
                return vendor.acknowledgedOrder(body, postcode.endsWith("01"));
            });
    }

    @SuppressWarnings("unchecked")
    private static String postcodeOf(Map<String, Object> request) {
        Object shipTo = request.get("shipTo");
        if (!(shipTo instanceof Map<?, ?> map)) return "";
        Object postcode = ((Map<String, Object>) map).get("postalCode");
        return postcode == null ? "" : postcode.toString();
    }
}
