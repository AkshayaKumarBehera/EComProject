-- Electronics: products, translations and variants
--
-- Part of the Kalā Electronics store seed. See sql/README.md for run order.
-- Idempotent: every statement is guarded, so running it twice changes nothing.

BEGIN;

-- ------------------------------------------------------------- 5. products
INSERT INTO product (code, brand_id, status, tax_class_id, returnable)
SELECT p.code, b.id, 'ACTIVE', tc.id, true
  FROM (VALUES ('ELEC-HP-ANC-001'), ('ELEC-SPK-BT-002'),
               ('ELEC-EAR-TWS-003'), ('ELEC-PWR-BNK-004')) AS p(code)
  CROSS JOIN brand b
  CROSS JOIN tax_class tc
 WHERE b.code = 'voltara' AND tc.code = 'gst-electronics'
   AND NOT EXISTS (SELECT 1 FROM product e WHERE e.code = p.code);

INSERT INTO product_translation (product_id, locale, name, description)
SELECT p.id, 'en-IN', t.name, t.description
  FROM product p
  JOIN (VALUES
        ('ELEC-HP-ANC-001', 'Aurora ANC over-ear headphones',
         'Active noise cancelling, 40-hour battery, memory-foam earcups.'),
        ('ELEC-SPK-BT-002', 'Pulse portable Bluetooth speaker',
         'IPX7 water resistant, 16-hour playback, USB-C fast charge.'),
        ('ELEC-EAR-TWS-003', 'Aurora Buds wireless earbuds',
         'Six-hour buds, four charges in the case, low-latency game mode.'),
        ('ELEC-PWR-BNK-004', 'Voltara 20000mAh power bank',
         'Two USB-C PD ports, charges a laptop, cabin-baggage safe.')
       ) AS t(code, name, description) ON t.code = p.code
 WHERE NOT EXISTS (SELECT 1 FROM product_translation pt
                    WHERE pt.product_id = p.id AND pt.locale = 'en-IN');

INSERT INTO product_category (product_id, category_id)
SELECT p.id, c.id
  FROM product p
  JOIN (VALUES ('ELEC-HP-ANC-001', 'audio'), ('ELEC-SPK-BT-002', 'audio'),
               ('ELEC-EAR-TWS-003', 'audio'), ('ELEC-PWR-BNK-004', 'power-accessories')
       ) AS m(code, category) ON m.code = p.code
  JOIN category c ON c.code = m.category
 WHERE NOT EXISTS (SELECT 1 FROM product_category pc
                    WHERE pc.product_id = p.id AND pc.category_id = c.id);

-- SKUs. Colour is the only axis these vary on, and it already exists with the
-- values used here — an electronics range does not need a new axis to be real.
INSERT INTO product_variant (product_id, sku, status)
SELECT p.id, v.sku, 'ACTIVE'
  FROM product p
  JOIN (VALUES
        ('ELEC-HP-ANC-001', 'ELEC-HP-ANC-001-BLACK',  'black'),
        ('ELEC-HP-ANC-001', 'ELEC-HP-ANC-001-SILVER', 'silver'),
        ('ELEC-SPK-BT-002', 'ELEC-SPK-BT-002-BLACK',  'black'),
        ('ELEC-SPK-BT-002', 'ELEC-SPK-BT-002-BLUE',   'blue'),
        ('ELEC-EAR-TWS-003', 'ELEC-EAR-TWS-003-WHITE', 'white'),
        ('ELEC-EAR-TWS-003', 'ELEC-EAR-TWS-003-BLACK', 'black'),
        ('ELEC-PWR-BNK-004', 'ELEC-PWR-BNK-004-BLACK', 'black')
       ) AS v(code, sku, colour) ON v.code = p.code
 WHERE NOT EXISTS (SELECT 1 FROM product_variant pv WHERE pv.sku = v.sku);

INSERT INTO product_variant_axis_value (variant_id, axis_id, axis_value_id)
SELECT pv.id, a.id, av.id
  FROM product_variant pv
  JOIN (VALUES
        ('ELEC-HP-ANC-001-BLACK',  'black'), ('ELEC-HP-ANC-001-SILVER', 'silver'),
        ('ELEC-SPK-BT-002-BLACK',  'black'), ('ELEC-SPK-BT-002-BLUE',   'blue'),
        ('ELEC-EAR-TWS-003-WHITE', 'white'), ('ELEC-EAR-TWS-003-BLACK', 'black'),
        ('ELEC-PWR-BNK-004-BLACK', 'black')
       ) AS v(sku, colour) ON v.sku = pv.sku
  JOIN variant_axis a ON a.code = 'color'
  JOIN variant_axis_value av ON av.axis_id = a.id AND av.code = v.colour
 WHERE NOT EXISTS (SELECT 1 FROM product_variant_axis_value x
                    WHERE x.variant_id = pv.id AND x.axis_id = a.id);


COMMIT;
