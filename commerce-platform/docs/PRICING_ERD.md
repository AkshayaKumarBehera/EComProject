# Contextual Pricing ERD

The diagram distinguishes authoritative commercial data from mutable and immutable calculation snapshots. `PRICE_ENTRY` is implemented by evolving the existing `price_row` table so existing history and integrations remain valid.

```mermaid
erDiagram
    STORE ||--o{ WEBSITE : owns
    WEBSITE ||--o{ WEBSITE_MARKET : exposes
    MARKET ||--o{ WEBSITE_MARKET : configured_as
    MARKET ||--o{ MARKET_COUNTRY : serves
    WEBSITE_MARKET ||--o{ WEBSITE_MARKET_CURRENCY : supports
    CURRENCY ||--o{ WEBSITE_MARKET_CURRENCY : denominates

    PRODUCT ||--|{ SKU : has
    PRODUCT ||--o{ PRICE_ENTRY : fallback_target
    SKU ||--o{ PRICE_ENTRY : primary_target

    STORE ||--o{ PRICE_LIST : scopes
    WEBSITE_MARKET ||--o{ PRICE_LIST : scopes
    MARKET ||--o{ PRICE_LIST : scopes
    CURRENCY ||--o{ PRICE_LIST : denominates
    CUSTOMER_GROUP ||--o{ PRICE_LIST : targets
    ORGANIZATION ||--o{ PRICE_LIST : targets
    B2B_CONTRACT ||--o{ PRICE_LIST : targets
    ORGANIZATION ||--o{ B2B_CONTRACT : owns
    PRICE_LIST ||--|{ PRICE_ENTRY : contains

    CURRENCY ||--o{ FX_RATE : base
    CURRENCY ||--o{ FX_RATE : target
    FX_RATE ||--o{ PRICE_ENTRY : generated_with
    PRICE_ENTRY ||--o{ PRICE_ENTRY : generated_from
    MARKET ||--o{ PRICE_ROUNDING_RULE : scopes
    CURRENCY ||--o{ PRICE_ROUNDING_RULE : scopes

    CUSTOMER }o--o{ CUSTOMER_GROUP : member_of
    CUSTOMER }o--o| ORGANIZATION : belongs_to
    CUSTOMER }o--o| B2B_CONTRACT : buys_under

    CART ||--|{ CART_ITEM : contains
    SKU ||--o{ CART_ITEM : references
    PRICE_LIST ||--o{ CART_ITEM : calculated_from
    PRICE_ENTRY ||--o{ CART_ITEM : calculated_from

    ORDER ||--|{ ORDER_ITEM : contains
    SKU ||--o{ ORDER_ITEM : historical_reference
    PRICE_LIST ||--o{ ORDER_ITEM : snapshot_reference
    PRICE_ENTRY ||--o{ ORDER_ITEM : snapshot_reference
```

## Cardinality and lifecycle

- A Store owns Websites; a Website activates reusable Markets through WebsiteMarket.
- A Price List has one currency and may be scoped to Store, WebsiteMarket, or Market. Null scope is the explicit base/global case.
- Customer-group, organization, and contract scopes are mutually compatible only according to validated Price List type; contract scope is the narrowest.
- A Price Entry belongs to exactly one Price List and targets exactly one SKU, Product, or existing product Price Group.
- Quantity tiers are entries with inclusive `min_quantity` and optional inclusive `max_quantity`.
- FX-derived entries reference the source entry and FX rate used. Manual overrides preserve that lineage but are no longer regenerated automatically.
- Cart items contain replaceable calculation snapshots.
- Order items contain immutable accepted commercial snapshots. Foreign-key references aid traceability but never drive historical recalculation.

## Aggregate boundaries

`PriceList` is the write aggregate. Entry overlap, tier validity, currency consistency, status transition, and activation are validated within that boundary. High-volume reads use indexed projections/repositories and do not hydrate an entire list.

`B2bContract`, `FxRate`, and `PriceRoundingRule` are independent administrative aggregates referenced by Pricing.

