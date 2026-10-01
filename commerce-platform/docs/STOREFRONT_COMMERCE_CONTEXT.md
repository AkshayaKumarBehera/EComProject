# Storefront Commerce Context (Phase 8)

How a shopper's market, country, currency and language reach the storefront, how
they change, and what must never be taken on trust along the way.

Companion to [COMMERCE_CONTEXT_RESOLUTION.md](COMMERCE_CONTEXT_RESOLUTION.md),
which covers server-side resolution, and
[CONFIGURATION_PRECEDENCE.md](CONFIGURATION_PRECEDENCE.md), which covers the
inheritance chain this reads from.

---

## 1. Two contexts, deliberately separate

| | `StoreContextService` / `/storefront/v1/store-context` | `CommerceContextService` / `/storefront/v1/context` |
|---|---|---|
| Answers | "Which brand's site is this?" | "What am I buying under?" |
| Owns | theme, logo, URL prefix, site switcher | market, country, currency, language |
| Changing it | navigates to another storefront URL | stays here and reprices |
| Failure mode | renders in the default brand | selectors disappear, catalogue still works |

They are not merged because the first must resolve before first paint, while the
second can legitimately fail on a site whose markets are not configured yet.
Merging them would put the theme behind a market resolution that is allowed to
return nothing.

`StoreContextService.currency()` and `.locale()` defer to the commerce context
whenever a market has resolved. That is what keeps the twelve money- and
date-formatting call sites reading one service rather than each having to know
which of the two contexts applies today.

---

## 2. The endpoint

### Canonical storefront URL

The public storefront URL carries every cache- and price-relevant scope:

```
/{country}/{storefront-url-path}/...
/in/apparel/c/kurtas
/us/apparel/p/KURTA-BLU-M-001
/ae/apparel
/uk/apparel
/de/apparel
/ca/apparel
```

The country is a candidate, not trusted context. On the first request the
storefront sends it as `X-Country`; the backend chooses an active WebsiteMarket
that supports it and validates the resulting context. If it is stale or
unsupported, the server's resolved country replaces it in the canonical URL. Legacy links such
as `/apparel` still load and are canonicalized after context resolution.

### `GET /storefront/v1/context`

Public and unauthenticated — a guest picks a market before they could hold any
token. Returns the resolved context plus everything on offer:

```jsonc
{
  "storeCode": "IN-WEB",
  "marketCode": "INDIA",
  "marketUrlPrefix": "india",
  "country": "IN", "currency": "INR", "language": "en-IN",
  "supportedCurrencies": ["INR"],
  "supportedLanguages": ["en-IN"],
  "supportedCountries": ["IN"],
  "markets": [
    { "code": "INDIA", "name": "India", "urlPrefix": "india", "isDefault": true,
      "country": "IN", "currency": "INR", "countries": ["IN"] },
    { "code": "GULF",  "name": "Gulf",  "isDefault": false,
      "country": "AE", "currency": "INR", "countries": ["AE"] }
  ],
  "headers": { "market": "X-Market", "currency": "X-Currency",
               "language": "X-Language", "country": "X-Country" }
}
```

`headers` is returned rather than left for the client to hard-code. A client that
guesses the header names is a client that silently drops the shopper's selection.

### `PUT /storefront/v1/context`

```jsonc
{ "marketCode": "GULF", "currency": "AED", "language": "en-IN", "cartId": "…" }
```

Every field is optional; a null field means "leave it alone". A PUT rather than a
GET with parameters because of the cart: moving market reprices an existing cart,
and that is a write the shopper has to be shown.

Returns `{ context, cart }` where `cart` is null unless a cart was named *and*
the market actually changed.

---

## 3. What is not trusted (§43)

| Signal | Rule |
|---|---|
| `Host` | must match a live website. Unknown host resolves **nothing** — never a default. |
| `marketCode` in the body | validated against `availableMarkets(websiteId)` where the website came from the **host**, never from the body. A live market belonging to another website is refused with 422 `context.market_unavailable`. |
| `currency` / `language` | must be in the resolved market's supported sets. |
| Stored selection in `localStorage` | re-validated server-side every load; only `[A-Za-z0-9_-]{1,40}` is ever put on a header. |

### Refusal, not silent fallback

The resolver's own rule is to **skip** an unsupported preference and inherit —
right for a stale preference arriving on an ordinary page load, where the
alternative is refusing to serve a customer whose configuration moved underneath
them.

