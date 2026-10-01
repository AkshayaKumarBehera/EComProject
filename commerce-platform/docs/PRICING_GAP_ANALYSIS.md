# Pricing Gap Analysis

## Scope and decision

This analysis covers the existing modular-monolith pricing path across `pricing`, `store`, `catalog`, `promotion`, `search`, `sales`, `shared`, `app`, Storefront, and Backoffice.

The implementation will evolve the existing `price_row` model and its published APIs. It will not introduce a second commerce context, a second cart calculator, or a parallel pricing module.

Status vocabulary:

- **IMPLEMENTED** — usable as required.
- **PARTIALLY_IMPLEMENTED** — a useful base exists but one or more required dimensions or guarantees are missing.
- **MISSING** — no production implementation exists.
- **REUSE_EXISTING** — retained as an architectural building block.

## Existing architecture discovered

| Area | Existing implementation | Status | Decision |
|---|---|---:|---|
| Price storage | `price_row`, represented by `PriceRow`, targets exactly one variant, product, or price group | PARTIALLY_IMPLEMENTED | Evolve into the Price Entry role and attach it to Price Lists; keep the table and compatibility APIs during migration |
| Price List | No parent aggregate, activation status, customer type, organization, contract, priority, or publication lifecycle | MISSING | Add `price_list` and use it as the commercial scope/lifecycle aggregate |
| Pricing request | `PriceQuery` carries variant/product/group, segments, store, market, currency, quantity, and time | PARTIALLY_IMPLEMENTED | Retain as a compatibility request; introduce a richer `PricingContext` derived from platform context and authenticated customer context |
| Resolution API | `PriceResolver.resolve(PriceQuery)` and `PriceRangeService` | PARTIALLY_IMPLEMENTED | Add authoritative `PricingService` and bulk API; retain `PriceResolver` as a compatibility adapter |
| Resolution algorithm | Validity and segment filtering; SKU > product > price group; segment/market/store specificity; highest qualifying `min_qty`; customer-favourable tie break | PARTIALLY_IMPLEMENTED | Replace numeric specificity with documented Price List precedence and deterministic entry ordering |
| Multi-market | `price_row.market_id`; market-specific row outranks store-wide row | IMPLEMENTED | Reuse |
| Multi-currency | Currency is required on every row and request | IMPLEMENTED | Reuse, adding currency metadata and centrally configured precision |
| WebsiteMarket pricing | No `website_market_id` on price rows | MISSING | Scope Price Lists to WebsiteMarket rather than duplicating the qualifier on every entry |
| B2C market prices | Supported structurally | IMPLEMENTED | Reuse and migrate into active B2C Price Lists |
| Customer group | `customer_segment`, membership table, and `segment_id` qualifier | PARTIALLY_IMPLEMENTED | Reuse segments as customer groups and resolve membership server-side |
| Organization pricing | Customer/cart/order have organization extension points; price rows do not | MISSING | Add Price List organization scope |
| Contracts | No contract aggregate or pricing scope | MISSING | Add B2B contract aggregate and Price List contract scope |
| Quantity tiers | `min_qty` only | PARTIALLY_IMPLEMENTED | Add optional `max_qty`; validate non-overlap within an exact scope |
| Effective dates | Half-open validity interval on Price Row | IMPLEMENTED | Reuse and add Price List validity |
| List/selling price | `mrp` and `amount` | PARTIALLY_IMPLEMENTED | Preserve compatibility while exposing `listPrice` and `sellingPrice` semantics |
| Price source | No typed source or FX traceability | MISSING | Add extensible enum plus base entry/rate/calculation fields |
| FX rates/provider | None | MISSING | Add persisted rates and provider abstraction |
| Rounding | `Money` uses Java Currency fraction digits and HALF_UP | PARTIALLY_IMPLEMENTED | Keep currency safety; add configurable market/currency commercial rounding service |
| Promotions | Separate cart promotion stage through `VoucherService` | IMPLEMENTED | Reuse; add price-list promotion policy for contract prices |
| PLP | Market/currency-aware SQL roll-up | PARTIALLY_IMPLEMENTED | Move contextual values to bounded bulk pricing; retain SQL/search projection only as a B2C read model |
| PDP | `PriceRangeService` resolves current market/currency | PARTIALLY_IMPLEMENTED | Use authoritative bulk/single pricing and resolve selected SKU independently |
| Cart | Server-side line pricing through centralized calculation pipeline; mutations invalidate totals | IMPLEMENTED | Reuse and add pricing provenance/context dimensions |
| Market switching | Validates assortment, price, and inventory, then uses normal cart calculation path | IMPLEMENTED | Reuse |
| Checkout | Rejects an uncalculated cart but does not force a final authoritative reprice at placement | PARTIALLY_IMPLEMENTED | Add final calculation and structured price-change result before acceptance |
| Order snapshot | Currency, totals, product description, unit price and tax are copied | PARTIALLY_IMPLEMENTED | Add list/effective price, promotion, source, Price List/Entry reference, and calculation timestamp |
| Search pricing | Generic indexed price drives price filters/sort; returned hits are repriced in current B2C context | PARTIALLY_IMPLEMENTED | Add market/currency B2C projection; never index personalized contract prices |
| Backoffice | Existing Prices page supports target lookup, entry creation, repricing, withdrawal, CSV import/export | PARTIALLY_IMPLEMENTED | Extend the existing screen/routes with Price Lists, matrix, FX, rounding, history, and contracts |
| Audit/history | Admin audit records price writes; withdrawn rows remain | PARTIALLY_IMPLEMENTED | Add before/after/source/correlation metadata and immutable pricing revisions/events |
| Events | `PriceChanged` outbox event triggers product-oriented consumers | PARTIALLY_IMPLEMENTED | Reuse outbox and add typed lifecycle/FX/contract events |
| Cache | Caffeine configuration cache only | MISSING | Add context-complete pricing cache with event-driven invalidation; Redis may be used when shared caching is enabled |
| Security | Admin price endpoints are covered by broad merchandising access | PARTIALLY_IMPLEMENTED | Add granular price/FX/B2B/history permissions and ownership-safe storefront context derivation |
| Optimistic locking | `PriceRow` inherits `BaseEntity.@Version` | IMPLEMENTED | Reuse and expose versions on update commands |
| Money | `Money(BigDecimal, Currency)` enforces currency equality and central scale | REUSE_EXISTING | Retain; stop using naked `BigDecimal` at Pricing API boundaries where practical |

