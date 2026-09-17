# Store / Website / Market — Target ERD

Analysis phase deliverable (§40). Describes the target model, marking what
exists today, what changes, and what is new.

Legend: **[E]** exists unchanged · **[E+]** exists, gains columns · **[N]** new ·
**[N?]** new, deferred pending a decision recorded in the gap analysis §17.

---

## 1. Core hierarchy

```mermaid
erDiagram
    BRAND        ||--o{ STORE          : "owns"
    STORE        ||--o{ WEBSITE        : "hosts"
    WEBSITE      ||--o{ WEBSITE_MARKET : "operates"
    MARKET       ||--o{ WEBSITE_MARKET : "is configured as"
    MARKET       ||--o{ MARKET_COUNTRY : "covers"
    COUNTRY      ||--o{ MARKET_COUNTRY : "belongs to"

    BRAND { uuid id PK "[E]" string code "[E]" string name "[E]" }
    STORE {
        uuid   id             PK "[E]"
        string code              "[E]"
        uuid   brand_id       FK "[E+] new FK to brand"
        string status            "[E] V32"
        string default_currency FK "[E]"
        string default_locale FK "[E]"
        uuid   default_warehouse_id "[E+]"
        string theme_code        "[E] V33"
        string url_path          "[E] V34, see gap analysis R5"
    }
    WEBSITE {
        uuid   id                PK "[E]"
        uuid   store_id          FK "[E] NOT NULL, 1 store per website"
        string primary_domain       "[E] website.domain"
        uuid   default_market_id FK "[N] nullable"
        uuid   primary_channel_id FK "[E+] store_channel exists"
    }
    MARKET {
        uuid   id               PK "[E+] market table exists, reshaped"
        string code                "[E]"
        string status              "[E+] replaces active boolean"
        string default_country_code "[E+] was country"
        string default_currency  FK "[E]"
        string default_locale    FK "[E]"
        string timezone            "[N]"
    }
    MARKET_COUNTRY {
        uuid   market_id    FK "[N]"
        string country_code FK "[N]"
        bool   is_default      "[N]"
    }
    COUNTRY { string code PK "[N] no country table exists today" }
```

**The relationship that matters.** `WEBSITE_MARKET` is what makes one website
serve many countries without a website per country (§1). `Website 1:N
WebsiteMarket` and `Market 1:N WebsiteMarket` — so `GLOBAL_WEB + INDIA`,
`GLOBAL_WEB + USA` and `GLOBAL_WEB + UK` are three rows against one website.

Per §4, `Store N:M Website` is **not** implemented: `website.store_id` stays
`NOT NULL` and singular. Nothing found in the repository argues for many-to-many.

---

## 2. WebsiteMarket and its configuration

```mermaid
erDiagram
    WEBSITE_MARKET ||--o{ WM_CURRENCY        : "supports"
    WEBSITE_MARKET ||--o{ WM_LANGUAGE        : "supports"
    WEBSITE_MARKET ||--o{ WM_PAYMENT_METHOD  : "offers"
    WEBSITE_MARKET ||--o{ WM_DELIVERY_METHOD : "offers"
    WEBSITE_MARKET ||--o{ WM_WAREHOUSE       : "sources from"
    WEBSITE_MARKET ||--o{ WM_PROMOTION       : "runs"

    WEBSITE_MARKET {
        uuid   id         PK "[N]"
        uuid   website_id FK "[N]"
        uuid   market_id  FK "[N]"
        string status        "[N]"
        bool   is_default    "[N] one per website, partial unique index"
        string default_currency "[N] nullable = inherit"
        string default_locale   "[N] nullable = inherit"
        uuid   default_catalog_id "[N?] deferred, no catalog entity"
        uuid   default_catalog_version_id "[N?] deferred"
        uuid   tax_configuration_id "[N] nullable"
        bigint row_version   "[N]"
    }
    WM_CURRENCY        { uuid website_market_id FK "[N]" string currency FK "[N]" bool is_default "[N]" bool enabled "[N]" }
    WM_LANGUAGE        { uuid website_market_id FK "[N]" string locale   FK "[N]" bool is_default "[N]" bool enabled "[N]" }
    WM_PAYMENT_METHOD  { uuid website_market_id FK "[N]" uuid merchant_account_id "[N]" bool enabled "[N]" int display_order "[N]" }
    WM_DELIVERY_METHOD { uuid website_market_id FK "[N]" uuid delivery_mode_id "[N]" bool enabled "[N]" int display_order "[N]" }
    WM_WAREHOUSE       { uuid website_market_id FK "[N]" uuid warehouse_id "[N]" bool enabled "[N]" int fulfillment_priority "[N]" }
    WM_PROMOTION       { uuid website_market_id FK "[N]" uuid promotion_id "[N]" bool enabled "[N]" int priority "[N]" }
```

