-- ============================================================================
-- Product page content: copy and descriptive attributes.
--
-- Both were built and tested but never fed, so every product page rendered a
-- price, a picker and nothing else. Attributes are the EAV tier-3 facets —
-- fabric, fit, occasion, craft, care — which is also what a faceted listing
-- will filter on, so getting the option codes right here decides what the
-- filters can offer later.
-- ============================================================================

-- ------------------------------------------------------- attribute definitions
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES
    ('fabric',      'ENUM', false, false, true,  true,  10),
    ('fit',         'ENUM', false, false, true,  true,  20),
    ('occasion',    'ENUM', true,  false, true,  true,  30),
    ('craft_work',  'ENUM', true,  false, true,  true,  40),
    ('sleeve',      'ENUM', false, false, true,  false, 50),
    ('care',        'STRING', false, true,  false, false, 60),
    ('country',     'STRING', false, false, false, false, 70)
ON CONFLICT (code) DO NOTHING;

INSERT INTO attribute_definition_translation (attribute_id, locale, name)
SELECT d.id, 'en-IN', v.label
  FROM attribute_definition d
  JOIN (VALUES ('fabric','Fabric'), ('fit','Fit'), ('occasion','Occasion'),
               ('craft_work','Craft'), ('sleeve','Sleeve'), ('care','Care'),
               ('country','Country of origin')) AS v(code, label) ON v.code = d.code
ON CONFLICT DO NOTHING;

-- -------------------------------------------------------------------- options
INSERT INTO attribute_option (attribute_id, code, position)
SELECT d.id, v.code, v.pos
  FROM attribute_definition d
  JOIN (VALUES
    ('fabric','cotton',10), ('fabric','linen',20), ('fabric','silk',30),
    ('fabric','rayon',40), ('fabric','crepe',50), ('fabric','chanderi',60),
    ('fabric','jute',70), ('fabric','silver',80),
    ('fit','regular',10), ('fit','relaxed',20), ('fit','straight',30),
    ('fit','flared',40), ('fit','a-line',50),
    ('occasion','everyday',10), ('occasion','work',20), ('occasion','festive',30),
    ('occasion','wedding',40), ('occasion','casual',50),
    ('craft_work','chikankari',10), ('craft_work','gota',20), ('craft_work','block-print',30),
    ('craft_work','handloom',40), ('craft_work','zari',50), ('craft_work','embroidery',60),
    ('craft_work','oxidised',70),
    ('sleeve','three-quarter',10), ('sleeve','full',20), ('sleeve','short',30),
    ('sleeve','sleeveless',40)
  ) AS v(attr, code, pos) ON v.attr = d.code
ON CONFLICT (attribute_id, code) DO NOTHING;

INSERT INTO attribute_option_translation (option_id, locale, label)
SELECT o.id, 'en-IN', initcap(replace(o.code, '-', ' '))
  FROM attribute_option o
ON CONFLICT DO NOTHING;

