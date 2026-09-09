-- ============================================================================
-- Returns: the parts V1 left out.
--
-- return_request and return_entry already existed with a sensible status ladder.
-- Three things did not, and each of them is load-bearing:
--
--   1. A credit note. Refunding against a tax invoice is not a bookkeeping
--      entry in India — Section 34 of the CGST Act requires a credit note, it
--      carries its own gap-free serial number, and it is what reverses the GST
--      already declared on the original invoice. Without one the tax is paid
--      and never recovered.
--   2. A refund destination. A cash-on-delivery order has no instrument to
--      reverse, so "refund to source" is not a universal answer.
--   3. A returnable flag. Innerwear, pierced jewellery and altered garments are
--      routinely non-returnable, and that has to be a property of the product
--      rather than a rule someone remembers.
--
-- store.return_window_days already exists from V1 and is simply put to work —
-- it was modelled and then never read by anything.
-- ============================================================================

-- ------------------------------------------------------- what may come back
ALTER TABLE product
    ADD COLUMN returnable BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN product.returnable IS
    'False for goods that cannot be returned once delivered - innerwear, pierced '
    'jewellery, altered garments. Shown on the product page, enforced at request time.';

-- ------------------------------------------------------- how the money goes back
ALTER TABLE return_request
    ADD COLUMN refund_destination VARCHAR(30) NOT NULL DEFAULT 'ORIGINAL_INSTRUMENT'
        CHECK (refund_destination IN ('ORIGINAL_INSTRUMENT','BANK_TRANSFER','STORE_CREDIT')),
    ADD COLUMN refund_reference VARCHAR(120),
    ADD COLUMN customer_id UUID REFERENCES customer(id),
    ADD COLUMN rejection_reason VARCHAR(300);

COMMENT ON COLUMN return_request.refund_destination IS
    'ORIGINAL_INSTRUMENT for prepaid. A COD order has nothing to reverse, so it '
    'settles by bank transfer or store credit — chosen when the return is raised, '
    'not discovered at refund time.';

-- Per-line QC. One returned parcel routinely contains one garment fit to resell
-- and one that is not, and a single outcome on the request cannot express that.
ALTER TABLE return_entry
    ADD COLUMN qc_outcome VARCHAR(20)
        CHECK (qc_outcome IS NULL OR qc_outcome IN ('PASSED','FAILED')),
    ADD COLUMN qc_note VARCHAR(500);

-- ------------------------------------------------------------- credit notes
CREATE TABLE credit_note (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    return_request_id   UUID NOT NULL REFERENCES return_request(id),
    consignment_id      UUID NOT NULL REFERENCES consignment(id),
    gst_registration_id UUID NOT NULL REFERENCES gst_registration(id),

    -- Its own series, never sharing the invoice sequence: a credit note numbered
    -- out of the invoice run leaves a gap in the invoice run, and a gap is what
    -- an assessing officer asks about.
    note_number         VARCHAR(40)  NOT NULL UNIQUE,
    against_invoice     VARCHAR(40)  NOT NULL,
    issued_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),

    place_of_supply_state VARCHAR(2) NOT NULL,
    tax_treatment       VARCHAR(20)  NOT NULL
                        CHECK (tax_treatment IN ('INTRA_STATE','INTER_STATE','EXPORT','EXEMPT')),

    taxable_value       NUMERIC(19,4) NOT NULL,
    cgst_amount         NUMERIC(19,4) NOT NULL DEFAULT 0,
    sgst_amount         NUMERIC(19,4) NOT NULL DEFAULT 0,
    igst_amount         NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_amount        NUMERIC(19,4) NOT NULL,

    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version         BIGINT NOT NULL DEFAULT 0,

    -- The split must match the treatment. An intra-state note carrying IGST, or
    -- an inter-state one carrying CGST, is a filing error that reconciles to
    -- nothing — and it is exactly what a copy-pasted branch produces.
    CONSTRAINT credit_note_tax_split_check CHECK (
        (tax_treatment = 'INTRA_STATE' AND igst_amount = 0)
     OR (tax_treatment = 'INTER_STATE' AND cgst_amount = 0 AND sgst_amount = 0)
     OR (tax_treatment IN ('EXPORT','EXEMPT')
         AND cgst_amount = 0 AND sgst_amount = 0 AND igst_amount = 0))
);

CREATE INDEX idx_credit_note_return ON credit_note (return_request_id);
CREATE INDEX idx_credit_note_registration ON credit_note (gst_registration_id, issued_at);

-- Same shape as invoice_series_counter, and a counter row rather than a sequence
-- for the same reason: a PostgreSQL sequence does not roll back, and a gap in a
-- statutory series has to be explained.
CREATE TABLE credit_note_series_counter (
    gst_registration_id UUID NOT NULL REFERENCES gst_registration(id),
    financial_year      VARCHAR(9) NOT NULL,
    last_number         BIGINT NOT NULL DEFAULT 0,
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (gst_registration_id, financial_year)
);

-- Nullable on purpose. Left unset it derives as the invoice prefix with a CN
-- marker, which is the common practice and keeps the two series visibly related
-- without sharing numbers. Only a registration that genuinely needs a different
-- prefix has to carry one, so there is one fewer column that can silently drift
-- out of step with the invoice series it refers to.
ALTER TABLE gst_registration
    ADD COLUMN credit_note_series_prefix VARCHAR(12);

COMMENT ON COLUMN gst_registration.credit_note_series_prefix IS
    'Overrides the derived "<invoice prefix>-CN". Set only when the business '
    'requires a distinct credit-note series prefix.';
