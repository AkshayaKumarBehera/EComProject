-- A completed in-store sale consumes both on-hand and its reservation in one
-- transaction.  CONSUMED is terminal and therefore excluded from the active
-- reservation invariant (HELD + CONFIRMED only).
ALTER TABLE stock_reservation DROP CONSTRAINT stock_reservation_status_check;
ALTER TABLE stock_reservation
    ADD CONSTRAINT stock_reservation_status_check
    CHECK (status IN ('HELD','CONFIRMED','RELEASED','EXPIRED','CONSUMED'));