-- ---------------------------------------------- which attributes each category asks for
-- Drives validation at publish time: a kurta without a fabric is a listing that
-- cannot be filtered and a page that cannot answer the most common question.
INSERT INTO category_attribute (category_id, attribute_id, mandatory, position)
SELECT c.id, d.id, false, d.position
  FROM category c
  CROSS JOIN attribute_definition d
 WHERE c.code IN ('clothing-women', 'clothing-men')
   AND d.code IN ('fabric','fit','occasion','craft_work','sleeve','care','country')
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------------- option values
INSERT INTO product_attribute_value (product_id, attribute_id, option_id, position)
SELECT p.id, d.id, o.id, 0
  FROM (VALUES
    ('KURTA-CHIK-001','fabric','cotton'),      ('KURTA-CHIK-001','fit','straight'),
    ('KURTA-CHIK-001','occasion','everyday'),  ('KURTA-CHIK-001','occasion','work'),
    ('KURTA-CHIK-001','craft_work','chikankari'), ('KURTA-CHIK-001','sleeve','three-quarter'),
    ('KURTA-ANAR-088','fabric','silk'),        ('KURTA-ANAR-088','fit','flared'),
    ('KURTA-ANAR-088','occasion','festive'),   ('KURTA-ANAR-088','occasion','wedding'),
    ('KURTA-ANAR-088','craft_work','gota'),    ('KURTA-ANAR-088','sleeve','full'),
    ('KURTI-PRT-330','fabric','rayon'),        ('KURTI-PRT-330','fit','straight'),
    ('KURTI-PRT-330','occasion','everyday'),   ('KURTI-PRT-330','sleeve','three-quarter'),
    ('SAREE-BAN-014','fabric','silk'),         ('SAREE-BAN-014','occasion','wedding'),
    ('SAREE-BAN-014','craft_work','zari'),     ('SAREE-BAN-014','craft_work','handloom'),
    ('SAREE-CHAN-020','fabric','chanderi'),    ('SAREE-CHAN-020','occasion','festive'),
    ('SAREE-CHAN-020','craft_work','handloom'),
    ('PALAZ-SOL-077','fabric','crepe'),        ('PALAZ-SOL-077','fit','relaxed'),
    ('PALAZ-SOL-077','occasion','work'),
    ('TOP-EMB-155','fabric','cotton'),         ('TOP-EMB-155','fit','regular'),
    ('TOP-EMB-155','occasion','casual'),       ('TOP-EMB-155','craft_work','embroidery'),
    ('TOP-EMB-155','sleeve','short'),
    ('DRESS-FLR-220','fabric','rayon'),        ('DRESS-FLR-220','fit','a-line'),
    ('DRESS-FLR-220','occasion','casual'),     ('DRESS-FLR-220','sleeve','sleeveless'),
    ('MEN-KURTA-041','fabric','linen'),        ('MEN-KURTA-041','fit','regular'),
    ('MEN-KURTA-041','occasion','festive'),    ('MEN-KURTA-041','sleeve','full'),
    ('MEN-SHIRT-012','fabric','cotton'),       ('MEN-SHIRT-012','fit','regular'),
    ('MEN-SHIRT-012','occasion','casual'),     ('MEN-SHIRT-012','craft_work','block-print'),
    ('MEN-SHIRT-012','sleeve','full'),
    ('BAG-JUTE-004','fabric','jute'),          ('BAG-JUTE-004','occasion','everyday'),
    ('JEWEL-OXI-031','fabric','silver'),       ('JEWEL-OXI-031','occasion','festive'),
    ('JEWEL-OXI-031','craft_work','oxidised')
  ) AS v(product, attr, opt)
  JOIN product p ON p.code = v.product
  JOIN attribute_definition d ON d.code = v.attr
  JOIN attribute_option o ON o.attribute_id = d.id AND o.code = v.opt
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------------- string values
-- Legal Metrology requires country of origin on every listed article, so this
-- is a compliance field rather than a nice-to-have.
INSERT INTO product_attribute_value (product_id, attribute_id, string_value, locale, position)
SELECT p.id, d.id, 'India', NULL, 0
  FROM product p, attribute_definition d WHERE d.code = 'country'
ON CONFLICT DO NOTHING;

