-- Delivery addresses for carts, including carts that have no customer behind them.
--
-- A guest checkout has to capture where the parcel goes before there is anybody
-- to own the address. The column was NOT NULL because until now every address
-- arrived through the address book, which is customer-scoped by construction.
--
-- A detached row (customer_id IS NULL) is deliberately NOT an address-book
-- entry: AccountService filters on customer_id, so these can never surface in
-- anyone's saved addresses, and they are deleted with the cart link rather than
-- lingering as orphans.
ALTER TABLE address ALTER COLUMN customer_id DROP NOT NULL;

-- The existing index covers the owned rows. This one exists for the sweep that
-- reclaims detached addresses left behind by abandoned guest carts.
CREATE INDEX idx_address_detached ON address (created_at) WHERE customer_id IS NULL;

-- A guest cart is reached by an unguessable token rather than by its id: the
-- token IS the credential, since there is no session and no account to check it
-- against. 64 hex characters of it, so it cannot be walked.
COMMENT ON COLUMN cart.guest_token IS
    'Anonymous-cart credential (256-bit random, hex). Whoever holds it holds the cart.';
