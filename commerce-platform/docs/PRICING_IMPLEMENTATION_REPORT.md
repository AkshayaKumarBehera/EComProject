# Pricing Implementation Report

## Implemented

- Retained the existing `price_row`, `PriceResolver`, Money and CommerceContext
  architecture; added Price List semantics without a duplicate pricing module.
- Added contextual B2C/B2B resolution, deterministic precedence, exact scope
  matching, product fallback, customer group/organization/contract pricing and
  quantity tiers.
- Added multi-market/currency Price Lists and explicit Price Entry admin writes.
- Added FX rates/provider abstraction, configurable rounding, preview and
  traceable generation with manual-price protection.
- Added Backoffice management on the existing Prices screen for Price Lists,
  entries, FX rates, rounding and generation.
- Added B2C search projections keyed by WebsiteMarket/market/currency and bulk
  projection generation.
- Added exact selected-SKU PDP pricing, server-side Cart pricing/repricing,
  structured Checkout price-change conflicts and immutable Order snapshots.
- Added granular pricing/FX/B2B permissions and cross-organization resolution
  tests.

## Database

Migrations V56-V59 add/evolve `b2b_contract`, `price_list`, `price_row`,
`fx_rate`, `price_rounding_rule`, `price_audit`, Cart/Order snapshot columns,
permissions and `search_price_projection`.

## Verification

The full backend `./gradlew test` run completed successfully on September 24
after fixing product-only fallback, legacy order snapshot inserts and a
transient fixture-reset deadlock. That app run contained 1,032 tests.

On September 25, focused HTTP storefront and contextual pricing regressions
passed for a signed-in retail customer without an organization and manual
prices in draft lists. Frontend suites pass: Storefront 130 tests; Backoffice
28 tests. Both production builds passed at the preceding checkpoint, with a
Backoffice bundle-size warning. Focused tests cover subsequent changes.

Additional hardening corrects the Backoffice Price List type, rejects generation
after changing an FX preview target, discards delayed responses from a previous
SKU selection, and returns committed optimistic versions from admin mutations.

## Remaining gaps

- Runtime FX fallback is not implemented. FX generation works; enabling the
  reserved fallback flag alone does not create a price.
- Initial PDP ranges, category listings, curated product ranges and live search
  responses do not yet share the full personalized context. Selected-SKU PDP
  pricing does. Search/range composition still needs bounded-query verification.

- Price audit storage exists but automatic before/after audit writers and a
  history screen are not yet wired.
- Price lifecycle events beyond the existing product `PriceChanged` projection
  event are not yet complete.
- Resolved-price caching remains deliberately disabled pending a safe versioned
  key and distributed invalidation.
- `SELECTED_PROMOTIONS_ONLY` needs a promotion allow-list model; it currently
  fails closed.
- B2B-exact search sorting/facets and large 100k-SKU benchmarks remain future
  work. Shared search does not leak B2B values.
- Contract CRUD has a foundation table and Price List UI fields, but a dedicated
  contract administration screen is still pending.
