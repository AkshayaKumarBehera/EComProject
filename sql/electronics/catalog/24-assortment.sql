-- Electronics: one product withdrawn in Germany
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ----------------------------------------------------------- 11. assortment
-- One deliberate withdrawal, so the market assortment screen has something
-- true to show rather than a grid of uniform YES. A 20000mAh cell is over the
-- limit several carriers impose, which is exactly the kind of reason a market
-- stops selling something the rest of the world still gets.
INSERT INTO product_market (product_id, market_id, available, withdrawn_at, withdrawn_by)
SELECT p.id, m.id, false, now(), 'dev-seed'
  FROM product p, market m
 WHERE p.code = 'ELEC-PWR-BNK-004' AND m.code = 'DE'
   AND NOT EXISTS (SELECT 1 FROM product_market pm
                    WHERE pm.product_id = p.id AND pm.market_id = m.id);


COMMIT;
