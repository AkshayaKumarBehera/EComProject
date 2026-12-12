-- ============================================================================
-- Seed: reference data
--   locales · currencies · seasons · tax classes (GST) · delivery modes
--   customer segments · price groups · rule groups · notification templates
--
-- Load order: this file, then apparel-attributes-seed.sql, then
-- rule-definitions-seed.sql (which references nothing here but is logically last).
-- ============================================================================

-- Four statements below carry ON CONFLICT DO NOTHING: migrations now seed
-- locale, currency, page_template and template_slot, so a plain INSERT
-- collides on a freshly migrated schema. Nothing else here is guarded —
-- see sql/README.md on why re-running the set is not safe.
-- ============================ LOCALES =======================================
-- Launch set is Hindi + English; regional languages follow. Codes are BCP-47.
INSERT INTO locale (code, name, active) VALUES
  ('en-IN', 'English (India)',  TRUE),
  ('hi-IN', 'हिन्दी',            TRUE),
  ('bn-IN', 'বাংলা',            FALSE),
  ('ta-IN', 'தமிழ்',            FALSE),
  ('te-IN', 'తెలుగు',           FALSE),
  ('mr-IN', 'मराठी',            FALSE),
  ('gu-IN', 'ગુજરાતી',          FALSE),
  ('kn-IN', 'ಕನ್ನಡ',            FALSE),
  ('ml-IN', 'മലയാളം',          FALSE),
  ('pa-IN', 'ਪੰਜਾਬੀ',           FALSE)
ON CONFLICT (code) DO NOTHING;

-- ============================ CURRENCIES ====================================
INSERT INTO currency (code, display_digits) VALUES
  ('INR', 2),
  ('USD', 2),   -- NRI / international storefront
  ('AED', 2)    -- Gulf corridor, a common second market for Indian fashion
ON CONFLICT (code) DO NOTHING;

-- ============================ SEASONS =======================================
-- A table, not an enum: a new season must never be a schema migration.
INSERT INTO season (code, name, year, starts_on, ends_on) VALUES
  ('SS26',      'Spring/Summer 2026', 2026, '2026-01-15', '2026-06-30'),
  ('AW26',      'Autumn/Winter 2026', 2026, '2026-07-01', '2026-12-31'),
  ('FESTIVE26', 'Festive 2026',       2026, '2026-08-15', '2026-11-15'),
  ('RESORT26',  'Resort 2026',        2026, '2026-11-01', '2027-02-28'),
  ('SS27',      'Spring/Summer 2027', 2027, '2027-01-15', '2027-06-30');

-- ============================ TAX CLASSES (GST) =============================
-- !! VERIFY WITH A TAX ADVISOR BEFORE GO-LIVE !!
-- GST rates and thresholds change by notification. The values below encode the
-- long-standing apparel structure (a value threshold per item, with a lower rate
-- below it) and representative HSN codes. The SCHEMA is what matters here - the
-- threshold-based tax_rate.min_item_value mechanism - not these specific numbers.
INSERT INTO tax_class (code, name, hsn_code) VALUES
  ('gst-apparel-knitted',  'Apparel - knitted/crocheted', '61'),
  ('gst-apparel-woven',    'Apparel - not knitted',       '62'),
  ('gst-madeups',          'Made-ups, home textiles',     '63'),
  ('gst-footwear',         'Footwear',                    '64'),
  ('gst-accessories',      'Fashion accessories',         '42'),
  ('gst-jewellery-imit',   'Imitation jewellery',         '71'),
  ('gst-bags',             'Bags and luggage',            '4202'),
  ('gst-exempt',           'Exempt',                      NULL);

-- Threshold-based rates: apparel is taxed at a lower rate below a per-item value.
INSERT INTO tax_rate (tax_class_id, country, region, rate, min_item_value, valid_from)
SELECT id, 'IN', NULL, 0.0500, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-apparel-knitted'
UNION ALL SELECT id, 'IN', NULL, 0.1200, 1000, '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-apparel-knitted'
UNION ALL SELECT id, 'IN', NULL, 0.0500, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-apparel-woven'
UNION ALL SELECT id, 'IN', NULL, 0.1200, 1000, '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-apparel-woven'
UNION ALL SELECT id, 'IN', NULL, 0.0500, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-madeups'
UNION ALL SELECT id, 'IN', NULL, 0.1200, 1000, '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-madeups'
UNION ALL SELECT id, 'IN', NULL, 0.1200, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-footwear'
UNION ALL SELECT id, 'IN', NULL, 0.1800, 1000, '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-footwear'
UNION ALL SELECT id, 'IN', NULL, 0.1800, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-accessories'
UNION ALL SELECT id, 'IN', NULL, 0.0300, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-jewellery-imit'
UNION ALL SELECT id, 'IN', NULL, 0.1800, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-bags'
UNION ALL SELECT id, 'IN', NULL, 0.0000, 0,    '2026-01-01'::timestamptz FROM tax_class WHERE code='gst-exempt';

