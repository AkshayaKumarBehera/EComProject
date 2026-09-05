-- ============================================================================
-- V19 — Store attributes carried over from hybris's BaseStore.
--
-- A gap analysis against BaseStore's four extension blocks found most of it
-- already modelled here under different names (net → net_pricing,
-- defaultLanguage → default_locale, BaseStore2WarehouseRel → store_warehouse,
-- and so on — see the migration notes in the project history for the full
-- mapping). This migration is only the genuine gap: attributes with real
-- behaviour behind them that this schema did not yet have a column for.
--
-- Left out, deliberately, because no subsystem here would ever read them:
-- solrFacetSearchConfiguration and the SnIndexType relations (this platform's
-- search engine is a Spring bean choice via ProductSearchService, not
-- per-store config), sapInvoiceEnabled (no SAP integration),
-- maxRadiusForPoSSearch / storelocatorDistanceUnit / BaseStore2PointOfService
-- (no store-locator feature — the closest analog is the highest-priority
-- store_warehouse row), productSearchStrategy (same reason as Solr), taxGroup
-- (this platform's tax model is India-GST via legal_entity/gst_registration,
-- not customer tax groups), CatalogsForBaseStores (one shared catalog with
-- per-store visibility via product_store/collection_store already, not N
-- named catalogs per store), and paymentProvider (superseded outright by
-- store_merchant_account's multi-PSP routing, not a gap).
-- ============================================================================

ALTER TABLE store
    -- customerAllowedToIgnoreSuggestions: lets a shopper keep an address the
    -- validator flagged rather than being forced onto a suggested one.
    ADD COLUMN customer_allowed_to_ignore_suggestions BOOLEAN NOT NULL DEFAULT FALSE,

    -- createReturnProcessCode: names the returns saga variant, the same role
    -- order_process_code already plays for the fulfilment saga (see
    -- fulfilment_process.process_code). A second variant is a data change
    -- once one exists, never a schema migration.
    ADD COLUMN return_process_code VARCHAR(60) NOT NULL DEFAULT 'default-return-process',

    -- externalTaxEnabled: routes tax calculation to a third-party service
    -- instead of this platform's own GST rules — relevant the day a market
    -- outside India needs one.
    ADD COLUMN external_tax_enabled BOOLEAN NOT NULL DEFAULT FALSE,

    -- taxEstimationEnabled: a distinct concern from external_tax_enabled —
    -- an approximate figure shown before a delivery address is known, not
    -- the authoritative calculation an order is placed against.
    ADD COLUMN tax_estimation_enabled BOOLEAN NOT NULL DEFAULT FALSE,

    ADD COLUMN captcha_check_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN express_checkout_enabled BOOLEAN NOT NULL DEFAULT FALSE,

    -- checkoutFlowGroup: only meaningful once a second checkout flow exists
    -- to group against — nullable, and unread until then.
    ADD COLUMN checkout_flow_group VARCHAR(60),

    -- pickupInStoreMode: the store-level policy switch layered on top of the
    -- per-warehouse capability that already exists (warehouse.pickup_enabled)
    -- and the order-level support that already exists (customer_order
    -- .fulfilment_type = 'PICKUP', .pickup_warehouse_id). DISPLAY_ONLY is for
    -- a store that wants pickup shown as "coming soon" without yet letting a
    -- customer choose it.
    ADD COLUMN pickup_in_store_mode VARCHAR(20) NOT NULL DEFAULT 'DISABLED'
        CHECK (pickup_in_store_mode IN ('DISABLED', 'ENABLED', 'DISPLAY_ONLY')),

    -- requestedRetrievalDateEnabled: BOPIS scheduling — only meaningful
    -- alongside pickup_in_store_mode, which is why it is added beside it.
    ADD COLUMN requested_retrieval_date_enabled BOOLEAN NOT NULL DEFAULT FALSE;

-- ---------------------------------------------------------- name, localized
-- store.name stays as the fallback every store necessarily has — the same
-- pattern product/category/collection already use, base column plus a
-- companion *_translation table for the locales that override it.
CREATE TABLE store_translation (
    store_id UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    locale   VARCHAR(20) NOT NULL REFERENCES locale(code),
    name     VARCHAR(120) NOT NULL,
    PRIMARY KEY (store_id, locale)
);

-- ------------------------------------------------ delivery / billing countries
-- BaseStore2CountryRel and BaseStore2BillingCountryRel: store.country is one
-- code today (the operating country), which is a different question from
-- "which countries can this store ship to / bill in" — a store operating
-- from India that also ships to the US needs both answered independently.
CREATE TABLE store_delivery_country (
    store_id UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    country  VARCHAR(2) NOT NULL,
    PRIMARY KEY (store_id, country)
);

CREATE TABLE store_billing_country (
    store_id UUID NOT NULL REFERENCES store(id) ON DELETE CASCADE,
    country  VARCHAR(2) NOT NULL,
    PRIMARY KEY (store_id, country)
);

-- Every existing store keeps behaving exactly as it does today: it can
-- deliver to and bill in the one country it already operates in.
INSERT INTO store_delivery_country (store_id, country) SELECT id, country FROM store;
INSERT INTO store_billing_country (store_id, country) SELECT id, country FROM store;