## Current database objects

- `currency`, `store_currency`
- `organization`, `customer`, `customer_segment`, `customer_segment_member`
- `price_group`, `price_row`
- `cart`, `cart_entry`, `customer_order`, `order_entry`
- `promotion`, coupon and promotion result tables
- `search_document`
- shared audit and outbox infrastructure

There is currently no `price_list`, B2B `contract`, `fx_rate`, or `price_rounding_rule` table.

## Current price algorithm

1. Query rows for the requested currency, qualifying quantity, target, store, and market.
2. Remove expired/not-yet-valid rows.
3. Remove segment rows not held by the customer.
4. Rank target specificity: SKU, product, price group.
5. Rank customer/commerce specificity: segment, market, store.
6. Prefer the highest qualifying minimum quantity.
7. If still tied, choose the lowest amount.

This is deterministic at runtime, but it cannot express Price List priority, WebsiteMarket, customer type, organization, contract, maximum quantity, source, publication state, or FX fallback.

## Leakage and correctness risks

1. Segment membership is supplied by callers as a set; it is not universally derived at a trusted boundary.
2. Organization exists on carts but is not part of price selection.
3. Generic search-index prices drive filtering/sorting even after displayed hits are contextually repriced.
4. Order placement accepts any cart whose `calculated` flag remains true; passage of time or an administrative price change does not invalidate it.
5. Cart/order lines do not record the winning Price List or Price Entry.
6. `PriceRangeService` resolves variants individually, creating an N+1 path for large PLPs.
7. No context-complete pricing cache exists, but adding an incomplete cache would leak B2B prices.

## Target ownership

- **Pricing** owns Price Lists, Price Entries, price selection, FX rates/generation, rounding, pricing audit facts, and pricing events.
- **Store** owns Store/Website/WebsiteMarket/Market/Currency availability and `CommerceContext` resolution.
- **User** owns authenticated customer, group membership, and organization membership.
- **Promotion** owns promotional eligibility and adjustments.
- **Tax** owns tax calculation/presentation.
- **Catalog/Search** own derived discovery projections only.
- **Sales** owns mutable cart snapshots, final checkout calculation, and immutable order snapshots.

## Implementation order

1. Add Price List/Entry metadata, contract, PricingContext, authoritative single and bulk services.
2. Migrate existing resolver behavior through the new service without breaking callers.
3. Add trusted B2C/B2B context and deterministic precedence.
4. Add FX rates, generation, rounding, and manual-override protection.
5. Extend Backoffice.
6. Replace PLP/search transactional pricing paths with bulk resolution/projections.
7. Complete PDP, cart, checkout, and order provenance.
8. Add cache, typed events, audit, RBAC, security and performance tests.