-- ============================ CUSTOMER SEGMENTS =============================
-- First-class entities, replacing hybris dynamic-enum user price groups.
INSERT INTO customer_segment (code, name, description) VALUES
  ('RETAIL',      'Retail',            'Default segment for all customers'),
  ('VIP',         'VIP',               'High lifetime value'),
  ('NEW',         'New customer',      'No completed orders yet'),
  ('LOYALTY_GOLD','Loyalty - Gold',    'Top loyalty tier'),
  ('LOYALTY_SILVER','Loyalty - Silver','Mid loyalty tier'),
  ('EMPLOYEE',    'Employee',          'Staff discount eligibility'),
  ('WHOLESALE',   'Wholesale',         'Reserved for a future B2B channel');

-- ============================ PRICE GROUPS ==================================
INSERT INTO price_group (code, name) VALUES
  ('STANDARD',      'Standard pricing'),
  ('CLEARANCE',     'Clearance'),
  ('EXCLUSIVE',     'Online exclusive'),
  ('MARKETPLACE',   'Marketplace parity');

-- ============================ DELIVERY MODES ================================
INSERT INTO delivery_mode (code, active) VALUES
  ('standard',      TRUE),
  ('express',       TRUE),
  ('same-day',      FALSE),   -- metro pilot
  ('store-pickup',  TRUE);

INSERT INTO delivery_mode_translation (delivery_mode_id, locale, name, description)
SELECT id, 'en-IN', v.nm, v.ds FROM delivery_mode d,
 (VALUES ('standard','Standard Delivery','Delivered in 4-7 business days'),
         ('express','Express Delivery','Delivered in 1-2 business days'),
         ('same-day','Same Day Delivery','Order before 12 PM, delivered today'),
         ('store-pickup','Pick Up In Store','Collect from a store near you, free')
 ) AS v(code,nm,ds)
WHERE d.code = v.code;

INSERT INTO delivery_mode_translation (delivery_mode_id, locale, name, description)
SELECT id, 'hi-IN', v.nm, v.ds FROM delivery_mode d,
 (VALUES ('standard','सामान्य डिलीवरी','4-7 कार्यदिवसों में डिलीवरी'),
         ('express','एक्सप्रेस डिलीवरी','1-2 कार्यदिवसों में डिलीवरी'),
         ('same-day','सेम डे डिलीवरी','दोपहर 12 बजे से पहले ऑर्डर करें, आज ही पाएं'),
         ('store-pickup','स्टोर से लें','अपने नज़दीकी स्टोर से निःशुल्क कलेक्ट करें')
 ) AS v(code,nm,ds)
WHERE d.code = v.code;

-- ============================ RULE GROUPS ===================================
-- `exclusive` = at most one member may fire, which is how competing
-- welcome offers are prevented from stacking.
INSERT INTO rule_group (code, name, exclusive) VALUES
  ('WELCOME',       'Welcome offers',        TRUE),
  ('SEASONAL_SALE', 'Seasonal sale',         FALSE),
  ('SHIPPING',      'Shipping offers',       TRUE),
  ('COUPON',        'Coupon-driven',         FALSE),
  ('LOYALTY',       'Loyalty offers',        FALSE),
  ('CLEARANCE',     'Clearance',             TRUE);

