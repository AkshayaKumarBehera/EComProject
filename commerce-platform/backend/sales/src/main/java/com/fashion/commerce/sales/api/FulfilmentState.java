package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.Map;

/**
 * The order fulfilment lifecycle, as an explicit transition table.
 *
 * <p>A table rather than scattered {@code if} statements: it is the whole
 * contract, it can be read in one screen, and an illegal transition is rejected
 * by construction instead of by whoever remembered to check. SAP expressed the
 * same thing as a BPMN-ish XML process; this is the same idea without the engine.
 */
public enum FulfilmentState {

    PLACED,
    AWAITING_PAYMENT,
    PAYMENT_FAILED,
    CONFIRMED,
    ALLOCATED,
    PICKED,
    READY_FOR_PICKUP,
    PICKED_UP,
    SHIPPED,
    DELIVERED,
    COMPLETED,
    CANCELLED;

    /**
     * event name -> resulting state, per current state.
     *
     * <p>{@code Map.ofEntries} rather than {@code Map.of}: the latter stops at
     * ten pairs, and the pickup states took this table past that.
     */
    private static final Map<FulfilmentState, Map<String, FulfilmentState>> TRANSITIONS = Map.ofEntries(
        // A payment can be declined the instant the order is placed, so PLACED
        // must accept the failure directly rather than only via AWAITING_PAYMENT.
        Map.entry(PLACED,           Map.of("PAYMENT_PENDING", AWAITING_PAYMENT,
                                           "PAYMENT_AUTHORIZED", CONFIRMED,
                                           "PAYMENT_FAILED", PAYMENT_FAILED,
                                           "CANCELLED", CANCELLED)),
        Map.entry(AWAITING_PAYMENT, Map.of("PAYMENT_AUTHORIZED", CONFIRMED,
                                           "PAYMENT_FAILED", PAYMENT_FAILED,
                                           "CANCELLED", CANCELLED)),
        Map.entry(PAYMENT_FAILED,   Map.of("PAYMENT_AUTHORIZED", CONFIRMED,
                                           "CANCELLED", CANCELLED)),
        Map.entry(CONFIRMED,        Map.of("ALLOCATED", ALLOCATED, "CANCELLED", CANCELLED)),
        Map.entry(ALLOCATED,        Map.of("PICKED", PICKED, "CANCELLED", CANCELLED)),
        // Past dispatch there is no cancelling: the parcel exists and is moving.
        // What looks like a cancellation from here is a return, which is a
        // different process with its own money movement.
        Map.entry(PICKED,           Map.of("SHIPPED", SHIPPED, "READY_FOR_PICKUP", READY_FOR_PICKUP)),
        Map.entry(READY_FOR_PICKUP, Map.of("PICKED_UP", PICKED_UP)),
        Map.entry(PICKED_UP,        Map.of("COMPLETED", COMPLETED)),
        Map.entry(SHIPPED,          Map.of("DELIVERED", DELIVERED)),
        Map.entry(DELIVERED,        Map.of("COMPLETED", COMPLETED)),
        Map.entry(COMPLETED,        Map.of()),
        Map.entry(CANCELLED,        Map.of()));

    public boolean isTerminal() { return TRANSITIONS.get(this).isEmpty(); }

    public java.util.Optional<FulfilmentState> on(String eventName) {
        return java.util.Optional.ofNullable(TRANSITIONS.get(this).get(eventName));
    }

    public List<String> acceptedEvents() {
        return TRANSITIONS.get(this).keySet().stream().sorted().toList();
    }
}
