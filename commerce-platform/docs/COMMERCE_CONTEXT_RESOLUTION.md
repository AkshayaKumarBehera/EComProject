# Commerce Context Resolution

Analysis phase deliverable (§40), covering §8–§14 and §26–§28.

---

## 1. What exists today

```
HTTP request
   └── X-Store header            ← the client names the store
         └── StoreContextFilter
               └── StoreContext(storeCode, Locale, Currency)
```

Three facts about the current design matter for the target:

1. **The client names the scope.** `X-Store` is supplied by the caller; the
   filter looks it up and binds it. There is no host-based resolution.
2. **The context is three fields** and carries no website, market, country,
   channel or catalog.
3. **The filter binds nothing when the header is absent** — it returns early, and
   `StoreContextHolder.require()` later produces a 400. So a missing scope fails
   loudly rather than defaulting, which is the behaviour to preserve.

`StoreContextFilter` lives in `app` (not `shared`) precisely because it depends
on `store.api.StoreDirectory`, and `shared` may depend on no business module.
`StoreContextHolder` and `StoreContext` stay in `shared`. The same split must
hold for the new resolvers.

## 2. Target resolution chain

```
HTTP request
   │
   ├── Host header ──────────────► WebsiteResolver ──────► Website
   │                                  (website_domain)
   │
   ├── explicit selection ───────► MarketResolver ───────► WebsiteMarket
   │   customer preference             (precedence §4)
   │   session/context preference
   │   website default market
   │
   ├── country / currency / language ─► validated against WebsiteMarket (§9)
   │
   └── EffectiveCommerceConfigurationResolver
             Platform → Store → Website → WebsiteMarket → customer selection
                                │
                                ▼
                        CommerceContext
```

Orchestrated by a single `CommerceContextResolver`. **No business module resolves
website or market for itself** (§12); they read the bound context.

## 3. WebsiteResolver

Input: the request `Host`.

```
Host: www.myfashion.com
  → website_domain WHERE lower(domain) = lower(host) AND website.status = ACTIVE
  → Website
```

`website_domain` already exists with `is_primary` and `verified`, so the lookup
table is in place.

**Security (§43).** `Host` is attacker-controlled. Three rules:

- An unknown host resolves to **nothing**, never to a default website. Falling
  back would let a forged `Host` reach a website the request was never routed to.
- Resolution matches only `website_domain` rows for websites in a valid
  lifecycle state; a DRAFT or ARCHIVED website is not reachable.
- The resolved website id is never taken from a request parameter. A client may
  ask for a *market*; it may not ask for a *website*.

**Relationship to `store.url_path` (V34).** Path-prefix resolution
(`/apparel/…` → store) was added in an earlier task and answers a different
question. Host is authoritative when a website matches it; path-prefix
resolution is retained only as the single-store-deployment fallback. This
conflict is recorded as R5 in the gap analysis and must be settled in
implementation Phase 3 rather than left to collide.

## 4. MarketResolver

Input: the resolved Website plus candidate market signals, in precedence order:

| # | Source | Trusted? |
|---|---|---|
| 1 | Explicit storefront selection (`PUT /api/v1/context/market`) | validated against the website's markets |
| 2 | Authenticated customer's persisted preference | validated — configuration may have changed since it was saved |
| 3 | Session/context preference | validated |
| 4 | `website.default_market_id` | already trusted, it is configuration |
| 5 | IP geolocation | **suggestion only, never authoritative** (§10) |

Every candidate is resolved to a `WebsiteMarket` row and then validated (§9):

1. Website exists and is active
2. Market belongs to **this** website
3. WebsiteMarket is active
4. Country belongs to the Market (`market_country`)
5. Currency is enabled for the WebsiteMarket
6. Language is enabled for the WebsiteMarket

A candidate failing any check falls through to the next source. If all fail, the
website's default market applies; if the website has no default, the request
fails rather than guessing.

**Why validation is not optional.** A client that could name an arbitrary
`marketId` could otherwise read another market's prices, its unpublished
assortment, or an inactive market's configuration (§43).

## 5. EffectiveCommerceConfigurationResolver

The one place inheritance lives (§8). It walks:

