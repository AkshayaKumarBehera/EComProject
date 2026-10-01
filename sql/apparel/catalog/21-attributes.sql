-- ============================================================================
-- Seed: apparel attribute vocabulary  (Tier-3 descriptive facets)
--
-- These are the attribute DEFINITIONS and their enum OPTIONS - the vocabulary
-- merchandisers pick from, and the source of truth for search facets.
--
-- Tier reminder (see migration-brief-reconciliation.md §4):
--   Tier 1  size / colour        -> variant_axis (NOT here - see below)
--   Tier 2  brand/collection/
--           gender/age/season    -> columns on product (NOT here)
--   Tier 3  everything below     -> attribute_definition + product_attribute_value
--
-- Vocabulary is India-market specific on purpose: a generic Western apparel
-- taxonomy has no Chanderi, no Bandhani, no dupatta, and no kurta lengths -
-- which would make the facets useless for the actual catalogue.
--
-- Assign these to categories via category_attribute; a Saree and a Sneaker
-- deliberately expose different subsets.
-- ============================================================================

-- ---------------------------------------------------------------- helper
-- Each block: one attribute_definition, then its attribute_option rows.
-- facetable=TRUE means it appears as a search facet (drives ES aggregations).

-- ============================ FABRIC ========================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('fabric', 'ENUM', false, false, true, true, 10);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('cotton',10),('linen',20),('silk',30),('georgette',40),('chiffon',50),
         ('crepe',60),('rayon',70),('viscose',80),('denim',90),('wool',100),
         ('velvet',110),('satin',120),('net',130),('organza',140),('khadi',150),
         ('chanderi',160),('banarasi-silk',170),('tussar-silk',180),('muslin',190),
         ('polyester',200),('modal',210),('lycra-blend',220),('jute',230),('corduroy',240)
 ) AS v(code,pos)
WHERE d.code='fabric';

-- ============================ FIT ===========================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('fit', 'ENUM', false, false, true, true, 20);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('regular',10),('slim',20),('relaxed',30),('oversized',40),('skinny',50),
         ('straight',60),('bootcut',70),('flared',80),('a-line',90),('bodycon',100),
         ('tapered',110),('wide-leg',120),('anarkali',130),('sheath',140)
 ) AS v(code,pos)
WHERE d.code='fit';

-- ============================ OCCASION ======================================
-- Highest-value facet in Indian fashion: shoppers browse by event, not category.
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('occasion', 'ENUM', true, false, true, true, 30);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('casual',10),('formal',20),('workwear',30),('party',40),('festive',50),
         ('wedding',60),('mehendi',70),('sangeet',80),('puja',90),('lounge',100),
         ('sports',110),('beach',120),('travel',130),('daily-ethnic',140)
 ) AS v(code,pos)
WHERE d.code='occasion';

-- ============================ PATTERN =======================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('pattern', 'ENUM', false, false, true, true, 40);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('solid',10),('printed',20),('striped',30),('checked',40),('floral',50),
         ('geometric',60),('abstract',70),('polka-dot',80),('colourblock',90),
         ('embroidered',100),('embellished',110),('tie-dye',120),('ombre',130),
         ('animal-print',140),('paisley',150)
 ) AS v(code,pos)
WHERE d.code='pattern';

-- ============================ WORK / CRAFT ==================================
-- Traditional craft technique. Has no Western equivalent and is a primary
-- purchase driver for ethnic wear, so it earns its own facet.
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('craft_work', 'ENUM', true, false, true, true, 50);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('zari',10),('zardozi',20),('chikankari',30),('kantha',40),('phulkari',50),
         ('mirror-work',60),('sequin',70),('thread-work',80),('block-print',90),
         ('bandhani',100),('ikat',110),('batik',120),('gota-patti',130),
         ('aari',140),('applique',150),('none',999)
 ) AS v(code,pos)
WHERE d.code='craft_work';

