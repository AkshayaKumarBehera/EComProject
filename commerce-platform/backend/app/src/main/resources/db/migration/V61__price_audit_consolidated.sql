-- One audit trail for pricing, not two.
--
-- V56 created price_audit with before_state/after_state JSONB and nothing ever
-- wrote a row to it. Meanwhile the contextual pricing surface it was meant to
-- cover — price lists, entries, FX rates and generation, rounding rules, and
-- from V60 the rules and overrides that carry every customer-specific price —
-- went straight to its domain service with no trail at all.
--
-- Those writes are now audited through PriceOperationsService into staff_audit,
-- the same table every other administrative area in this platform writes to and
-- the one the Backoffice audit viewer already reads. staff_audit.detail is JSONB
-- and carries the previous value alongside the new one, which is the whole of
-- what price_audit offered.
--
-- So this table is dropped rather than finally connected. A second trail would
-- mean two places to look and two answers to "who changed this and what was it
-- before" — and the older of the two would be the one nobody thought to check.
--
-- Nothing is lost: the table is empty in every environment, because no code
-- path has ever inserted into it. The guard below refuses the drop rather than
-- destroying rows if that turns out to be untrue somewhere.
DO $$
DECLARE
    rows_present BIGINT;
BEGIN
    SELECT count(*) INTO rows_present FROM price_audit;
    IF rows_present > 0 THEN
        RAISE EXCEPTION
            'price_audit holds % row(s); V61 expected it to be empty. Migrate them into '
            'staff_audit before dropping the table.', rows_present;
    END IF;
END $$;

DROP TABLE price_audit;
