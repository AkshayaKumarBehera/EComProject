-- States, provinces and emirates: the regions an address and a tax rate name.
--
-- Sales tax in the US and Canada is levied per state or province, so a single
-- national rate is wrong almost everywhere. Until now tax_rate.region was free
-- text and nothing at checkout ever supplied a region, so a regional rate could
-- be entered and would never apply. This gives regions one vocabulary:
--
--   * the Backoffice picks a rate's region from this list,
--   * the storefront address form offers the same list, and
--   * checkout resolves the delivery address to a code from it,
--
-- so the three agree by construction rather than by matching typed text.
--
-- India's regions are its GST state codes ("19" for West Bengal), copied from
-- indian_state, because those are what Indian addresses already carry.
--
-- A country with no rows here has no regions: its rates are country-wide and
-- its addresses take no state. Adding a country's regions is an INSERT.

CREATE TABLE country_region (
    country     VARCHAR(2)   NOT NULL,
    code        VARCHAR(10)  NOT NULL,
    name        VARCHAR(80)  NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT true,
    PRIMARY KEY (country, code),
    CONSTRAINT ck_country_region_country CHECK (country ~ '^[A-Z]{2}$')
);

CREATE UNIQUE INDEX uq_country_region_name ON country_region (country, lower(name));

INSERT INTO country_region (country, code, name)
SELECT 'IN', code, name FROM indian_state WHERE active;

INSERT INTO country_region (country, code, name) VALUES
  ('US', 'AL', 'Alabama'),
  ('US', 'AK', 'Alaska'),
  ('US', 'AZ', 'Arizona'),
  ('US', 'AR', 'Arkansas'),
  ('US', 'CA', 'California'),
  ('US', 'CO', 'Colorado'),
  ('US', 'CT', 'Connecticut'),
  ('US', 'DE', 'Delaware'),
  ('US', 'DC', 'District of Columbia'),
  ('US', 'FL', 'Florida'),
  ('US', 'GA', 'Georgia'),
  ('US', 'HI', 'Hawaii'),
  ('US', 'ID', 'Idaho'),
  ('US', 'IL', 'Illinois'),
  ('US', 'IN', 'Indiana'),
  ('US', 'IA', 'Iowa'),
  ('US', 'KS', 'Kansas'),
  ('US', 'KY', 'Kentucky'),
  ('US', 'LA', 'Louisiana'),
  ('US', 'ME', 'Maine'),
  ('US', 'MD', 'Maryland'),
  ('US', 'MA', 'Massachusetts'),
  ('US', 'MI', 'Michigan'),
  ('US', 'MN', 'Minnesota'),
  ('US', 'MS', 'Mississippi'),
  ('US', 'MO', 'Missouri'),
  ('US', 'MT', 'Montana'),
  ('US', 'NE', 'Nebraska'),
  ('US', 'NV', 'Nevada'),
  ('US', 'NH', 'New Hampshire'),
  ('US', 'NJ', 'New Jersey'),
  ('US', 'NM', 'New Mexico'),
  ('US', 'NY', 'New York'),
  ('US', 'NC', 'North Carolina'),
  ('US', 'ND', 'North Dakota'),
  ('US', 'OH', 'Ohio'),
  ('US', 'OK', 'Oklahoma'),
  ('US', 'OR', 'Oregon'),
  ('US', 'PA', 'Pennsylvania'),
  ('US', 'RI', 'Rhode Island'),
  ('US', 'SC', 'South Carolina'),
  ('US', 'SD', 'South Dakota'),
  ('US', 'TN', 'Tennessee'),
  ('US', 'TX', 'Texas'),
  ('US', 'UT', 'Utah'),
  ('US', 'VT', 'Vermont'),
  ('US', 'VA', 'Virginia'),
  ('US', 'WA', 'Washington'),
  ('US', 'WV', 'West Virginia'),
  ('US', 'WI', 'Wisconsin'),
  ('US', 'WY', 'Wyoming'),
  ('CA', 'AB', 'Alberta'),
  ('CA', 'BC', 'British Columbia'),
  ('CA', 'MB', 'Manitoba'),
  ('CA', 'NB', 'New Brunswick'),
  ('CA', 'NL', 'Newfoundland and Labrador'),
  ('CA', 'NS', 'Nova Scotia'),
  ('CA', 'NT', 'Northwest Territories'),
  ('CA', 'NU', 'Nunavut'),
  ('CA', 'ON', 'Ontario'),
  ('CA', 'PE', 'Prince Edward Island'),
  ('CA', 'QC', 'Quebec'),
  ('CA', 'SK', 'Saskatchewan'),
  ('CA', 'YT', 'Yukon'),
  ('AU', 'ACT', 'Australian Capital Territory'),
  ('AU', 'NSW', 'New South Wales'),
  ('AU', 'NT', 'Northern Territory'),
  ('AU', 'QLD', 'Queensland'),
  ('AU', 'SA', 'South Australia'),
  ('AU', 'TAS', 'Tasmania'),
  ('AU', 'VIC', 'Victoria'),
  ('AU', 'WA', 'Western Australia'),
  ('AE', 'AZ', 'Abu Dhabi'),
  ('AE', 'AJ', 'Ajman'),
  ('AE', 'DU', 'Dubai'),
  ('AE', 'FU', 'Fujairah'),
  ('AE', 'RK', 'Ras Al Khaimah'),
  ('AE', 'SH', 'Sharjah'),
  ('AE', 'UQ', 'Umm Al Quwain'),
  ('DE', 'BW', 'Baden-Württemberg'),
  ('DE', 'BY', 'Bayern'),
  ('DE', 'BE', 'Berlin'),
  ('DE', 'BB', 'Brandenburg'),
  ('DE', 'HB', 'Bremen'),
  ('DE', 'HH', 'Hamburg'),
  ('DE', 'HE', 'Hessen'),
  ('DE', 'MV', 'Mecklenburg-Vorpommern'),
  ('DE', 'NI', 'Niedersachsen'),
  ('DE', 'NW', 'Nordrhein-Westfalen'),
  ('DE', 'RP', 'Rheinland-Pfalz'),
  ('DE', 'SL', 'Saarland'),
  ('DE', 'SN', 'Sachsen'),
  ('DE', 'ST', 'Sachsen-Anhalt'),
  ('DE', 'SH', 'Schleswig-Holstein'),
  ('DE', 'TH', 'Thüringen');

-- Where a guest's parcel goes, for tax. A signed-in customer's saved address
-- already carries its state; a guest's address arrives only at placement, and
-- is resolved to a region code here before the final calculation.
ALTER TABLE cart ADD COLUMN ship_region VARCHAR(10);

-- Regional rates entered before this migration were free text. Normalise the
-- ones that name a known region by its name; anything else is left as it was,
-- visibly, rather than guessed at.
UPDATE tax_rate tr
   SET region = cr.code
  FROM country_region cr
 WHERE tr.region IS NOT NULL
   AND cr.country = tr.country
   AND lower(cr.name) = lower(tr.region);