INSERT INTO product_attribute_value (product_id, attribute_id, string_value, locale, position)
SELECT p.id, d.id, v.care, 'en-IN', 0
  FROM (VALUES
    ('KURTA-CHIK-001','Hand wash cold separately. Do not bleach. Dry in shade.'),
    ('KURTA-ANAR-088','Dry clean only. Store folded with the gota work inside.'),
    ('KURTI-PRT-330','Machine wash gentle. Wash dark colours separately.'),
    ('SAREE-BAN-014','Dry clean only. Wrap in muslin and refold every few months.'),
    ('SAREE-CHAN-020','Dry clean recommended. Iron on low heat.'),
    ('PALAZ-SOL-077','Machine wash cold. Tumble dry low.'),
    ('TOP-EMB-155','Hand wash cold. Iron on the reverse to protect the embroidery.'),
    ('DRESS-FLR-220','Machine wash gentle. Line dry.'),
    ('MEN-KURTA-041','Machine wash cold. Linen softens with every wash.'),
    ('MEN-SHIRT-012','Wash separately for the first three washes. Block prints bleed.'),
    ('BAG-JUTE-004','Spot clean only. Keep away from prolonged damp.'),
    ('JEWEL-OXI-031','Wipe with a soft dry cloth. Keep away from perfume and water.')
  ) AS v(product, care)
  JOIN product p ON p.code = v.product
  JOIN attribute_definition d ON d.code = 'care'
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------- copy
UPDATE product_translation t SET summary = v.summary, description = v.description
  FROM (VALUES
    ('KURTA-CHIK-001',
     'Hand-embroidered Lucknawi chikankari on breathable cotton.',
     'Chikankari is shadow work: the thread is laid on the reverse so the pattern surfaces softly through the cloth. This kurta is embroidered by hand in Lucknow, which is why no two panels sit quite alike. Cut straight through the body with a side slit, in a cotton light enough for a long day.'),
    ('KURTA-ANAR-088',
     'Floor-sweeping anarkali with gota patti at the yoke and hem.',
     'The anarkali silhouette gathers at the empire line and falls in a full circle, which is what gives it the movement. Gota patti — flattened gold ribbon, folded and stitched down by hand — traces the yoke and the hem. Cut for festive wear, and heavy enough to hold its shape without a can-can.'),
    ('KURTI-PRT-330',
     'An easy printed rayon kurti for the working week.',
     'Rayon drapes closer to the body than cotton and creases far less, which is what makes this one hold up from morning to evening. Straight cut, side slits, and a print scaled small enough to read as texture across a room.'),
    ('SAREE-BAN-014',
     'Handwoven Banarasi silk with real zari.',
     'Woven on a pit loom in Varanasi, where a saree of this density takes several weeks on the loom. The zari is metallic thread wound on a silk core, brocaded rather than printed, so the motifs stand slightly proud of the ground. Comes with an unstitched blouse piece.'),
    ('SAREE-CHAN-020',
     'Featherweight Chanderi cotton with a quiet sheen.',
     'Chanderi is woven from unbleached yarn that keeps its natural glaze, which is where the transparency and the shine both come from. Light enough for a long Indian summer, formal enough for a wedding morning.'),
    ('PALAZ-SOL-077',
     'Wide-leg crepe palazzo with a flat waistband.',
     'Crepe holds a fluid line without clinging, so the leg falls straight from the hip instead of collapsing. Flat front waistband with elastic set into the back only, which keeps the silhouette clean under a tucked-in top.'),
    ('TOP-EMB-155',
     'Cotton top with hand-embroidered placket detail.',
     'A short top in mid-weight cotton with a round neck and a placket picked out in matching thread. Cut regular through the body so it works over both palazzos and jeans.'),
    ('DRESS-FLR-220',
     'Tiered midi in a soft floral, cut to move.',
     'Three tiers, each gathered a little fuller than the one above, which is what gives the skirt its swing. Sleeveless with a lined bodice, in a rayon blend that stays cool.'),
    ('MEN-KURTA-041',
     'Linen-blend nehru kurta with a mandarin collar.',
     'A linen blend gets the texture and breathability of pure linen while creasing far less. Mandarin collar, half placket with shell buttons, and a straight hem cut to sit just below the hip.'),
    ('MEN-SHIRT-012',
     'Hand block printed cotton, one wooden block at a time.',
     'Each colour in this print is a separate carved block, registered by eye and struck by hand, so slight overlaps are the signature of the process rather than a flaw. Full sleeves, regular fit, in a cotton that softens with washing.'),
    ('BAG-JUTE-004',
     'Structured jute tote with vegetable-tanned leather handles.',
     'Jute is coarse, strong and grown without much water, which is why it has carried grain in India for centuries and works just as well for a laptop and a lunch. Leather handles, cotton lining, and a base firm enough that it stands on its own.'),
    ('JEWEL-OXI-031',
     'Oxidised silver jhumkas with a fine granulated dome.',
     'Oxidising darkens the recesses and leaves the raised work bright, which is what makes the granulation read from a distance. Light enough on the ear for a full evening, on a hook that sits flush.')
  ) AS v(code, summary, description)
  JOIN product p ON p.code = v.code
 WHERE t.product_id = p.id AND t.locale = 'en-IN';
