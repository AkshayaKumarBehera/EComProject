# Price Resolution

## Authoritative entry points

The target API is one coordinated Pricing domain:

```text
PricingService.resolvePrice(PricingContext, skuId, quantity)
BulkPricingService.resolvePrices(PricingContext, skuIds/requests)
```

`PriceResolver` and `PriceRangeService` remain compatibility ports while existing callers migrate. They delegate to the same candidate selection and ranking implementation; they are not independent sources of truth.

## Trusted context construction

Pricing context is composed server-side from:

- the existing resolved `CommerceContext` for Store, Website, WebsiteMarket, Market, country, currency and channel;
- authenticated customer identity;
- server-read segment/customer-group membership and organization;
- a server-validated active contract, when applicable;
- requested SKU quantity and calculation instant.

The storefront may select a valid market/currency through existing context APIs, but it cannot submit an arbitrary organization, contract, customer group, or authoritative amount.

## Resolution algorithm

```text
resolve CommerceContext
        ↓
resolve authenticated CustomerContext
        ↓
find ACTIVE applicable Price Lists
        ↓
match currency exactly
        ↓
match Price List and Price Entry half-open validity windows
        ↓
match SKU, then Product fallback, then Product Price Group fallback
        ↓
match quantity within [min, max]
        ↓
rank commercial scope
        ↓
rank Price List priority
        ↓
select one deterministic Price Entry
        ↓
if no explicit price and FX fallback is explicitly enabled:
  select configured base entry → rate → currency precision → rounding rule
        ↓
ResolvedPrice
        ↓
Promotion domain applies permitted adjustments
        ↓
EffectivePrice
```

## Initial commercial precedence

Narrower trusted scope wins:

1. Active contract Price List for the authenticated customer's organization and selected contract.
2. Active organization Price List.
3. Active customer-group Price List.
4. B2B WebsiteMarket/Market Price List.
5. B2C WebsiteMarket Price List.
6. B2C Market Price List.
7. Store Price List.
8. Global/base Price List.
9. Explicitly enabled FX fallback.
10. No price.

Within one scope:

1. Higher Price List priority wins.
2. SKU target wins over Product target, which wins over product Price Group.
3. The narrowest qualifying quantity tier wins (highest minimum quantity, then lowest bounded maximum).
4. Most recent applicable list/entry version wins only where version semantics explicitly describe revisions.
5. Identical effective competitors are rejected at write/activation time; the resolver uses stable IDs only as a defensive final tie-break.

Market, WebsiteMarket, currency, organization, contract, and customer group are exact matches. A value targeted to a different context is never a fallback.

## Manual and FX-derived prices

- An explicit published entry always wins over FX fallback.
- FX generation produces traceable draft entries with source entry, rate, raw converted value, rounded value, provider and timestamp.
- Regeneration only targets entries whose source remains `FX_DERIVED`, unless an authorized user explicitly selects another entry.
- A merchant edit changes the entry into a protected manual override and FX regeneration does not replace it.
- Historical Orders never follow an FX rate or Price Entry after placement.

## Quantity tiers

- Minimum quantity is inclusive and at least one.
- Maximum quantity is inclusive or null for no upper bound.
- Minimum must not exceed maximum.
- Overlapping tiers within the same exact list, target, and effective window are rejected.
- Quantity is normalized to an integer for the current apparel SKU model; the API uses `BigDecimal` so fractional-unit catalogs can be supported later without another contract.

## Promotion policy

Pricing resolves list and selling price. Promotion remains a separate domain. Each Price List exposes one of:

- `ALLOW_PROMOTIONS`
- `NO_PROMOTIONS`
- `SELECTED_PROMOTIONS_ONLY`

The composition layer passes this policy to Promotion; promotion rules are never embedded in Price Entries.

## PLP and search

- Standard B2C search documents may contain derived `(market, currency) → min/max/list` summaries for filtering, facets and sorting.
- Transactional pricing remains authoritative.
- Personalized B2B/contract prices are bulk-resolved after candidate discovery; they are not copied into shared search documents.
- B2B price sorting/filtering must either use a dedicated secure projection or be clearly marked approximate/unsupported. A generic B2C index must never claim exact contract ordering.

## Cart, checkout and order

- Cart calculation stores a mutable snapshot and winning pricing references.
- Every relevant mutation invalidates the snapshot.
- Checkout always performs a final authoritative recalculation, even when the cart's calculated flag is true.
- If accepted unit prices change, checkout returns structured previous/current line values and requires customer acknowledgement rather than silently charging the new amount.
- Order placement copies list price, selling/effective price, discount, tax, currency, source, Price List/Entry references, calculation time and context. Historical display never calls Pricing.

## Cache key and invalidation

At minimum, cache keys include SKU, store, WebsiteMarket, market, currency, channel, customer type, sorted group IDs, organization, contract, quantity tier and effective/version bucket. Personalized entries are never stored under a shared B2C key.

Price List/Entry, contract, FX publication, activation, withdrawal and expiration events evict affected keys and update B2C search projections. TTL is a safety bound, not the primary invalidation mechanism.