```
Platform default → Store → Website → WebsiteMarket → validated customer selection
```

returning the **first non-null** value, plus the level it came from.

Absence means inherit (§7): a `NULL` column or a missing join-table row defers to
the parent. Values are never copied down into child rows, so changing a store
default changes every market that has not overridden it — which is the point of
having the hierarchy at all.

The resolver returns value **and source** (§34):

```json
{
  "currency":      { "value": "INR",  "source": "WEBSITE_MARKET" },
  "language":      { "value": "hi",   "source": "CUSTOMER_SELECTION" },
  "guestCheckout": { "value": true,   "source": "PLATFORM" }
}
```

Sources: `PLATFORM`, `STORE`, `WEBSITE`, `WEBSITE_MARKET`, `CUSTOMER_SELECTION`.
This exists for back-office troubleshooting: "why is this market showing USD"
should be answerable without reading the resolver's source.

**Anti-pattern this replaces.** The specification is explicit (§8) that
`if (wm.currency != null) … else if (website.currency != null) …` must not appear
in controllers, services, repositories or Angular components. The resolver is the
only code permitted to express that chain.

## 6. CommerceContext

```java
public record CommerceContext(
    UUID   storeId,
    UUID   websiteId,
    UUID   marketId,
    UUID   channelId,
    UUID   catalogId,          // null until a catalog entity exists
    UUID   catalogVersionId,   // null until a catalog entity exists
    String country,
    String currency,
    String language
) {}
```

Replaces `StoreContext(storeCode, Locale, Currency)`.

**Migration risk (gap analysis R1).** `StoreContext` is read by nine files across
six modules. The widening is additive: keep `storeCode`, `locale` and `currency`
accessors so existing call sites compile unchanged, and migrate readers per
phase. `catalogId`/`catalogVersionId` are present in the record from the start
but resolve to `null` until a catalog subsystem exists — the field exists so its
consumers do not need a second widening later.

It is a resolved commercial scope, not a request bag (§11). Nothing that is not
needed by catalog, pricing, promotion, inventory, search, content, cart,
checkout, tax, payment or delivery belongs in it.

## 7. Storefront API

Per §26–§28, addressed by stable business codes rather than UUIDs:

```
GET /api/v1/context
{
  "store": "GLOBAL_FASHION_STORE",
  "website": "GLOBAL_WEB",
  "market": "INDIA",
  "country": "IN",
  "currency": "INR",
  "language": "en",
  "channel": "WEB",
  "supportedMarkets":    [...],
  "supportedCountries":  [...],
  "supportedCurrencies": [...],
  "supportedLanguages":  [...]
}

PUT /api/v1/context/market    { "market": "USA", "country": "US" }
PUT /api/v1/context/currency  { "currency": "CAD" }
PUT /api/v1/context/language  { "language": "hi" }
```

Each returns the newly resolved context, and — when the cart is affected — the
cart impact (§24, §26).

This supersedes `GET /storefront/v1/store-context`, added in an earlier task,
which resolves a *store* from a path prefix. The existing endpoint's shape
(identity plus presentation, no commercial configuration) carries forward; its
resolution input changes from path-prefix to host+market.

Note the path convention differs from the rest of this codebase, which uses
`/storefront/v1/**` and `/admin/v1/**`. §26 says "follow existing API
conventions" while naming `/api/v1/context`; the existing convention should win,
making these `/storefront/v1/context`. Flagged for confirmation.

## 8. Currency and language resolution (§13, §14)

Currency and country are related but not identical (§13) — a US market may offer
USD and CAD. Resolution:

```
validated customer selection
  → WebsiteMarket default
  → Website default   (only if supported by the WebsiteMarket)
  → Store default     (only if supported)
  → Platform default  (only if supported)
```

"Only if supported" is doing real work: inheriting a store default the market
does not offer would produce a context the market cannot actually transact in.
An inherited value that fails the support check is skipped, not adopted.

Language resolves by the same chain against `WM_LANGUAGE`.

**Pricing is not FX (§16).** Resolving currency to INR does not mean converting
a USD base price. The pricing module must hold market/currency-specific rows;
conversion from a base price is not a selling price.
