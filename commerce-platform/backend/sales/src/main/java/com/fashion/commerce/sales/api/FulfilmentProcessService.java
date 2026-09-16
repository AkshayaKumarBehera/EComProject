package com.fashion.commerce.sales.api;

import java.util.Optional;
import java.util.UUID;

public interface FulfilmentProcessService {

    /** Starts the process for an order. Idempotent: a second call returns the existing one. */
    UUID startFor(UUID orderId);

    /**
     * Applies an inbound event.
     *
     * @return the resulting state, or the unchanged current state when the signal
     *         was a duplicate
     * @throws com.fashion.commerce.shared.error.BusinessException if the event is
     *         not accepted in the current state
     */
    FulfilmentState signal(UUID processId, FulfilmentSignal signal);

    Optional<FulfilmentState> currentState(UUID orderId);

    /**
     * Parks the process pending an external party's report, without changing
     * its state — the order is still CONFIRMED, it is simply not ours to move
     * until a 3PL or vendor reports back. The next accepted signal resumes it
     * automatically.
     *
     * <p>Idempotent, and a no-op on a finished process.
     */
    void park(UUID processId);
}
