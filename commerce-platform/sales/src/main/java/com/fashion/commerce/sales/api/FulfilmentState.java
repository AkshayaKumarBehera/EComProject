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
    SHIPPED,
    DELIVERED,
    COMPLETED,
    CANCELLED;

    /** event name -> resulting state, per current state. */
    private static final Map<FulfilmentState, Map<String, FulfilmentState>> TRANSITIONS = Map.of(
        // A payment can be declined the instant the order is placed, so PLACED
        // must accept the failure directly rather than only via AWAITING_PAYMENT.
        PLACED,           Map.of("PAYMENT_PENDING", AWAITING_PAYMENT,
                                "PAYMENT_AUTHORIZED", CONFIRMED,
                                "PAYMENT_FAILED", PAYMENT_FAILED,
                                "CANCELLED", CANCELLED),
        AWAITING_PAYMENT, Map.of("PAYMENT_AUTHORIZED", CONFIRMED,
                                "PAYMENT_FAILED", PAYMENT_FAILED,
                                "CANCELLED", CANCELLED),
        PAYMENT_FAILED,   Map.of("PAYMENT_AUTHORIZED", CONFIRMED,
                                "CANCELLED", CANCELLED),
        CONFIRMED,        Map.of("ALLOCATED", ALLOCATED, "CANCELLED", CANCELLED),
        ALLOCATED,        Map.of("PICKED", PICKED, "CANCELLED", CANCELLED),
        // Past dispatch there is no cancelling: the parcel exists and is moving.
        // What looks like a cancellation from here is a return, which is a
        // different process with its own money movement.
        PICKED,           Map.of("SHIPPED", SHIPPED),
        SHIPPED,          Map.of("DELIVERED", DELIVERED),
        DELIVERED,        Map.of("COMPLETED", COMPLETED),
        COMPLETED,        Map.of(),
        CANCELLED,        Map.of());

    public boolean isTerminal() { return TRANSITIONS.get(this).isEmpty(); }

    public java.util.Optional<FulfilmentState> on(String eventName) {
        return java.util.Optional.ofNullable(TRANSITIONS.get(this).get(eventName));
    }

    public List<String> acceptedEvents() {
        return TRANSITIONS.get(this).keySet().stream().sorted().toList();
    }
}
