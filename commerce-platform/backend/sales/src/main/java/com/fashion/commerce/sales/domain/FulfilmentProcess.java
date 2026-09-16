package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.FulfilmentState;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * The persisted position of one order in the fulfilment lifecycle.
 *
 * <p>State lives in the database rather than in memory, which is what lets the
 * process survive a restart: there is nothing to rebuild, because the current
 * state and its context were already committed when the last transition
 * happened. That is the property the roadmap flagged as the riskiest in Wave 2.
 */
@Entity
@Table(name = "fulfilment_process")
public class FulfilmentProcess extends BaseEntity {

    @Column(name = "order_id", nullable = false) private UUID orderId;

    @Column(name = "process_code", nullable = false, length = 60)
    private String processCode = "default-order-process";

    @Column(name = "current_state", nullable = false, length = 60)
    private String currentState = FulfilmentState.PLACED.name();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "state_data", nullable = false, columnDefinition = "jsonb")
    private String stateData = "{}";

    @Column(name = "status", nullable = false, length = 20) private String status = "RUNNING";
    @Column(name = "started_at", nullable = false) private Instant startedAt = Instant.now();
    @Column(name = "completed_at")                 private Instant completedAt;

    protected FulfilmentProcess() {}

    public FulfilmentProcess(UUID orderId, String processCode) {
        this.orderId = orderId;
        this.processCode = processCode;
    }

    public UUID getOrderId() { return orderId; }
    public String getStatus() { return status; }
    public Instant getCompletedAt() { return completedAt; }
    public FulfilmentState getCurrentState() { return FulfilmentState.valueOf(currentState); }

    public boolean isWaiting() { return "WAITING".equals(status); }

    void moveTo(FulfilmentState next) {
        this.currentState = next.name();
        if (next.isTerminal()) {
            this.status = next == FulfilmentState.CANCELLED ? "CANCELLED" : "COMPLETED";
            this.completedAt = Instant.now();
        } else {
            // Any accepted transition means the thing we were parked on has
            // reported: resume rather than requiring a separate un-park call
            // that a caller could forget, leaving a moving order marked stuck.
            this.status = "RUNNING";
        }
    }

    /**
     * Parks the process pending an outside party's report — a 3PL that has
     * taken a parcel but not scanned it out, a vendor that has acknowledged a
     * purchase order but not labelled it.
     *
     * <p>The distinction that matters operationally is between an order nobody
     * has acted on and one that is waiting on somebody else. Both sat at
     * RUNNING before this, so a stuck vendor order was indistinguishable from
     * a fresh one on any queue an operator looks at.
     *
     * <p>Idempotent, and never applied to a finished process: a terminal
     * status is the outcome, not something to park over.
     */
    void park() {
        if (!"COMPLETED".equals(status) && !"CANCELLED".equals(status)) {
            this.status = "WAITING";
        }
    }
}
