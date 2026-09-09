-- A delivery mode that cannot say when it arrives is not a delivery promise.
-- The storefront shows "arrives by <date>", and that date has to come from
-- somewhere the business controls rather than from a number in the markup.
ALTER TABLE delivery_mode
    ADD COLUMN lead_time_days INTEGER NOT NULL DEFAULT 5
        CHECK (lead_time_days BETWEEN 0 AND 60);

COMMENT ON COLUMN delivery_mode.lead_time_days IS
    'Working days from dispatch to delivery. Drives the arrival date quoted at checkout.';

UPDATE delivery_mode SET lead_time_days = 2 WHERE code = 'express';
UPDATE delivery_mode SET lead_time_days = 5 WHERE code = 'standard';