**Every one of those six join tables references its target by UUID, never by
entity type.** `store` depends only on `shared`, and `catalog → store`, so the
store module can never import catalog, pricing, inventory, payment or promotion
types (§39). The FK exists in the database; the Java side holds a `UUID`.

**NULL means inherit** (§7). A `WEBSITE_MARKET` row with
`default_currency = NULL` inherits from Website, then Store, then Platform. The
absence of a `WM_PAYMENT_METHOD` row set means "inherit the website's set", which
is materially different from an empty set meaning "offer nothing" — the resolver
distinguishes them, and "Reset to Website Default" (§32) deletes rows rather
than copying parent values down.

---

## 3. Scope keys that must widen

These are existing tables whose commercial scope is `store_id` alone and which
the specification requires to become market-aware.

| Table | Today | Target | Spec |
|---|---|---|---|
| `price_row` | `store_id`, `currency` | `+ market_id` nullable, market-specific wins, store row is the fallback | §16 |
| `cart` | `store_id`, `currency`, `locale` | `+ website_id`, `+ market_id`, `+ country` | §24 |
| `customer_order` | `store_id`, `currency`, `locale`, `ship_country` | `+ website_id`, `+ market_id`, `+ channel_id` — immutable after placement | §25 |
| `cms_page` / `cms_component` / `navigation_node` | `store_id` | `+ website_market_id` nullable, market row wins | §22 |
| `promotion_store` | `store_id` | joined by `WM_PROMOTION` | §17 |
| `search_*` (4 tables) | `store_id` | `+ website_market_id` nullable | §23 |

Every widening is **nullable with fallback**, never a backfilled re-key. A market
-specific price wins over the store price; absent a market price, the store price
still applies. This keeps existing data valid and lets markets be adopted one at
a time (gap analysis R2, R3).

---

## 4. Concepts held separate (§2)

The specification is explicit that these must not collapse into one entity. The
current model and the target:

| Concept | Today | Target |
|---|---|---|
| Store | `store` | unchanged; gains `brand_id` |
| Website | `website` | unchanged; gains `default_market_id` |
| Market | `market`, empty and unwired | reshaped: status, `market_country` N:M |
| WebsiteMarket | — | new, first-class |
| Country | bare `VARCHAR(2)` columns | new `country` reference table |
| Currency | `currency` | unchanged |
| Language | `locale` | unchanged |
| Channel | `store_channel` | unchanged; referenced from website/context |
| Catalog | **does not exist** | deferred (gap analysis §17) |
| CatalogVersion | **does not exist** | deferred |
| StoreLocation | `store_location` | unchanged — customer-facing address |
| Warehouse | `warehouse` | unchanged — stock-holding location |

`StoreLocation` and `Warehouse` are already separate and must stay so (§18);
`store_location_inventory_location` (V29) is the optional link between them.

---

## 5. Worked example — the §47 verification target

```
BRAND        Kalā
  └── STORE  GLOBAL_FASHION_STORE     default: USD / en
        └── WEBSITE  GLOBAL_WEB       www.myfashion.com
              ├── WEBSITE_MARKET  GLOBAL_WEB + INDIA   default INR, [en, hi]   is_default
              │     └── MARKET  INDIA   → MARKET_COUNTRY: IN (default)
              ├── WEBSITE_MARKET  GLOBAL_WEB + USA     default USD, [en]
              │     └── MARKET  USA     → MARKET_COUNTRY: US (default)
              └── WEBSITE_MARKET  GLOBAL_WEB + UK      default GBP, [en]
                    └── MARKET  UK      → MARKET_COUNTRY: GB (default)
```

One website, one domain, three markets. Switching INDIA → USA → UK changes the
resolved `CommerceContext` and nothing about the website.

A market spanning several countries is the same shape — `MARKET
NORTH_AMERICA → MARKET_COUNTRY: US (default), CA` — which is why
`MARKET_COUNTRY` is N:M and why no code may assume one country per market (§3).
