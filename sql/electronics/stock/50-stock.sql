-- Electronics: stock in the Bengaluru DC
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ---------------------------------------------------------------- 10. stock
INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand, safety_stock)
SELECT pv.id, w.id, q.quantity, 2
  FROM product_variant pv
  JOIN product p ON p.id = pv.product_id
  JOIN (VALUES ('ELEC-HP-ANC-001', 25), ('ELEC-SPK-BT-002', 40),
               ('ELEC-EAR-TWS-003', 60), ('ELEC-PWR-BNK-004', 100)
       ) AS q(code, quantity) ON q.code = p.code
  CROSS JOIN warehouse w
 WHERE w.code = 'BLR-ELEC-DC'
   AND NOT EXISTS (SELECT 1 FROM stock_level sl
                    WHERE sl.variant_id = pv.id AND sl.warehouse_id = w.id);


COMMIT;
