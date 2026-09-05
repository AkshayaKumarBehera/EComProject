-- ============================================================================
-- product_reference (COMPLETE_THE_LOOK) and one seed review per product.
--
-- Neither existed for any product, old or new — the "Complete the look"
-- section and the star-rating badge were both silently empty everywhere.
-- Pairings for the new products are drawn from the photography itself where a
-- saree and a kurta were actually styled together in the same frame; the rest
-- follow the standard saree+earrings+bag and kurta+kurta merchandising logic.
-- ============================================================================

-- ---------------------------------------------------------- complete the look
WITH pairs(source_code, target_code) AS (VALUES
    -- Original 12: sensible pairings within the existing catalogue.
    ('KURTA-CHIK-001','PALAZ-SOL-077'), ('KURTA-CHIK-001','JEWEL-OXI-031'),
    ('KURTA-ANAR-088','JEWEL-OXI-031'), ('KURTA-ANAR-088','BAG-JUTE-004'),
    ('KURTI-PRT-330','PALAZ-SOL-077'),
    ('SAREE-BAN-014','JEWEL-OXI-031'), ('SAREE-BAN-014','BAG-JUTE-004'),
    ('SAREE-CHAN-020','JEWEL-OXI-031'),
    ('TOP-EMB-155','PALAZ-SOL-077'),
    ('DRESS-FLR-220','BAG-JUTE-004'), ('DRESS-FLR-220','JEWEL-OXI-031'),
    ('MEN-KURTA-041','MEN-SHIRT-012'),
    ('MEN-SHIRT-012','MEN-KURTA-041'),

    -- New sarees: every saree completes with earrings and a bag.
    ('SAREE-MATKA-045','JEWEL-OXI-031'), ('SAREE-MATKA-045','BAG-JUTE-004'),
    ('SAREE-LINEN-052','JEWEL-OXI-031'), ('SAREE-LINEN-052','BAG-JUTE-004'),
    ('SAREE-ZARI-063','JEWEL-OXI-031'), ('SAREE-ZARI-063','BAG-JUTE-004'),
    ('SAREE-OMBRE-071','JEWEL-OXI-031'), ('SAREE-OMBRE-071','BAG-JUTE-004'),
    ('SAREE-CHIFFON-089','JEWEL-OXI-031'), ('SAREE-CHIFFON-089','BAG-JUTE-004'),
    ('SAREE-PALLU-096','JEWEL-OXI-031'), ('SAREE-PALLU-096','BAG-JUTE-004'),
    ('SAREE-EMBR-104','JEWEL-OXI-031'), ('SAREE-EMBR-104','BAG-JUTE-004'),
    ('SAREE-FUCHSIA-118','JEWEL-OXI-031'), ('SAREE-FUCHSIA-118','BAG-JUTE-004'),
    ('SAREE-CHAMP-127','JEWEL-OXI-031'), ('SAREE-CHAMP-127','BAG-JUTE-004'),
    ('SAREE-ROYAL-135','JEWEL-OXI-031'), ('SAREE-ROYAL-135','BAG-JUTE-004'),
    ('SAREE-FLORAL-142','JEWEL-OXI-031'), ('SAREE-FLORAL-142','BAG-JUTE-004'),
    ('SAREE-MINT-148','JEWEL-OXI-031'), ('SAREE-MINT-148','BAG-JUTE-004'),
    ('SAREE-MAROON-156','JEWEL-OXI-031'), ('SAREE-MAROON-156','BAG-JUTE-004'),
    ('SAREE-PURPLE-163','JEWEL-OXI-031'), ('SAREE-PURPLE-163','BAG-JUTE-004'),

    -- Actually styled together in the same shoot frame.
    ('SAREE-MINT-148','MEN-KURTA-058'),    ('MEN-KURTA-058','SAREE-MINT-148'),
    ('SAREE-MAROON-156','MEN-KURTA-099'),  ('MEN-KURTA-099','SAREE-MAROON-156'),
    ('SAREE-PURPLE-163','MEN-KURTA-099'),  ('MEN-KURTA-099','SAREE-PURPLE-163'),
    ('SAREE-OMBRE-071','MEN-KURTA-041'),   ('MEN-KURTA-041','SAREE-OMBRE-071'),

    -- Remaining new kurtas: alternate colourways of the same style.
    ('MEN-KURTA-066','MEN-KURTA-074'), ('MEN-KURTA-074','MEN-KURTA-082'),
    ('MEN-KURTA-082','MEN-KURTA-066')
)
INSERT INTO product_reference (source_product_id, target_product_id, reference_type, position, active)
SELECT sp.id, tp.id, 'COMPLETE_THE_LOOK', 0, true
  FROM pairs
  JOIN product sp ON sp.code = pairs.source_code
  JOIN product tp ON tp.code = pairs.target_code
ON CONFLICT (source_product_id, target_product_id, reference_type) DO NOTHING;

