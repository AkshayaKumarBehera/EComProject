# Configuration Precedence

Analysis phase deliverable (§40), specifying §7's inheritance chain property by
property.

```
Platform Default → Store → Website → WebsiteMarket → Validated Customer Selection
                                                            ↓
                                                   Effective CommerceContext
```

---

## 1. The two rules that govern everything below

**NULL means inherit.** A null column, or the absence of a join-table row set,
defers to the parent. Values are never copied down into child records — if a
store changes its default currency, every market that has not overridden it
changes with it. Copying would silently freeze children at the value the parent
happened to hold on the day they were created.

**An empty set is not the same as no set.** For the collection properties
(currencies, languages, payment methods, delivery methods, warehouses,
promotions) this distinction is load-bearing:

| State | Meaning |
|---|---|
| No rows for this WebsiteMarket | Inherit the parent's set |
| Rows exist, all `enabled = false` | Deliberately offer nothing |

"Reset to Website Default" (§32) therefore **deletes** the override rows. It must
not write the parent's values into the child, which would look identical in the
UI and behave differently forever after.

---

## 2. Property table

Columns: **Owner** — the level that normally defines it. **W?** — may Website
override. **WM?** — may WebsiteMarket override. **Cust?** — may the customer
override. Fallback is always the next level up the chain.

### Identity and commercial scope

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| `brand` | Store | — | — | — | Store belongs to exactly one brand |
| `storeCode` | Store | — | — | — | Immutable after creation |
| `websiteCode` | Website | — | — | — | Unique platform-wide |
| `primaryDomain` | Website | ✓ | — | — | Unique across all websites; must be verified before activation |
| `channel` | Store | ✓ | — | — | Must be an active `store_channel` of the store |
| `market` | WebsiteMarket | — | ✓ | ✓ | Must belong to this website and be active (§9) |
| `country` | Market | — | ✓ | ✓ | Must be in `market_country` for the resolved market |

### Currency and language

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| `defaultCurrency` | Store | ✓ | ✓ | ✓ | Inherited value adopted **only if** enabled for the WebsiteMarket |
| `supportedCurrencies` | Store | ✓ | ✓ | — | WebsiteMarket set must be a subset of the Website set |
| `defaultLanguage` | Store | ✓ | ✓ | ✓ | Same support check as currency |
| `supportedLanguages` | Store | ✓ | ✓ | — | WebsiteMarket set must be a subset of the Website set |

The "only if supported" check (§13, §14) matters: inheriting a store default the
market does not offer yields a context the market cannot transact in. A failing
inherited value is **skipped**, and resolution continues up the chain.

### Catalog and assortment

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| `defaultCatalog` | Store | ✓ | ✓ | — | *Deferred* — no catalog entity exists (gap analysis §17) |
| `catalogVersion` | Store | ✓ | ✓ | — | *Deferred* |
| Product/SKU market availability | WebsiteMarket | — | ✓ | — | Shared product identity; availability per market (§6, §15) |

§15 is explicit that separate catalogs should not be created merely because
markets differ. The existing `product_store` / `product_website` visibility model
already expresses market assortment; a catalog entity is only needed for a
genuine catalog **override**.

### Pricing, promotion, inventory

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| Selling price | Store (`price_row.store_id`) | — | ✓ | — | Market row wins; store row is the fallback. **Never FX conversion** (§16) |
| Promotions | Store | ✓ | ✓ | — | Assignment, not duplication (§17) |
| Warehouses | Store | — | ✓ | — | WebsiteMarket set must be a subset of `store_warehouse` |
| Fulfilment priority | Store | — | ✓ | — | Per-market ordering overrides `store_warehouse.priority` (§18) |

### Payment, delivery, tax

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| Payment methods | Store | ✓ | ✓ | — | **Subset rule** — see §3 below (§20) |
| Delivery methods | Store | ✓ | ✓ | — | Subset rule; resolved with the delivery address (§21) |
| Tax configuration | WebsiteMarket | — | ✓ | — | Market gives context; final tax also depends on shipping destination (§19) |

### Checkout policy

