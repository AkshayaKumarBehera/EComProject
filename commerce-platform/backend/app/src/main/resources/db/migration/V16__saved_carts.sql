-- Saved carts: a basket a customer deliberately set aside to come back to.
--
-- Modelled as a status rather than a flag on an otherwise-active cart, because
-- the two behave differently in the one place it matters: 'current' means the
-- cart the session is showing, and a cart the customer parked months ago must
-- never answer to that. Keeping it ACTIVE with a save_time column would put
-- every saved cart back in the running for the session cart.
ALTER TABLE cart DROP CONSTRAINT cart_status_check;
ALTER TABLE cart ADD CONSTRAINT cart_status_check
    CHECK (status IN ('ACTIVE','SAVED','MERGED','ABANDONED','ORDERED'));

ALTER TABLE cart ADD COLUMN name        VARCHAR(255);
ALTER TABLE cart ADD COLUMN description VARCHAR(255);
ALTER TABLE cart ADD COLUMN saved_at    TIMESTAMPTZ;

-- A customer cannot have two saved carts under one name. Without this, "Diwali
-- shopping" saved twice gives two indistinguishable entries in a list whose
-- entire purpose is for a person to recognise which basket is which.
-- Partial, so it constrains only saved carts and ignores the unnamed ones.
CREATE UNIQUE INDEX uq_cart_saved_name
    ON cart (customer_id, lower(name))
    WHERE status = 'SAVED' AND name IS NOT NULL;

CREATE INDEX idx_cart_saved ON cart (customer_id, saved_at DESC)
    WHERE status = 'SAVED';

COMMENT ON COLUMN cart.saved_at IS
    'When the customer set this basket aside. Null on every cart that is not SAVED.';
