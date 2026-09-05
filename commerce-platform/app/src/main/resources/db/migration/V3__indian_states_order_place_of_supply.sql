-- ============================================================================
-- V3 — GST state codes and the order's place of supply.
--
-- Whether a sale attracts CGST+SGST or IGST depends on the dispatching state
-- versus the delivery state, so both sides need a comparable code. The order
-- already snapshots a free-text state name for the printed address; that is not
-- usable for tax arithmetic, hence an explicit code alongside it.
-- ============================================================================

-- Statutory GST state codes: the first two digits of every GSTIN.
-- Reference data rather than configuration, so it ships with the schema and the
-- foreign key can rely on it.
--
-- NOTE: reconcile against the current CBIC master before go-live. Codes have
-- changed historically — 25 (Daman and Diu) was subsumed into 26, and 28 (the
-- undivided Andhra Pradesh) was superseded by 37 after the Telangana split.
CREATE TABLE indian_state (
    code            VARCHAR(2) PRIMARY KEY CHECK (code ~ '^[0-9]{2}$'),
    name            VARCHAR(80) NOT NULL UNIQUE,
    union_territory BOOLEAN NOT NULL DEFAULT FALSE,
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO indian_state (code, name, union_territory, active) VALUES
  ('01','Jammu and Kashmir',                     true,  true),
  ('02','Himachal Pradesh',                      false, true),
  ('03','Punjab',                                false, true),
  ('04','Chandigarh',                            true,  true),
  ('05','Uttarakhand',                           false, true),
  ('06','Haryana',                               false, true),
  ('07','Delhi',                                 true,  true),
  ('08','Rajasthan',                             false, true),
  ('09','Uttar Pradesh',                         false, true),
  ('10','Bihar',                                 false, true),
  ('11','Sikkim',                                false, true),
  ('12','Arunachal Pradesh',                     false, true),
  ('13','Nagaland',                              false, true),
  ('14','Manipur',                               false, true),
  ('15','Mizoram',                               false, true),
  ('16','Tripura',                               false, true),
  ('17','Meghalaya',                             false, true),
  ('18','Assam',                                 false, true),
  ('19','West Bengal',                           false, true),
  ('20','Jharkhand',                             false, true),
  ('21','Odisha',                                false, true),
  ('22','Chhattisgarh',                          false, true),
  ('23','Madhya Pradesh',                        false, true),
  ('24','Gujarat',                               false, true),
  ('25','Daman and Diu (merged into 26)',        true,  false),
  ('26','Dadra and Nagar Haveli and Daman and Diu', true, true),
  ('27','Maharashtra',                           false, true),
  ('28','Andhra Pradesh (superseded by 37)',     false, false),
  ('29','Karnataka',                             false, true),
  ('30','Goa',                                   false, true),
  ('31','Lakshadweep',                           true,  true),
  ('32','Kerala',                                false, true),
  ('33','Tamil Nadu',                            false, true),
  ('34','Puducherry',                            true,  true),
  ('35','Andaman and Nicobar Islands',           true,  true),
  ('36','Telangana',                             false, true),
  ('37','Andhra Pradesh',                        false, true),
  ('38','Ladakh',                                true,  true),
  ('97','Other Territory',                       false, true);

-- Place of supply for the order as a whole. Individual consignments carry their
-- own copy (added in V2), because a split order can have several origins while
-- the destination stays the same.
ALTER TABLE customer_order
    ADD COLUMN ship_state_code VARCHAR(2) REFERENCES indian_state(code);

CREATE INDEX idx_customer_order_ship_state ON customer_order(ship_state_code);

-- The warehouse's state as a proper reference rather than free text, so origin
-- and destination can be compared without string matching.
ALTER TABLE warehouse
    ADD CONSTRAINT warehouse_state_code_fk
    FOREIGN KEY (state_code) REFERENCES indian_state(code);

-- ----------------------------------------------------------- order numbers

-- A sequence, unlike the GST invoice counter, and deliberately so. Order numbers
-- are a customer-facing reference with no statutory numbering requirement, so a
-- gap from an abandoned checkout is harmless — and a non-transactional sequence
-- avoids serialising every order placement behind one counter row.
-- Invoice numbers cannot use this; see invoice_series_counter.
CREATE SEQUENCE order_number_seq START 1000 INCREMENT 1;