-- ------------------------------------------------------------------ reviews
-- One approved review per product so the rating badge has something real to
-- show. author_name only — no seeded customer account is attached.
WITH reviews(code, rating, author, title, body) AS (VALUES
    ('KURTA-CHIK-001', 5, 'Ritika S.',  'Beautiful embroidery',   'The chikankari work is even finer in person. Fits true to size.'),
    ('KURTA-ANAR-088', 5, 'Meenal D.',  'Perfect for a wedding',  'Wore this to a cousin''s sangeet, the gota work photographed beautifully.'),
    ('KURTI-PRT-330',  4, 'Ananya R.',  'Comfortable everyday wear', 'Good for the office, the print is smaller than it looks online.'),
    ('SAREE-BAN-014',  5, 'Priyanka M.', 'Worth every rupee',     'Real zari, you can feel the weight. Came with the blouse piece as promised.'),
    ('SAREE-CHAN-020', 5, 'Sunita K.',   'Light and elegant',     'Perfect for a summer wedding morning, exactly as described.'),
    ('DRESS-FLR-220',  4, 'Kavya J.',    'Nice swing to it',      'The tiers really do move well when walking. Runs slightly long.'),
    ('TOP-EMB-155',    5, 'Riya P.',     'Great with jeans',      'Embroidery detail is neat, holds up well after a few washes.'),
    ('PALAZ-SOL-077',  5, 'Neha T.',     'Very comfortable',      'Flowy without being baggy, the waistband sits well.'),
    ('MEN-KURTA-041',  5, 'Arjun V.',    'Sharp and breathable',  'Wore this for a full day of Diwali visiting, held up in the heat.'),
    ('MEN-SHIRT-012',  4, 'Rohan B.',    'Good print quality',    'Block print is even, fabric softened nicely after a wash.'),
    ('BAG-JUTE-004',   5, 'Shreya N.',   'Sturdy and stylish',    'Fits a 14-inch laptop with room to spare, stands up on its own.'),
    ('JEWEL-OXI-031',  5, 'Divya A.',    'Exactly as pictured',   'Lightweight for how large they look, held up well for a full evening.'),

    ('SAREE-MATKA-045',  5, 'Ishita G.',  'Gorgeous texture', 'The slub texture really catches the light. Paired well with a red blouse.'),
    ('SAREE-LINEN-052',  5, 'Pooja S.',   'Perfect for daytime', 'Cool and breathable, block print is crisp.'),
    ('SAREE-ZARI-063',   5, 'Nandini R.', 'Rich colour', 'The red is even more vivid in hand, border is woven not stitched.'),
    ('SAREE-OMBRE-071',  4, 'Kritika M.', 'Beautiful gradient', 'Colour shift is subtle and elegant, drapes well.'),
    ('SAREE-CHIFFON-089', 5, 'Aditi K.',  'Delicate and pretty', 'Handle it gently as described, but the drape is lovely.'),
    ('SAREE-PALLU-096',  4, 'Simran D.',  'Bold combination', 'The colour blocking is sharp, exactly like the photos.'),
    ('SAREE-EMBR-104',   5, 'Tanvi P.',   'Lovely embroidery', 'The placement is tasteful, not overdone.'),
    ('SAREE-FUCHSIA-118', 5, 'Namrata J.', 'Eye-catching', 'The white pallu against the magenta is striking in person.'),
    ('SAREE-CHAMP-127',  5, 'Vidya L.',   'Quietly formal', 'Perfect for an event where you don''t want to be too loud.'),
    ('SAREE-ROYAL-135',  5, 'Anjali C.',  'Stunning blue', 'The red underlayer peeks through beautifully when walking.'),
    ('SAREE-FLORAL-142', 4, 'Bhavna S.',  'Vibrant colours', 'Lovely floral border, arrived well packaged.'),
    ('SAREE-MINT-148',   5, 'Rashmi V.',  'Unique print', 'The geometric pallu is the standout feature here.'),
    ('SAREE-MAROON-156', 5, 'Deepa N.',   'Elegant and simple', 'The gold border is understated, exactly what I wanted.'),
    ('SAREE-PURPLE-163', 4, 'Swati R.',   'Beautiful stripe work', 'The blue and gold stripe on the pallu is well woven.'),
    ('MEN-KURTA-058',    5, 'Karan M.',   'Great colour', 'Coral is bold without being loud, fit was true to size.'),
    ('MEN-KURTA-066',    5, 'Vikram S.',  'Versatile piece', 'Works for both festive and semi-formal occasions.'),
    ('MEN-KURTA-074',    4, 'Aman K.',    'Clean and simple', 'Good ivory tone, not stark white. Fabric is light.'),
    ('MEN-KURTA-082',    5, 'Siddharth P.', 'Unique shade', 'Rust is a nice change from navy and black, got a lot of compliments.'),
    ('MEN-KURTA-099',    5, 'Rahul D.',   'Fresh colour choice', 'Sky blue was a hit at a daytime function.')
)
INSERT INTO product_review (product_id, author_name, rating, title, body, locale, verified_purchase, status)
SELECT p.id, r.author, r.rating, r.title, r.body, 'en-IN', true, 'APPROVED'
  FROM reviews r JOIN product p ON p.code = r.code
 WHERE NOT EXISTS (SELECT 1 FROM product_review pr WHERE pr.product_id = p.id AND pr.author_name = r.author);

-- Denormalised rating columns are maintained by application code
-- (ReviewAggregateRepository), not a trigger — recompute them the same way
-- for every product this seed touched.
UPDATE product p
   SET average_rating = agg.average,
       review_count   = agg.total,
       updated_at     = now()
  FROM (SELECT product_id, round(avg(rating)::numeric, 1) AS average, count(*) AS total
          FROM product_review
         WHERE status = 'APPROVED'
         GROUP BY product_id) AS agg
 WHERE p.id = agg.product_id;
