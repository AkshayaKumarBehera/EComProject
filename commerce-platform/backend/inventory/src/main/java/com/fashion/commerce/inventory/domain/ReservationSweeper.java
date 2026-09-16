package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.persistence.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Releases HELD reservations whose TTL has elapsed. Without this, an abandoned
 * checkout holds stock permanently — which during a flash sale silently sells
 * out an item that is in fact available.
 */
@Component
class ReservationSweeper {

    private final StockLevelRepository stock;
    private final StockReservationRepository reservations;

    ReservationSweeper(StockLevelRepository stock, StockReservationRepository reservations) {
        this.stock = stock; this.reservations = reservations;
    }

    @Scheduled(fixedDelayString = "${inventory.reservation.sweep-interval-ms:60000}")
    @Transactional
    public void sweep() {
        List<StockReservation> expired = reservations.findExpired(Instant.now());
        if (expired.isEmpty()) return;

        // Every status change first, then one flush, then the bulk stock
        // updates. stock.release is @Modifying(clearAutomatically = true), so
        // it detaches the whole list — marking afterwards wrote nothing, and
        // because findExpired selects on status = 'HELD' the same rows matched
        // on every subsequent sweep and had their quantity released again and
        // again. The >= guard on the update kept the column from going
        // negative, so this surfaced as other reservations' held stock
        // quietly evaporating rather than as an error.
        List<Expired> pending = expired.stream()
            .map(r -> new Expired(r.getStockLevelId(), r.getQuantity()))
            .toList();
        expired.forEach(StockReservation::expire);
        reservations.flush();

        pending.forEach(p -> stock.release(p.stockLevelId(), p.quantity()));
    }

    /** What an expired reservation was holding, captured before the context is cleared. */
    private record Expired(java.util.UUID stockLevelId, int quantity) {}
}