It is wrong on `PUT`. The shopper just clicked the thing. Telling them it worked
while showing a different currency is how a customer decides the site is broken,
so an unsupported selection here is a 422 that names the supported set:

```
422 context.currency_unsupported
"This market does not offer currency 'USD'. Available: INR"
```

---

## 4. Where the selection lives

**`localStorage`, turned into request headers.** Not a cookie.

A cookie travels with every request to every URL, so the same URL would serve
different prices to different people and no shared cache in front of the app
could hold a page. Local storage keeps the choice on the device, and the
interceptor turns it into `X-Market` / `X-Currency` / `X-Language` — which a
cache can vary on.

The headers carry the **stored selection**, not the resolved context. Echoing the
resolved value back would pin the context to whatever resolved once, and a market
that later changed its default could never take effect.

A selection is stored only *after* the server accepts it. A refused choice that
got stored would be re-sent on every future request, pinning the shopper to a
market the site does not serve.

---

## 5. The `X-Store` path — and the OCC path — are now market-aware

The storefront sends `X-Store` on every call. Before this phase that header
resolved a store and stopped, which meant every market, currency and price below
it was unreachable — the whole feature would have been dead on arrival.

`X-Store` keeps its meaning (it names a store; nothing else picks a website) and
keeps its precedence. What changed is that resolution continues:

```
X-Store ─► store ─► the store's single live website ─► market ─► configuration
                 └─ none, or more than one ────────► store-only context
```

**More than one live website resolves no market rather than picking one.** Two
websites on a store are two storefronts — potentially different markets,
currencies and assortments — and choosing by row order would quietly serve the
wrong one. Ambiguity is reported as "no website".

The store-only fallback is the pre-market behaviour verbatim, including
`Accept-Language` negotiation against the store's own locales. A deployment with
no websites configured behaves exactly as it did before.

`X-Language` outranks `Accept-Language`: the first is what the shopper picked,
the second is how their device was configured. The reverse order makes a language
selector appear to do nothing on the next request.

### OCC names its site in the URL

OCC clients send no `X-Store` — the site is `/occ/v2/{baseSiteId}/…` — so nothing
bound a context for `/occ/**` at all. Every OCC endpoint resolved a store for
itself and a market never, and carts created there carried no market: priced,
stocked and discounted outside the model the storefront's carts live in. Two
surfaces over one catalogue, disagreeing about what a shopper is buying.

`StoreContextFilter` now reads the base site from the OCC path when no header is
present, so the whole OCC surface gains the market together and `X-Market` works
on it for free.

The other half was on the cart side: `CartService`'s no-context overloads
defaulted to `CartContext.NONE`, which made "I did not pass one" and "there is
none" the same thing. They now fall back to the request's own context, so a
caller cannot silently create a market-less cart on a request that had a market.

---

## 6. Switching country or market with a cart

The “Shipping to” panel lists every country assigned to every active market of
the website. Market names remain internal grouping—for example, a `GULF` market
covering `AE` and `SA` produces “United Arab Emirates” and “Saudi Arabia” radio
options. Applying one sends both its country code and backing market, then
navigates to `/{country}/{storefront}`.

`CartMarketChangeService` reprices, and **nothing is silently dropped**. Each
line comes back as `KEPT`, `REPRICED`, `UNAVAILABLE` or `OUT_OF_STOCK`, with its
old and new amounts, and `requiresConfirmation` is true when the shopper should
see the result before continuing.

The storefront honours that: the page only re-renders once the notice has been
acknowledged. A cart that quietly loses a line sends someone to checkout
believing they are buying something that is no longer there.

The cart moves when market, country, or currency changes. Country and currency
can vary inside one WebsiteMarket, so comparing market id alone would leave an
existing cart priced under the country the shopper just left.

After a successful switch the storefront does a full page reload. Every price,
delivery estimate and promotion on the page was resolved under the old market
across components that each fetched their own; re-rendering only some of them is
how a page ends up showing ₹ beside £.

---

## 7. Caching the resolution chain (§38)

Binding a context runs before anything else on every request. Measured against
the dev database before any cache existed:

| | config-table queries per request |
|---|---|
| Ordinary storefront request | **21** |
| `GET /storefront/v1/context` | **63** |

