-- The promotion policy of a cart line becomes part of the line.
--
-- V56 put a resolved price's promotion policy onto CartEntry as a @Transient
-- field: set during pricing, read moments later by the promotion stage, never
-- written down. That works only because the calculation pipeline always prices
-- before it discounts, in a single in-memory pass. Nothing enforced that, and
-- nothing tested it.
--
-- The first code path that applies a voucher to a cart loaded from the database
-- without re-pricing it first would read the field's default — ALLOW_PROMOTIONS
-- — and stack a cart voucher on top of a contract price or a negotiated
-- override, discounting an agreed price twice. The suppression that exists to
-- prevent exactly that would be silently absent, and the totals would still
-- look plausible.
--
-- Persisting it removes the ordering dependency: a line that was priced under
-- NO_PROMOTIONS still says so after a round trip.
ALTER TABLE cart_entry
    ADD COLUMN promotion_policy VARCHAR(40) NOT NULL DEFAULT 'ALLOW_PROMOTIONS'
        CHECK (promotion_policy IN ('ALLOW_PROMOTIONS','NO_PROMOTIONS','SELECTED_PROMOTIONS_ONLY'));

-- Existing lines keep the permissive default, which is what they were actually
-- calculated under: rules and overrides did not exist before V60, so every
-- price in flight came from a price list, and the only lists able to restrict
-- promotions were the ones V60 converted away. Nothing in flight can have been
-- NO_PROMOTIONS, so this backfill states a fact rather than guessing one.

COMMENT ON COLUMN cart_entry.promotion_policy IS
    'Copied from the resolved price. Persisted so promotion suppression survives a '
    'reload and does not depend on pricing having run first in the same pass.';
