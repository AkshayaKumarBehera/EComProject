-- The billing address an order was placed with, as it was at placement.
--
-- V1 created the address columns (bill_recipient_name … bill_country) but no
-- code has ever written them, and they have no phone. Express checkout uses the
-- customer's default shipping *and* default billing addresses, so the billing
-- one now has to be recorded. Like the shipping address it is a snapshot: the
-- customer editing or deleting an address-book entry later must not rewrite the
-- address an invoice was raised against.
--
-- Nullable throughout: an order placed the ordinary way supplies no billing
-- address, and inventing one by copying the shipping address would record
-- something nobody entered.

ALTER TABLE customer_order ADD COLUMN bill_phone VARCHAR(20);

-- All or nothing: an order has a billing address or it does not, never half of one.
-- Safe to add: nothing has ever written these columns, so every existing row is
-- entirely null.
ALTER TABLE customer_order ADD CONSTRAINT ck_order_billing_all_or_nothing CHECK (
    (bill_line1 IS NULL AND bill_recipient_name IS NULL AND bill_phone IS NULL
        AND bill_city IS NULL AND bill_state IS NULL AND bill_postal_code IS NULL
        AND bill_country IS NULL AND bill_line2 IS NULL)
    OR
    (bill_line1 IS NOT NULL AND bill_recipient_name IS NOT NULL AND bill_phone IS NOT NULL
        AND bill_city IS NOT NULL AND bill_state IS NOT NULL AND bill_postal_code IS NOT NULL
        AND bill_country IS NOT NULL)
);
