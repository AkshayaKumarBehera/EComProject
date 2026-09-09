package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.persistence.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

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
        for (StockReservation r : reservations.findExpired(Instant.now())) {
            stock.release(r.getStockLevelId(), r.getQuantity());
            r.expire();
        }
    }
}