-- ============================ CODE GENERATION ===============================
-- signing_key_ref points at a vault/KMS entry. The key itself is NEVER stored here.
INSERT INTO code_generation_config (code, separator, part_count, part_length, alphabet, signing_key_ref) VALUES
  ('standard-16', '-', 4, 4, 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789', 'kms://coupon-signing/v1'),
  ('short-8',     '-', 2, 4, 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789', 'kms://coupon-signing/v1');
-- Alphabet deliberately omits I/O/0/1 - they are misread when codes are shared
-- by voice or WhatsApp screenshot, which is the dominant channel here.

-- ============================ NOTIFICATION TEMPLATES ========================
-- WhatsApp is effectively mandatory for Indian commerce. provider_template_ref
-- holds the pre-approved template id required by WhatsApp Business - messages
-- cannot be sent without prior template approval, so this column is not optional
-- in practice.
INSERT INTO notification_template (code, channel, locale, subject, body, provider_template_ref, active) VALUES
  ('ORDER_CONFIRMED','EMAIL','en-IN','Order {{orderNumber}} confirmed',
   'Hi {{firstName}}, thanks for your order. We will let you know when it ships.', NULL, TRUE),
  ('ORDER_CONFIRMED','WHATSAPP','en-IN', NULL,
   'Order {{orderNumber}} confirmed. Track: {{trackingUrl}}', 'order_confirmed_v1', TRUE),
  ('ORDER_CONFIRMED','WHATSAPP','hi-IN', NULL,
   'ऑर्डर {{orderNumber}} कन्फ़र्म हो गया है। ट्रैक करें: {{trackingUrl}}', 'order_confirmed_hi_v1', TRUE),
  ('ORDER_SHIPPED','EMAIL','en-IN','Your order {{orderNumber}} has shipped',
   'On its way. Track it here: {{trackingUrl}}', NULL, TRUE),
  ('ORDER_SHIPPED','WHATSAPP','en-IN', NULL,
   'Order {{orderNumber}} shipped via {{carrier}}. Track: {{trackingUrl}}', 'order_shipped_v1', TRUE),
  ('ORDER_DELIVERED','WHATSAPP','en-IN', NULL,
   'Order {{orderNumber}} delivered. Not right? Return within {{returnWindowDays}} days.', 'order_delivered_v1', TRUE),
  ('READY_FOR_PICKUP','WHATSAPP','en-IN', NULL,
   'Order {{orderNumber}} is ready at {{storeName}}. Carry ID for collection.', 'ready_pickup_v1', TRUE),
  ('OTP_LOGIN','SMS','en-IN', NULL,
   '{{code}} is your verification code. Valid {{minutes}} minutes. Do not share.', 'otp_login_v1', TRUE),
  ('BACK_IN_STOCK','WHATSAPP','en-IN', NULL,
   '{{productName}} ({{variantSummary}}) is back. Shop now: {{productUrl}}', 'back_in_stock_v1', TRUE),
  ('RETURN_APPROVED','WHATSAPP','en-IN', NULL,
   'Return {{returnCode}} approved. Pickup scheduled {{pickupDate}}.', 'return_approved_v1', TRUE),
  ('REFUND_ISSUED','WHATSAPP','en-IN', NULL,
   'Refund of {{amount}} issued for {{returnCode}}. Allow 5-7 days to reflect.', 'refund_issued_v1', TRUE),
  ('ABANDONED_CART','WHATSAPP','en-IN', NULL,
   'Still thinking about {{productName}}? Your bag is saved: {{cartUrl}}', 'abandoned_cart_v1', TRUE),
  ('PRICE_DROP','WHATSAPP','en-IN', NULL,
   '{{productName}} is now {{newPrice}}. Shop: {{productUrl}}', 'price_drop_v1', TRUE),
  ('REVIEW_REQUEST','EMAIL','en-IN','How was your {{productName}}?',
   'Tell other shoppers what you thought: {{reviewUrl}}', NULL, TRUE);

-- Consent note: TRANSACTIONAL templates (order/return/OTP) may be sent without
-- marketing opt-in. MARKETING, PRICE_DROP, BACK_IN_STOCK and ABANDONED_CART
-- require an explicit notification_preference row with opted_in = TRUE.
-- Under the DPDP Act consent must be specific and revocable - enforce this in
-- the notification service, not in template configuration.

-- ============================ PAGE TEMPLATES ================================
INSERT INTO page_template (code, name) VALUES
  ('home-page',        'Home page'),
  ('product-listing',  'Product listing'),
  ('product-detail',   'Product detail'),
  ('collection-landing','Collection landing'),
  ('content-page',     'Generic content page'),
  ('checkout-page',    'Checkout')
ON CONFLICT (code) DO NOTHING;

INSERT INTO template_slot (template_id, slot_code, position, allowed_component_types)
SELECT id, v.slot, v.pos, v.types::text[] FROM page_template t,
 (VALUES ('home-page','hero',10,'{HeroBanner,VideoBanner}'),
         ('home-page','featured-collections',20,'{CollectionSpotlight,ProductCarousel}'),
         ('home-page','category-tiles',30,'{CategoryTiles,ImageGrid}'),
         ('home-page','editorial',40,'{RichText,ImageGrid,Lookbook}'),
         ('product-detail','above-gallery',10,'{PromoBadge,RichText}'),
         ('product-detail','below-description',20,'{SizeGuide,RichText,Accordion}'),
         ('product-detail','recommendations',30,'{ProductCarousel,CompleteTheLook}'),
         ('product-listing','banner',10,'{HeroBanner,RichText}'),
         ('collection-landing','hero',10,'{HeroBanner,Lookbook}'),
         ('collection-landing','story',20,'{RichText,ImageGrid}'),
         ('collection-landing','products',30,'{ProductGrid}'),
         ('content-page','body',10,'{RichText,ImageGrid,Accordion,VideoBanner}')
 ) AS v(tpl,slot,pos,types)
WHERE t.code = v.tpl
ON CONFLICT (template_id, slot_code) DO NOTHING;

-- ---------------------------------------------------------------- markets
-- India, the home market. Migrations create the other countries (V55) but
-- assume an India market made by hand, so a fresh database had none: /in/...
-- URLs could not resolve to Indian prices, GST and rupees, and the website
-- seeds that ask for market 'INDIA' silently matched nothing. Every other
-- seed refers to it by this code.
INSERT INTO market (code, name, country, default_currency, default_locale, tax_regime,
                    url_prefix, active, status, timezone)
VALUES ('INDIA', 'India', 'IN', 'INR', 'en-IN', 'IN_GST', 'in', true, 'ACTIVE', 'Asia/Kolkata')
ON CONFLICT (code) DO NOTHING;

INSERT INTO market_country (market_id, country_code, is_default)
SELECT m.id, 'IN', true FROM market m WHERE m.code = 'INDIA'
ON CONFLICT (market_id, country_code) DO NOTHING;
