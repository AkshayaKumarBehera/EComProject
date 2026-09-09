-- An email address on the cart, which is what makes guest checkout possible.
--
-- A guest has no account, so there is nowhere else to keep the one address the
-- order confirmation and dispatch notice have to go to. It is captured before
-- the order exists because a customer who abandons after paying still needs to
-- be told what happened.
--
-- Deliberately not validated as unique or verified: it is a contact address for
-- one order, not an identity. Treating it as an identity is how a guest checkout
-- quietly becomes an account takeover vector.
ALTER TABLE cart ADD COLUMN guest_email VARCHAR(255);

COMMENT ON COLUMN cart.guest_email IS
    'Contact address for a guest order. Not an identity, not verified, not unique.';