-- ============================ SLEEVE LENGTH =================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('sleeve_length', 'ENUM', false, false, true, false, 60);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('sleeveless',10),('cap-sleeve',20),('short-sleeve',30),('elbow-length',40),
         ('three-quarter',50),('full-sleeve',60),('extra-long',70)
 ) AS v(code,pos)
WHERE d.code='sleeve_length';

-- ============================ NECKLINE ======================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('neckline', 'ENUM', false, false, true, false, 70);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('round-neck',10),('v-neck',20),('boat-neck',30),('collared',40),
         ('mandarin-collar',50),('halter',60),('off-shoulder',70),('square-neck',80),
         ('sweetheart',90),('keyhole',100),('high-neck',110)
 ) AS v(code,pos)
WHERE d.code='neckline';

-- ============================ GARMENT LENGTH ================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('garment_length', 'ENUM', false, false, true, false, 80);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('crop',10),('waist-length',20),('hip-length',30),('mini',40),('knee-length',50),
         ('midi',60),('calf-length',70),('ankle-length',80),('maxi',90),('floor-length',100)
 ) AS v(code,pos)
WHERE d.code='garment_length';

-- ============================ RISE (bottoms) ================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('rise', 'ENUM', false, false, true, false, 90);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('low-rise',10),('mid-rise',20),('high-rise',30)
 ) AS v(code,pos)
WHERE d.code='rise';

-- ============================ CARE ==========================================
-- Not facetable: nobody filters by wash instructions. PDP spec content only.
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('care_instruction', 'ENUM', true, false, false, false, 100);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('machine-wash-cold',10),('machine-wash-warm',20),('hand-wash',30),
         ('dry-clean-only',40),('do-not-bleach',50),('tumble-dry-low',60),
         ('line-dry',70),('iron-low',80),('iron-medium',90),('do-not-iron',100),
         ('wash-dark-separately',110)
 ) AS v(code,pos)
WHERE d.code='care_instruction';

-- ============================ SUSTAINABILITY ================================
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, position)
VALUES ('sustainability', 'ENUM', true, false, true, true, 110);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('organic-cotton',10),('recycled-fabric',20),('handloom',30),
         ('natural-dye',40),('vegan',50),('fair-trade',60),('gots-certified',70)
 ) AS v(code,pos)
WHERE d.code='sustainability';

-- ============================ NON-ENUM SPECS ================================
-- Free/numeric attributes: PDP spec table, mostly not facets.
INSERT INTO attribute_definition (code, data_type, multi_valued, localized, facetable, searchable, unit, position) VALUES
  ('country_of_origin', 'STRING',  false, false, true,  false, NULL,   200),
  ('manufacturer_name', 'STRING',  false, false, false, true,  NULL,   210),
  ('net_quantity',      'STRING',  false, false, false, false, NULL,   220),
  ('fabric_weight',     'NUMBER',  false, false, false, false, 'GSM',  230),
  ('number_of_pieces',  'NUMBER',  false, false, true,  false, NULL,   240),
  ('is_reversible',     'BOOLEAN', false, false, false, false, NULL,   250),
  ('is_stretchable',    'BOOLEAN', false, false, true,  false, NULL,   260),
  ('transparency',      'ENUM',    false, false, false, false, NULL,   270),
  ('style_note',        'STRING',  false, true,  false, false, NULL,   280);

INSERT INTO attribute_option (attribute_id, code, position)
SELECT id, v.code, v.pos FROM attribute_definition d,
 (VALUES ('opaque',10),('semi-sheer',20),('sheer',30)) AS v(code,pos)
WHERE d.code='transparency';

-- NOTE: country_of_origin, manufacturer_name and net_quantity are not merchandising
-- niceties - they are mandatory disclosures under India's Legal Metrology
-- (Packaged Commodities) Rules for goods sold online. Treat as required in the
-- category attribute template for every physical product.

-- ============================================================================
-- VARIANT AXES (Tier 1) - separate from the above by design.
-- Size vocabularies differ per category, which is why size VALUES are seeded
-- per axis rather than as one global list.
-- ============================================================================

INSERT INTO variant_axis (code, position) VALUES ('color', 10), ('size', 20);

