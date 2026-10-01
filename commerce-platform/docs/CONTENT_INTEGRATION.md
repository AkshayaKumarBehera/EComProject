# Content Integration

The Commerce Platform supports both a built-in CMS and an external headless CMS.
Both delivery modes expose the same page/component contract to the storefront,
so changing the authoring system does not change rendering code.

Companion to [EXTERNAL_API_CONFIGURATION.md](EXTERNAL_API_CONFIGURATION.md),
whose mechanism this uses unchanged, and
[STOREFRONT_COMMERCE_CONTEXT.md](STOREFRONT_COMMERCE_CONTEXT.md), which resolves
the market content is fetched for.

---

## 1. One delivery contract, two authoring modes

Local delivery, Backoffice authoring, external imports, and runtime external
reads are independent switches. This supports local-only, external-only, and
hybrid deployments without a code change. The old `commerce.content.provider`
setting remains as a compatibility override, but new deployments should use the
switches below.

The local model keeps the SAP WCMS concepts already present in the schema:
page templates, named slots, ordered flexible components, locale-specific
content, visibility windows, and a draft/published/archive lifecycle.

Backoffice uses `/admin/v1/cms/pages`. An external integration account uses:

```http
PUT /admin/v1/cms/pages/{code}/import
Authorization: Bearer <staff/service JWT with CONTENT_MANAGER role>
Content-Type: application/json
```

The payload is the same page input used by Backoffice and includes `storeId`,
`locale`, `pageType`, optional visibility dates, `externalProvider`,
`externalId`, and ordered `{type,name,slot,position,fields}` components. Imports
always return the page to draft so an upstream change cannot silently alter a
live storefront; publishing remains an explicit operation.

## 2. The module

`backend/content` owns no tables. It exposes `ContentDirectory` and one adapter.

```
ContentController (app)
      │  slug + resolved CommerceContext
      ▼
ContentDirectory (content.api)
      ▼
HeadlessCmsContentDirectory ──► ResilientHttpExecutor ──► the CMS
                                 (breaker, retry, bulkhead, time limit)
```

The adapter asks `ExternalApiEndpointResolver` for a base URL by the logical name
`content` and never learns whether it got the real CMS or the mock. No mode check
appears in business code, exactly as for payment, logistics and vendor.

## 3. Content is fetched per market (§22)

The request carries the whole resolved context — website, market, country,
language:

```
GET {cms}/pages/home?website=IN-WEB&market=GULF&country=AE&language=en-IN
```

The same slug is a **different page** in a different market. The Gulf home page is
not the Indian one translated: different campaign, different products, different
law about what an advert may claim. Passing only a store code would quietly make
those the same page.

The market comes from the server-resolved context, never from the request. A
browser that could name its own market would be choosing which country's
advertising it sees.

## 4. Absent is not broken — the distinction everything rests on

Two situations look identical from outside, and conflating them is the failure
this integration is shaped to prevent:

| Situation | CMS answers | Platform returns | Storefront |
|---|---|---|---|
| Nothing published for this market | `404` | `200`, `published: false`, no components | renders its own fallback |
| CMS unreachable, 5xx, timeout, breaker open | — | `503 content.unavailable` | renders its fallback **and** something is alerting |

An empty page on outage is the tempting shortcut: the home page still renders
without a hero, so nothing looks broken. That is exactly the problem — the
campaign would be silently missing in every market, every response would be a
200, and no alert would fire. The `available` flag on the response carries the
same distinction to any client that wants it.

A `404` is therefore an *answer*, and is excluded from the circuit breaker: one
market without a campaign this week must not take content down for every market.

## 5. Fields are passed through, not reshaped

A component is `{id, type, position, fields}` where `fields` is the CMS's own
payload, handed on as authored. The platform does not interpret it.

`type` is a string rather than an enum for the same reason: the set of block
types is the CMS's to extend, and an enum here would mean a platform release
every time marketing adds a block. Reshaping payloads would mean one every time a
template gains a field — which is the coupling a headless CMS is bought to avoid.

Rendering is the storefront's job.

## 6. Resilience policy, and why it differs from the others

| | payment / logistics | content |
|---|---|---|
| Read timeout | 15–20s | **3s** |
| Retry attempts | 3 | **2**, 200ms apart |
| Breaker opens at | 50% | **40%** |
| Recovers after | 30–60s | **15s** |
| Bulkhead | 12–16 concurrent | **24 concurrent** |

Payment and fulfilment calls move money and parcels: a timeout there may mean
re-charging or re-dispatching something real, so waiting is usually cheaper than
retrying. A content read has a **person waiting for a page** and an acceptable
page behind it without the campaign block, so failing fast is the better trade.