After caching, measured the same way: **4** and **2**.

### What is cached, and what is deliberately not

Three Caffeine caches, all in-process (`CacheConfig`):

| Cache | Key | Holds |
|---|---|---|
| `commerce.websites` | `host:…` / `path:…` / `store:…` | the website that claims it |
| `commerce.markets` | website id | its live markets, in precedence order |
| `commerce.configuration` | website-market id | the chain and its supported sets, **before** any selection |

**No cache key contains anything a client controls as data.** A shopper's market
code, currency and language are matched *in memory* against the cached sets —
never turned into a key, and never into a query. The market lookup was rewritten
for this: it used to run a `WHERE lower(code) = ?` per candidate.

The Host header is the one client-supplied key, and **misses on it are never
cached**. A stream of forged hosts would otherwise fill a bounded cache with
nothing and evict the websites that are real. Declining to store the empty result
costs one query per forged request — what an uncached resolver would cost anyway.

### Staleness is bounded twice

- **Eviction.** Every write method in the store module's own admin services
  carries `@EvictsCommerceConfiguration` and drops all three caches. Those
  services are the choke point every configuration write passes through, whoever
  calls them — façade, controller, test, or a future importer — so eviction
  cannot be bypassed by adding another caller. Verified live: deactivating a
  market in the back office removes it from the storefront's switcher on the very
  next request.
- **A one-minute TTL.** The safety net for anything that changes these tables
  without going through those services — a migration, a manual fix, another
  instance. Without it a missed eviction is permanent, and a market that was
  turned off keeps selling forever.

Clearing *all* entries rather than the affected key is deliberate: configuration
writes are rare and reads are constant, so over-eviction costs a few queries
while a missed targeted eviction costs a shopper priced in a market that no
longer exists.

### Two traps this hit, both worth remembering

- **Self-invocation.** `DefaultMarketResolver.resolve()` called its own
  `@Cacheable` method, which Spring's proxy never intercepts — the cache was
  decoration until the load moved to a separate bean. `CommerceConfigurationCacheIT`
  is what caught it.
- **`#result` is unwrapped.** Spring unwraps `Optional` before evaluating a SpEL
  condition, so `unless = "#result.isEmpty()"` throws at runtime; it must be
  `#result == null`.

Caches are not transactional and know nothing about a rolled-back or truncated
table, so `AbstractIntegrationTest` clears them between tests and exposes
`evictCaches()` for tests that change configuration with raw SQL.

---

## 8. Known limitations

- **A Market's own `default_currency` is not a precedence level.** The chain is
  Platform → Store → Website → WebsiteMarket, and the subset rule says a child
  narrows its parent and never widens it — so a Gulf market assigned to a website
  trading only in INR is quoted INR, whatever the Market record says. Nothing is
  mispriced, but it used to be invisible. Readiness now reports it as
  `market.currency_mismatch` (WARNING, because trading a Gulf market in INR can
  be a deliberate decision, and only the operator knows).
- **Country options carry their market's default currency.** The switcher shows
  every configured country and what its backing market would quote in; the full
  supported set for a market the shopper has not
  selected is not fetched, so the currency dropdown narrows to a single value
  until the switch is applied.
- **One resolution per market** when building the switcher's options. Markets per
  website are few; §38's cache belongs under the resolver, not in the controller,
  where it would become a second place stale configuration could be served from.
- **No IP geolocation.** It may later *suggest* a market, never select one — a
  VPN or a carrier's egress would otherwise change a shopper's prices with no
  visible cause.

---

## 9. Test coverage

| Test | Covers |
|---|---|
| `StorefrontContextIT` | reads the resolved context; `X-Market` honoured; a foreign website's market refused; unsupported currency refused with its alternatives; unknown host → 400; `X-Store` reaches a market |
| `CommerceContextResolutionIT` | `X-Store` → market; no website → store-only; two websites → no market rather than an arbitrary one |
| `MarketAdminIT` | `market.currency_mismatch` readiness warning; default-country flag round-trip |
| `commerce-context.spec.ts` | no headers before a choice; refused selection is not stored; the server's answer is adopted over what was asked; an implausible stored code is dropped; a context read failure still renders the site |
| `CommerceConfigurationCacheIT` | the caches populate; a forged host is never cached; deactivating a market stops it resolving on the next request; a rename evicts rather than waiting for the TTL |