-- colour: swatch media attaches later via variant_axis_value.swatch handling
INSERT INTO variant_axis_value (axis_id, code, position)
SELECT id, v.code, v.pos FROM variant_axis a,
 (VALUES ('black',10),('white',20),('off-white',30),('beige',40),('grey',50),
         ('navy-blue',60),('blue',70),('teal',80),('green',90),('olive',100),
         ('yellow',110),('mustard',120),('orange',130),('rust',140),('red',150),
         ('maroon',160),('pink',170),('fuchsia',180),('purple',190),('lavender',200),
         ('brown',210),('gold',220),('silver',230),('multicolour',240)
 ) AS v(code,pos)
WHERE a.code='color';

-- size: alpha + Indian numeric (women's 30-46 bust, men's 36-46 chest) + footwear IND
INSERT INTO variant_axis_value (axis_id, code, position)
SELECT id, v.code, v.pos FROM variant_axis a,
 (VALUES ('XXS',10),('XS',20),('S',30),('M',40),('L',50),('XL',60),('XXL',70),('3XL',80),('4XL',90),('5XL',100),
         ('IN-30',200),('IN-32',210),('IN-34',220),('IN-36',230),('IN-38',240),
         ('IN-40',250),('IN-42',260),('IN-44',270),('IN-46',280),
         ('UK-6',300),('UK-8',310),('UK-10',320),('UK-12',330),('UK-14',340),('UK-16',350),
         ('FT-IND-3',400),('FT-IND-4',410),('FT-IND-5',420),('FT-IND-6',430),
         ('FT-IND-7',440),('FT-IND-8',450),('FT-IND-9',460),('FT-IND-10',470),('FT-IND-11',480),
         ('FREE-SIZE',900),('ONE-SIZE',910)
 ) AS v(code,pos)
WHERE a.code='size';

-- ============================================================================
-- Indian fashion additions (kept idempotent for existing seeded environments)
-- ============================================================================
-- Craft and occasion are intentionally multi-valued: a garment may combine a
-- handloom base with block printing, and may be suitable for both festive and
-- traditional wear.  Fabric remains single-valued in this model; blends should
-- be represented by a dedicated composition attribute when that is introduced.

INSERT INTO attribute_option (attribute_id, code, position)
SELECT d.id, v.code, v.position
  FROM attribute_definition d
  JOIN (VALUES
    ('craft_work', 'kalamkari', 115),
    ('craft_work', 'ajrakh', 116),
    ('craft_work', 'handloom', 117),
    ('occasion', 'office', 35),
    ('occasion', 'traditional', 55)
  ) AS v(attribute_code, code, position) ON v.attribute_code = d.code
ON CONFLICT (attribute_id, code) DO UPDATE SET position = EXCLUDED.position;

INSERT INTO attribute_option_translation (option_id, locale, label)
SELECT o.id, 'en-IN', v.label
  FROM attribute_option o
  JOIN attribute_definition d ON d.id = o.attribute_id
  JOIN (VALUES
    ('craft_work', 'kalamkari', 'Kalamkari'),
    ('craft_work', 'ajrakh', 'Ajrakh'),
    ('craft_work', 'handloom', 'Handloom'),
    ('occasion', 'office', 'Office'),
    ('occasion', 'traditional', 'Traditional')
  ) AS v(attribute_code, code, label) ON v.attribute_code = d.code AND v.code = o.code
ON CONFLICT (option_id, locale) DO UPDATE SET label = EXCLUDED.label;

-- Apply the high-value facets throughout apparel.  Category inheritance makes
-- the template available to Kurtas, Sarees and all descendants without copying
-- the assignment to every leaf category.
INSERT INTO category_attribute (category_id, attribute_id, mandatory, position)
SELECT c.id, d.id, false, d.position
  FROM category c
  JOIN attribute_definition d ON d.code IN ('fabric', 'occasion', 'craft_work')
 WHERE c.code IN ('women-clothing', 'men-clothing')
ON CONFLICT (category_id, attribute_id) DO UPDATE SET position = EXCLUDED.position;