The bulkhead is the widest of any integration because every page view can make
one of these — and that cap is what stops a slow CMS holding open the worker
threads the storefront needs for catalogue and cart.

One breaker **per market**, not one for "the CMS": a CMS commonly fronts each
market with its own space, and a misconfigured new market must not open the
breaker serving the market actually taking orders.

## 7. Configuration

```yaml
commerce:
  content:
    local-delivery-enabled: ${COMMERCE_CONTENT_LOCAL_DELIVERY_ENABLED:false}
    local-authoring-enabled: ${COMMERCE_CONTENT_LOCAL_AUTHORING_ENABLED:true}
    external-import-enabled: ${COMMERCE_CONTENT_EXTERNAL_IMPORT_ENABLED:true}
    external-pull-enabled: ${COMMERCE_CONTENT_EXTERNAL_PULL_ENABLED:true}
    delivery-precedence: ${COMMERCE_CONTENT_DELIVERY_PRECEDENCE:local-first}

external-apis:
  integrations:
    content:
      mode: ${EXTERNAL_APIS_CONTENT_MODE:}        # blank = inherit default-mode
      real:
        base-url: ${EXTERNAL_APIS_CONTENT_REAL_BASE_URL:}
      mock:
        base-url: ${EXTERNAL_APIS_CONTENT_MOCK_BASE_URL:http://localhost:9090/mock/content/v1}
commerce:
  content:
    connect-timeout: ${COMMERCE_CONTENT_CONNECT_TIMEOUT:2s}
    read-timeout: ${COMMERCE_CONTENT_READ_TIMEOUT:3s}
```

Common combinations:

| Deployment | Local delivery | Local authoring | External import | External pull |
|---|---:|---:|---:|---:|
| Built-in CMS only | true | true | false | false |
| External runtime only | false | false | false | true |
| External push/synchronized | true | optional | true | false |
| Hybrid/failover | true | optional | optional | true |

When both delivery sources are enabled, `delivery-precedence` is either
`local-first` or `external-first`. A missing/unpublished page is looked up in the
secondary source. If the primary external CMS is unavailable, a published local
copy is served when present; otherwise the request remains a `503`. Starting the
application with both delivery sources disabled fails fast because no storefront
content provider could answer requests.

Turning `local-authoring-enabled` off keeps local content readable but rejects
Backoffice mutations. Turning `external-import-enabled` off rejects the import
endpoint independently of runtime external reads.

**The real base URL is deliberately blank.** No CMS vendor is contracted, and a
deployment that sets `REAL` without supplying one fails at resolution rather than
issuing requests to `null/pages/home` and reading the resulting 404 as "nothing
published" — which would render every market's fallback page with nothing
reporting a fault.

## 8. The mock

`commerceapimocks` serves `GET /mock/content/v1/pages/{slug}`. The contract is
**proposed, not transcribed** — like the notification mock, there is no contracted
vendor to match, so it is kept to the smallest shape a headless CMS could
plausibly serve.

It deliberately does two things a lazier mock would not:

- **Varies the page by market.** A mock returning the same content everywhere
  would let market-specific content look implemented while nothing varied — the
  exact §22 bug, hidden by the test double meant to prove it works.
- **Answers 404 for any slug but `home`.** Without a real "not published" case,
  the distinction in §4 is untestable.

## 9. Test coverage

| Test | Covers |
|---|---|
| `ContentIntegrationIT` | a published page over real HTTP; fields passed through unreshaped; the same slug differing by market; an unpublished slug reported as `published: false` |
| `ContentUnavailableIT` | a dead endpoint raising `ContentUnavailableException` — the real adapter, executor and mapping, not a hand-thrown exception |

Both run against `commerceapimocks` in its own Spring context over real HTTP.
Nothing is stubbed: the only difference from production is the URL the resolver
returns.

## 10. Current boundaries

- **Storefront rendering.** `home.data.ts` is still static. The read path now
  exists; wiring the page to it is the next step, and needs the listing endpoint
  that file also documents as missing.
- **Visual preview and drag/drop.** The first Backoffice editor manages ordered
  components and raw JSON fields; an iframe/WYSIWYG preview protocol like
  SmartEdit can be layered on without changing the persisted model or API.
- **Caching.** Every page view currently makes a CMS call. The §38 cache
  infrastructure fits, but content is the one thing whose invalidation this
  platform cannot observe — a TTL is the only honest option, and picking it
  needs the vendor's own caching behaviour to be known.
- **Navigation and non-page content.** Only `pages/{slug}` is consumed.