| Property | Owner | W? | WM? | Cust? | Validation |
|---|:--:|:--:|:--:|:--:|---|
| `guestCheckout` | Platform | ✓ | ✓ | — | — |
| `customerRegistration` | Website | ✓ | ✓ | — | — |
| `checkoutEnabled` | Website | ✓ | ✓ | — | A market cannot enable checkout on a website where it is off |
| `codEnabled`, `codSurcharge`, `codMaxOrderValue` | Store | — | ✓ | — | COD is market-specific in practice |
| `returnWindowDays` | Store | ✓ | ✓ | — | — |
| `theme` | Store | ✓ | — | — | Must name a theme shipped in the storefront bundle (V33) |

---

## 3. The subset rule

For payment and delivery methods, a child may **restrict** but never **extend**
its parent (§20):

```
Store:          RAZORPAY, STRIPE, COD
Website:        RAZORPAY, STRIPE, COD      (inherits — no rows)
WM INDIA:       RAZORPAY, COD              (restricts)
WM USA:         STRIPE                     (restricts)
```

`WM INDIA` may not enable `PAYU`, because the store holds no merchant account
for it — there is nothing to route a payment through. Enforced at write time, so
an impossible configuration cannot be saved and then fail at checkout.

This is the current gap noted in the review of `availableMerchantAccounts()`,
which reads every merchant account globally and ignores `store_merchant_account`.
Under one store that is merely loose; under a website spanning several markets it
would offer one market's gateways to another, and it must be fixed as part of
this work.

---

## 4. Worked example (§7)

```
Platform        guestCheckout = true
Store           defaultCurrency = USD, defaultLanguage = en
Website         (inherits both — NULL)
WM INDIA        defaultCurrency = INR, defaultLanguage = en,
                supportedLanguages = [en, hi]
Customer        language = hi
```

Resolves to:

| Property | Value | Source |
|---|---|---|
| Store | GLOBAL_STORE | STORE |
| Website | GLOBAL_WEB | WEBSITE |
| Market | INDIA | WEBSITE_MARKET |
| Country | IN | WEBSITE_MARKET (market default) |
| Currency | INR | WEBSITE_MARKET |
| Language | hi | CUSTOMER_SELECTION |
| GuestCheckout | true | PLATFORM |

`hi` is adopted because it is in the market's supported set. Had the customer
asked for `fr`, resolution would have fallen back to the market default `en` —
not rejected the request, because an unsupported language preference is a stale
preference, not an attack.

The `source` column is returned by the effective-configuration API (§34) and is
what makes "why is this market showing USD" answerable in the back office
without reading the resolver's source code.

---

## 5. Known limitation — NOT NULL columns cannot express "inherit"

A level can only inherit if its column can be absent. Three columns still cannot:

| Column | Effect |
|---|---|
| `website.guest_checkout_enabled` | `PLATFORM` unreachable for `guestCheckout` |
| `website.customer_registration_enabled` | `PLATFORM` unreachable for `customerRegistration` |
| `website.checkout_enabled` | `PLATFORM` unreachable for `checkoutEnabled` |

They are `NOT NULL DEFAULT true`, so every website restates a value and the
resolver correctly reports `WEBSITE` as the source — the chain is right, the
schema simply gives it nowhere to fall through to. The corresponding fields on
`PlatformCommerceDefaults` are therefore configured but unreachable today.

`website.default_currency` and `default_locale` had the same defect and V37 fixed
it by dropping their NOT NULL. The same fix applies here, but it is larger: the
three booleans are primitives on the `Website` entity and appear in
`WebsiteAdminService.WebsiteFields`, `WebsiteAdminController`, the backoffice
website form and the storefront — 44 call sites. Changing them would alter the
admin API shape, so it is deliberately not done as a side effect of the
resolver.

**Follow-up:** make the three columns nullable, change the entity fields to
`Boolean`, and expose "inherit" in the website form (Phase 7). Until then, treat
those three as Website-owned.

## 6. What may never be inherited

| Never inherited | Why |
|---|---|
| Order commercial context | Frozen at placement; deriving it later from current configuration is forbidden (§25) |
| Cart market/currency | Must be revalidated on market change, never silently reused (§24) |
| Secrets, gateway credentials | Must not appear in effective configuration at all (§43) |
| Internal UUIDs to the storefront | Business codes are the storefront contract (§26) |
