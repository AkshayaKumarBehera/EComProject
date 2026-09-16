package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.ConsignmentTrackingService;
import com.fashion.commerce.sales.api.FulfilmentProcessService;
import com.fashion.commerce.sales.api.FulfilmentSignal;
import com.fashion.commerce.sales.api.FulfilmentState;
import com.fashion.commerce.sales.persistence.ConsignmentRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class DefaultConsignmentTrackingService implements ConsignmentTrackingService {

    private final ConsignmentRepository consignments;
    private final FulfilmentProcessService processes;

    DefaultConsignmentTrackingService(ConsignmentRepository consignments,
                                      FulfilmentProcessService processes) {
        this.consignments = consignments;
        this.processes = processes;
    }

    @Override
    @Transactional
    public void shipped(String consignmentCode, String carrier, String trackingId) {
        Consignment consignment = require(consignmentCode);
        consignment.track(carrier, trackingId);
        advance(consignment, List.of("ALLOCATED", "PICKED", "SHIPPED"), "shipped");
    }

    @Override
    @Transactional
    public void delivered(String consignmentCode) {
        Consignment consignment = require(consignmentCode);
        advance(consignment, List.of("DELIVERED"), "delivered");
    }

    private Consignment require(String consignmentCode) {
        Consignment consignment = consignments.findByCode(consignmentCode)
            .orElseThrow(() -> BusinessException.notFound("Consignment", consignmentCode));
        if (!consignment.isDispatched()) {
            // A partner reporting progress on something we never handed them is
            // a genuine integration fault, not a race — surfacing it as 422
            // rather than silently accepting keeps a misrouted callback visible.
            throw BusinessException.unprocessable("fulfilment.not_dispatched",
                "Consignment " + consignmentCode + " has not been dispatched");
        }
        return consignment;
    }

    /**
     * Only signals what the current state actually accepts, so a duplicate
     * callback — which every partner sends eventually — is a no-op rather than
     * an error. The idempotency key is derived from the parcel and the event,
     * so the process inbox also dedupes a genuine redelivery.
     */
    private void advance(Consignment consignment, List<String> events, String reason) {
        UUID orderId = consignment.getOrder().getId();
        UUID processId = processes.startFor(orderId);
        for (String event : events) {
            FulfilmentState current = processes.currentState(orderId).orElseThrow();
            if (current.on(event).isPresent()) {
                processes.signal(processId, new FulfilmentSignal(event,
                    "track:" + consignment.getCode() + ":" + reason + ":" + event, Map.of()));
            }
        }
    }
}
