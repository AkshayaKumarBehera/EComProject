-- Apparel: brands and the colour axis
--
-- Part of the Kalā Apparel store seed. See sql/README.md for run order.
-- Idempotent: safe to re-run against an existing database.

BEGIN;

INSERT INTO brand (code, name) VALUES
  ('aranya','Aranya'), ('meher','Meher'), ('rivaaz','Rivaaz'), ('kala-studio','Kalā Studio')
ON CONFLICT (code) DO NOTHING;

-- Colour axis, so listing tiles can show swatches.
INSERT INTO variant_axis (code, position) VALUES ('color', 10) ON CONFLICT (code) DO NOTHING;
INSERT INTO variant_axis_value (axis_id, code, position)
SELECT a.id, v.code, v.pos FROM variant_axis a,
  (VALUES ('navy-blue',10),('off-white',20),('maroon',30),('mustard',40),
          ('teal',50),('black',60)) AS v(code,pos)
 WHERE a.code = 'color'
ON CONFLICT (axis_id, code) DO NOTHING;

COMMIT;
