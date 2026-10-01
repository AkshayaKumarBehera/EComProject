# Phase 4 — Target Database Design (ERD)
## Multi-Store Fashion-Commerce Platform · PostgreSQL

Companion to [migration-phase1-2-discovery.md](migration-phase1-2-discovery.md) (the Phase 1+2 analysis this design is derived from) and [migration-phase4-target-schema.sql](../sql/migration-phase4-target-schema.sql) (the complete runnable DDL — **102 tables**, Flyway-V1 style). This document explains the design; the SQL file is the authoritative definition.

This is a **capability-driven design, not a mechanical ItemType→table conversion**. Every schema decision below names the SAP Commerce mechanism it preserves, transforms, or deliberately abandons.

---

## 1. Decisions taken on the open questions

The Phase 1+2 report left 18 open questions (§6 there). A schema can't be built without answering the structural ones, so the following **working defaults** were chosen — each flagged with what changes if you decide differently. All were picked so that reversing them later is an `ALTER`, not a redesign.

| # | Question | Default taken | If you decide otherwise |
|---|---|---|---|
| Q4 | Variant granularity | **Variant = full SKU**: `product_variant` is independently priceable (own `price_row`s) and stockable (own `stock_level`s). Style-level pricing still works — `price_row.product_id` prices all SKUs of a style at once | Nothing to change; both levels already supported |
| Q5 | Attribute template scope | **Scoped per category** (`category_attribute`) — a Saree and a Sneaker carry different attribute sets, mirroring `ClassAttributeAssignment` | Drop `category_attribute`, treat all `attribute_definition`s as global |
| Q6/Q7 | Multi-store topology | **Shared master catalog + per-store overlays**: one `product` table, `product_store` visibility, store-scoped `price_row`s, store-scoped CMS/promotions. Multi-brand on shared infra, not isolated tenants | True multi-tenancy would add `tenant_id` discriminators or schema-per-tenant — a structural change; decide before build |
| Q11 | Staged/live pipeline | **No dual-row catalog versioning** (the biggest simplification vs. hybris). Lifecycle = `status` columns (`DRAFT → PENDING_APPROVAL → ACTIVE/PUBLISHED → ARCHIVED`) + `product_store.published_at` + `promotion_version` audit history. The hybris `uniqueKeyAttributeQualifier` sync machinery is not reproduced | If true structural diffing between draft and live is later required, add revision tables per entity — the natural keys (`code`, `sku`) are already in place to support it |
| Q2 | B2B room | **Reserved, not built**: `organization` table (minimal materialized-path tree), nullable `customer.organization_id` / `customer_order.organization_id`, `AWAITING_APPROVAL` in the order-status enum | Full B2B adds budgets/cost-centers/approval-workflow tables later without touching existing ones |
| Q18 | Guest checkout | **Supported**: nullable `customer_id` + `cart.guest_token` / `customer_order.guest_lookup_token` (the hybris guid pattern), `CHECK (customer_id IS NOT NULL OR guest_email IS NOT NULL)` | — |
| Q1 | Marketplace | **Single-seller** schema. No vendor/commission tables | Multi-seller adds `seller` + `seller_id` on product/consignment + settlement tables — additive |
| Q3 | PSP | Gateway-agnostic: `payment_transaction_entry` supports both staged auth→capture (cards) and collapsed `SALE` (UPI/wallets) as entry types | — |
| Q10 | Split shipment | **Supported but not forced**: `consignment` is 1..n per order; the common case is exactly one | — |
| Q9 | Saga durability | **Persisted state machine**: `fulfilment_process` (current state + JSONB context) + `process_event_inbox` (the `<wait><event>` analog) — survives restarts and multi-day waits by construction | A workflow engine (Temporal/Camunda) would own this state instead; drop these two tables |

### Global conventions

- **UUID PKs** (`gen_random_uuid()`), snake_case singular table names.
- **Audit**: `created_at`/`updated_at` + `row_version` (JPA `@Version` optimistic lock) on every mutable business table.
- **Enums as `VARCHAR` + `CHECK`** — cheaper to evolve via Flyway than native Postgres enums.
- **Money**: `NUMERIC(19,4)` + ISO `CHAR(3)` currency. India-specifics are first-class: `mrp` on price rows, `hsn_code` + per-line `tax_rate` snapshots for GST invoices, PIN-code address shape.
- **Localized values**: companion `*_translation` tables keyed `(owner_id, locale)` — the hybris localized-attribute pattern normalized (12 translation tables; never N nullable columns per language).
- **JSONB only where content is dynamic by design** (7 places, each justified inline): rule condition/action trees + parameter schemas, flex CMS component payloads, gateway property bags, saga state, webhook payloads, outbox payloads.
- **Order immutability**: orders snapshot everything (addresses as columns, product name/sku/price per line) — no live FKs that could rewrite history. `order_entry.variant_id` is nullable precisely so catalog deletions never corrupt past orders.

---

## 2. Context map

```mermaid
flowchart LR
    subgraph Reference
        STORE[Store & Locale]
    end
    subgraph Customer-side
        CUST[Identity & Customer]
        CS[Customer Service / ASM]
    end
    subgraph Catalog-side
        CAT[Catalog & Product]
        PRICE[Pricing & Tax]
        INV[Inventory]
        SRCH[Search Config]
        CMS[CMS / Content]
    end
    subgraph Selling-side
        PROMO[Promotion & Rules]
        COUP[Coupons]
        CART[Cart]
        ORD[Order & Fulfilment]
        PAY[Payment]
    end
    STORE --> CAT & PRICE & CMS & CART & ORD & PROMO
    CUST --> CART & ORD & COUP & CS
    CAT --> PRICE & INV & CART & PROMO & SRCH
    PROMO --> COUP
    CART --> ORD
    ORD --> PAY
    ORD -.->|outbox events| KAFKA((Kafka))
```

---

## 3. Store & Locale

*SAP pattern kept:* `BaseSite`/`BaseStore` request-scoped context, including **`order_process_code`** — the per-store fulfilment-process-variant selector.

```mermaid
erDiagram
    store ||--o{ store_locale : "enabled locales"
    store ||--o{ store_currency : "accepted currencies"
    locale ||--o{ store_locale : ""
    currency ||--o{ store_currency : ""
    store {
        uuid id PK
        varchar code UK
        varchar default_locale FK
        char3 default_currency FK
        varchar order_process_code "per-store saga variant"
        boolean net_pricing "gross default (MRP incl. GST)"
    }
```

---

## 4. Identity & Customer

*SAP patterns kept:* guest→registered conversion, address book (mutable) + order-time snapshot (immutable), consent tracking (DPDP Act), **customer segments as first-class entities** replacing hybris's dynamic-enum user price/discount groups. *Reserved:* minimal `organization` (materialized-path, the `OrgUnit` shape) for a future B2B channel.

```mermaid
erDiagram
    customer ||--o{ address : "address book"
    customer }o--o| organization : "B2B reserved (nullable)"
    customer ||--o{ customer_segment_member : ""
    customer_segment ||--o{ customer_segment_member : ""
    customer ||--o{ customer_consent : ""
    consent_template ||--o{ customer_consent : ""
    organization ||--o{ organization : "parent (materialized path)"
    customer {
        uuid id PK
        varchar email "unique only for REGISTERED"
        varchar customer_type "REGISTERED | GUEST"
        varchar status "ACTIVE | DISABLED | CLOSED"
        uuid default_shipping_address_id FK
        uuid organization_id FK "nullable"
    }
    address {
        uuid id PK
        varchar recipient_name
        varchar postal_code "PIN"
        char2 country "IN"
    }
```

Uniqueness nuance carried from hybris: email is unique **only among registered customers** (partial unique index) — guests may reuse an email across orders, then convert.

---

## 5. Catalog & Product

The largest context. *SAP patterns kept:* schema-less variant axes (`GenericVariantProduct` → first-class `variant_axis` model — adding "Fabric" as an axis is a data change, not a migration), classification EAV → category-scoped attribute templates, typed product references, media renditions (`MediaContainer` → `media_rendition`), DAG category tree (`Cat2CatRel` → `category_parent`, a dress cross-listed under "New Arrivals" **and** "Party Wear"). *Dropped:* dual Staged/Online rows, `VariantType` code generation, Jalo dynamic-attribute handlers.

```mermaid
erDiagram
    product ||--o{ product_variant : "style -> SKUs"
    product ||--o{ product_translation : ""
    product ||--o{ product_category : ""
    category ||--o{ product_category : ""
    category ||--o{ category_parent : "DAG (multi-parent)"
    product ||--o{ product_store : "per-store visibility"
    store ||--o{ product_store : ""
    brand ||--o{ product : ""
    product_variant ||--o{ product_variant_axis_value : "one value per axis"
    variant_axis ||--o{ variant_axis_value : "ordered values"
    variant_axis_value ||--o{ product_variant_axis_value : ""
    category ||--o{ category_attribute : "attribute template"
    attribute_definition ||--o{ category_attribute : ""
    attribute_definition ||--o{ attribute_option : "enum values"
    product ||--o{ product_attribute_value : "EAV rows"
    attribute_definition ||--o{ product_attribute_value : ""
    media ||--o{ media_rendition : "thumbnail/zoom/hero"
    product ||--o{ product_media : "gallery, ordered"
    product_variant ||--o{ product_media : "colour-specific shots"
    product ||--o{ product_reference : "cross-sell / complete-the-look"
    customer ||--o{ wishlist : ""
    wishlist ||--o{ wishlist_entry : ""
    product {
        uuid id PK
        varchar code UK "style code"
        varchar status "DRAFT|PENDING_APPROVAL|ACTIVE|ARCHIVED"
        timestamptz online_from
        timestamptz online_to
        uuid tax_class_id FK
        uuid price_group_id FK
    }
    product_variant {
        uuid id PK
        varchar sku UK
        varchar ean
    }
    product_attribute_value {
        uuid id PK
        varchar locale "null = not localized"
        text string_value "exactly one value column set (CHECK)"
        uuid option_id FK
    }
```

Key constraint choices:
- `product_variant_axis_value` PK is `(variant_id, axis_id)` — **one value per axis per SKU**, enforced in the database, not the app.
- `product_attribute_value` has `CHECK (num_nonnulls(string, number, boolean, date, option) = 1)` — a typed EAV, not a stringly-typed one. `facetable`/`searchable` flags on `attribute_definition` make this table the **single source of truth for search facets** (the classification→Solr-facet pattern, pointed at Elasticsearch).
- `wishlist_entry.variant_id` nullable — wishlist a style now, pick the size later.

---

## 6. Pricing & Tax

*SAP pattern kept:* the europe1 `PDTRow` dimensional shape — **price = f(target, segment, store, currency, qty-break, date-range)** — with groups as real tables instead of dynamic enums. One `price_row` table serves SKU-level, style-level, and group-level pricing via an exclusive-arc `CHECK` (exactly one of `variant_id | product_id | price_group_id`).

```mermaid
erDiagram
    product_variant ||--o{ price_row : "SKU price"
    product ||--o{ price_row : "style price"
    price_group ||--o{ price_row : "group price"
    customer_segment ||--o{ price_row : "segment-scoped (nullable)"
    store ||--o{ price_row : "store-scoped (nullable)"
    tax_class ||--o{ tax_rate : "GST slabs over time"
    tax_class ||--o{ product : ""
    price_row {
        uuid id PK
        char3 currency
        int min_qty "qty break (future wholesale)"
        timestamptz valid_from "sale windows"
        timestamptz valid_to
        numeric amount
        numeric mrp "strike-through MRP"
    }
    tax_rate {
        numeric rate "0.0500 / 0.1200"
        numeric min_item_value "GST value-threshold rule"
        varchar region "null = all India"
    }
```

India-specific: `tax_rate.min_item_value` models GST's value-threshold slabs for apparel (≤₹1,000 vs above); `tax_class.hsn_code` + per-order-line `hsn_code`/`tax_rate` snapshots satisfy GST invoice requirements. Seasonal sales are just `price_row`s with `valid_from/valid_to` — no separate "sale price" mechanism (matching how europe1 handled date-ranged pricing).

---

## 7. Inventory

Minimal correct core (this context was flagged in Phase 1+2 as needing its own deeper pass): per-warehouse stock with an on-hand/reserved counter pair, store→warehouse sourcing priority, and expiring reservations tied to a cart or order.

```mermaid
erDiagram
    warehouse ||--o{ stock_level : ""
    product_variant ||--o{ stock_level : "per SKU per warehouse"
    stock_level ||--o{ stock_reservation : "HELD -> CONFIRMED | EXPIRED"
    store ||--o{ store_warehouse : "sourcing priority"
    warehouse ||--o{ store_warehouse : ""
    stock_level {
        int quantity_on_hand "CHECK >= 0"
        int quantity_reserved "CHECK >= 0"
    }
    stock_reservation {
        varchar reference_type "CART | ORDER"
        timestamptz expires_at "checkout hold TTL"
    }
```

---

## 8. Promotion & Rule Engine

The Phase 5–7 centerpiece. *SAP patterns kept:* the **definition-metadata catalog** (`rule_condition_definition`/`rule_action_definition` — the business-configurable building-block registry, each row naming its evaluator/executor strategy bean), rule groups with exclusivity, priority/max-runs, the **`PromotionResult` + consumed-entries audit trail**, version history for published rules, and the derived product/category index (`ProductForPromotionSourceRule` analog) so the storefront can answer "which promotions touch this product" without evaluating rules. *Transformed:* the authored condition/action tree is **queryable JSONB, not an opaque CLOB** — fixing the single worst migration hazard found in the source system. *Dropped:* Drools/KIE entirely — a Spring-side interpreter walks the JSON tree against a cart fact object; the compile→DRL→KieModule pipeline has no schema footprint at all.

```mermaid
erDiagram
    rule_condition_definition ||..o{ promotion : "referenced by code in conditions JSONB"
    rule_action_definition ||..o{ promotion : "referenced by code in actions JSONB"
    rule_group ||--o{ promotion : "exclusive groups"
    promotion ||--o{ promotion_translation : "fired / potential messages"
    promotion ||--o{ promotion_store : "store scoping"
    promotion ||--o{ promotion_version : "publish history (rollback)"
    promotion ||--o{ promotion_product_index : "derived on publish"
    promotion ||--o{ promotion_category_index : "derived on publish"
    promotion ||--o{ promotion_result : ""
    customer_order ||--o{ promotion_result : ""
    promotion_result ||--o{ promotion_applied_action : "typed effects"
    promotion_result ||--o{ promotion_consumed_entry : "audit: which lines, qty, adjusted price"
    order_entry ||--o{ promotion_consumed_entry : ""
    promotion {
        uuid id PK
        varchar status "UNPUBLISHED|PUBLISHED|MODIFIED|INACTIVE|ARCHIVED"
        int priority
        int max_runs_per_order
        jsonb conditions "authored tree (GIN-indexed)"
        jsonb actions
        int published_version
    }
    rule_condition_definition {
        varchar code UK "cart_total, qualifying_products, target_segments, qualifying_coupons"
        jsonb parameter_schema "JSON-Schema of params"
        varchar evaluator_key "Spring strategy bean"
        boolean allows_children "AND/OR groups"
    }
```

The full mechanic catalog from the discovery (fixed price, percentage, BOGO, multi-buy, stepped multi-buy, bundle, partner, threshold-discount/-gift/-delivery, plus message triggers) is expressed as **seed rows** in the two definition tables plus their executor strategies — data, not schema, exactly as the modern SAP engine does it. `promotion_result.promotion_version` pins every fired result to the exact published version that produced it.

---

## 9. Coupons

*SAP pattern kept — the most important one:* a **coupon is an identity/eligibility object, not a discount**. It produces money off only by activating a promotion (via `coupon_promotion` + a `qualifying_coupons` condition in the rule tree). Also kept: single-vs-multi-code split, **signature-verified bulk code generation without a row per code** (`coupon_generated_batch` + `code_generation_config`; the signing key lives in a vault, only its reference is stored), redemption rows written at order placement and deleted on cancellation, per-customer/total caps enforced in service code against `coupon_redemption`. Per the master brief: **applied codes are normalized rows** (`cart_coupon`/`order_coupon`), never a string collection.

```mermaid
erDiagram
    coupon ||--o{ coupon_promotion : "activates"
    promotion ||--o{ coupon_promotion : ""
    code_generation_config ||--o{ coupon : "MULTI_CODE shape"
    coupon ||--o{ coupon_generated_batch : "bulk export"
    coupon ||--o{ customer_coupon : "targeted / loyalty assignment"
    customer ||--o{ customer_coupon : ""
    cart ||--o{ cart_coupon : "normalized applied codes"
    customer_order ||--o{ order_coupon : "placement snapshot"
    coupon ||--o{ coupon_redemption : "written on placement, removed on cancel"
    customer_order ||--o{ coupon_redemption : ""
    coupon {
        uuid id PK
        varchar code UK "couponId; = redeemable code for SINGLE_CODE"
        varchar coupon_type "SINGLE_CODE | MULTI_CODE"
        int max_total_redemptions
        int max_redemptions_per_customer
    }
```

---

## 10. Cart, Order & Fulfilment

*SAP patterns kept:* the calculation pipeline persists its results onto the cart (subtotal/discount/tax/delivery/grand total + `calculated` dirty flag); checkout steps mutate the cart independently; **order = immutable snapshot** (denormalized address columns, per-line sku/name/price copies); the **durable, event-resumed fulfilment saga** — reimplemented as `fulfilment_process` (persisted state machine, per-store `process_code` variant) + `process_event_inbox` (the `<wait><event>` checkpoint analog, fed by Kafka consumers/webhooks); consignments as 1..n sub-flows; returns as a first-class state machine (QC pass/fail included — critical for Indian fashion return rates).

```mermaid
erDiagram
    cart ||--o{ cart_entry : ""
    cart ||--o{ cart_coupon : ""
    customer ||--o{ cart : "nullable (guest_token)"
    store ||--o{ cart : ""
    product_variant ||--o{ cart_entry : ""
    cart ||--o| customer_order : "placement"
    customer_order ||--o{ order_entry : "immutable snapshots"
    customer_order ||--o{ order_status_history : ""
    customer_order ||--|| fulfilment_process : "persisted saga"
    fulfilment_process ||--o{ process_event_inbox : "wait-for-event checkpoints"
    customer_order ||--o{ consignment : "1..n shipments"
    consignment ||--o{ consignment_entry : ""
    order_entry ||--o{ consignment_entry : ""
    customer_order ||--o{ return_request : ""
    return_request ||--o{ return_entry : ""
    order_entry ||--o{ return_entry : ""
    delivery_mode ||--o{ delivery_cost : "threshold ladder per store/currency"
    customer_order {
        uuid id PK
        varchar order_number UK "human-readable"
        varchar status "incl. AWAITING_APPROVAL (B2B reserved)"
        varchar guest_lookup_token UK "guest order access"
        varchar ship_line1 "snapshot columns, not FKs"
        varchar delivery_mode_code "snapshot"
    }
    order_entry {
        uuid variant_id FK "nullable - survives catalog deletions"
        varchar sku "snapshot"
        numeric tax_rate "GST snapshot"
        varchar hsn_code "GST invoice line"
        boolean is_gift "free-gift promotion line"
    }
    return_request {
        varchar status "REQUESTED..QC_PASSED|QC_FAILED..REFUNDED"
        varchar reason "SIZE_ISSUE | DAMAGED | ..."
    }
```

`delivery_cost` rows keyed by `min_order_value` give the threshold ladder ("free shipping above ₹999") declaratively — the `OrderThresholdChangeDeliveryModePromotion` capability without needing a promotion for the common case.

---

## 11. Payment

*SAP patterns kept:* the **append-only transaction/entry ledger** (never UPDATE an entry; status on the header is derived), the normalized three-value gateway outcome (ACCEPT/REVIEW/DECLINE), a per-entry **idempotency `request_id`** (unique per transaction), the JSONB `properties` escape hatch so new gateways never force schema churn, and **webhook dedup by unique constraint** (`(source, event_key)`) with land-then-process semantics. Entry types cover both card rails (AUTHORIZATION→CAPTURE) and UPI/wallet rails (single SALE).

```mermaid
erDiagram
    customer ||--o{ payment_instrument : "tokenized methods"
    customer_order ||--o{ payment_transaction : ""
    payment_transaction ||--o{ payment_transaction_entry : "append-only ledger"
    payment_instrument ||--o{ payment_transaction : "optional"
    payment_transaction_entry {
        varchar entry_type "AUTHORIZATION|CAPTURE|SALE|REFUND|VOID|STATUS_CHECK"
        varchar outcome "ACCEPT|REVIEW|DECLINE|ERROR"
        varchar request_id "idempotency key, UNIQUE per txn"
        jsonb properties "gateway escape hatch"
    }
    webhook_event {
        varchar source "razorpay, delhivery..."
        varchar event_key "UNIQUE(source, event_key) = dedup"
        jsonb payload "land-then-process"
    }
```

---

## 12. CMS / Content

*SAP patterns kept:* **page → slot → component**, page templates declaring named slots with allowed component types, **pages bound to catalog objects** (a `CATEGORY` page resolves contextually, not by URL), the **flex component** (`component_type` + JSONB `config` + localized JSONB `content` — marketing adds new block kinds without a deploy), audience **restrictions** on pages and components (segment/category/product/time/campaign, positive or negative), draft→approval→published lifecycle with `valid_from/to` scheduling, and store-scoped navigation trees.

```mermaid
erDiagram
    page_template ||--o{ template_slot : "declares slots + allowed types"
    page_template ||--o{ cms_page : ""
    store ||--o{ cms_page : ""
    cms_page ||--o{ cms_page_translation : "title / SEO"
    cms_page ||--o{ page_slot_component : "ordered per slot"
    cms_component ||--o{ page_slot_component : "reusable across pages"
    cms_component ||--o{ cms_component_translation : "localized content JSONB"
    cms_page ||--o{ cms_restriction : "audience targeting"
    cms_component ||--o{ cms_restriction : ""
    store ||--o{ navigation_node : ""
    navigation_node ||--o{ navigation_node : "tree"
    cms_page {
        varchar page_type "CONTENT|PRODUCT|CATEGORY|LANDING|HOME"
        uuid bound_category_id FK "contextual resolution"
        varchar status "DRAFT|PENDING_APPROVAL|PUBLISHED|ARCHIVED"
    }
```

The delivery API contract from the discovery (`GET /stores/{id}/pages?slug=…` → page → slots → typed components) reads straight off this shape with three joins.

---

## 13. Supporting contexts

**i18n label store** (`localized_label`): DB-backed UI copy keyed `(key, locale, store, scope)` — editable without redeploy, the capability the discovery flagged as valuable for a Hindi/English/regional platform. The richer machine-translate→approve workflow is deferred; this table is its foundation.

**Search config**: index mappings live in code (Elasticsearch), but the three business-editable pieces are tables — `search_synonym` (term groups per locale: kurta/kurti), `keyword_redirect`, and `search_boost_rule` (BOOST/BURY/PIN per category or query — the adaptive-search merchandising pattern, phase-2 UI). Facets need no config table at all: `attribute_definition.facetable` drives them.

**Customer service & ASM**: `support_ticket` + `ticket_message`, and — the important one — `agent_activity_log`: the **impersonation audit** (who really did what, on behalf of whom). The ASM session itself stays session-state (Spring Security act-as), exactly as in the source system; only the audit is persisted.

**Event outbox** (`event_outbox`): transactional Kafka publishing — written in the same transaction as the business change, relayed by a publisher (or Debezium). This is the from-scratch answer to the discovery's headline finding that the source platform has **no message broker at all**; it replaces `outboundsync`/`deltadetection` polling with proper event-carried state transfer.

```mermaid
erDiagram
    support_ticket ||--o{ ticket_message : ""
    customer ||--o{ support_ticket : ""
    customer_order ||--o{ support_ticket : ""
    event_outbox {
        varchar aggregate_type "ORDER | PRODUCT | STOCK"
        varchar event_type "order.placed, payment.capture.succeeded"
        jsonb payload
        timestamptz published_at "null = pending relay"
    }
```

---

## 14. Table census & SAP traceability

102 tables across 14 groups (translation and join tables counted individually):

| Context | Tables | Key SAP mechanisms preserved |
|---|---|---|
| Store & Locale | 5 | BaseSite/BaseStore, per-store process variant |
| Identity & Customer | 7 | Guest conversion, address book, consent, segments-as-entities, OrgUnit reservation |
| Catalog & Product | 26 | Schema-less variant axes, classification EAV, DAG categories, MediaContainer renditions, typed references, per-store overlay, wishlist |
| Pricing & Tax | 4 | europe1 PDTRow dimensional shape, groups as tables |
| Inventory | 4 | Warehouse sourcing priority, reservation holds |
| Promotion & Rules | 12 | Definition metadata catalog, JSONB rule trees (CLOB fixed), groups/priority/max-runs, result + consumed-entry audit, version history, product/category index |
| Coupons | 6 | Coupon-as-identity, signed bulk codes, normalized applied codes, redemption lifecycle |
| Cart / Order / Fulfilment | 16 | Calc-pipeline results, immutable order snapshots, persisted saga + event inbox, consignments, first-class returns, delivery-cost threshold ladder |
| Payment | 4 | Append-only ledger, idempotency keys, webhook dedup |
| CMS | 10 | Page/slot/component, flex components, restrictions, contextual pages, navigation |
| i18n | 1 | DB-backed label store |
| Search config | 3 | Synonyms/redirects/boost rules; facets driven by EAV flags |
| Customer service | 3 | Ticketing + impersonation audit |
| Eventing | 1 | Transactional outbox (net-new — no SAP counterpart exists) |

**Deliberately absent** (and why): catalog-version dual rows (Q11 default), Drools artifacts (`DroolsRule`/`KIEModule` — no engine), legacy promotion/voucher types (dead at runtime in the source already), B2B budgets/cost-centers/approval tables (deferred; slots reserved), punchout/CPQ/Data-Hub anything (dropped in Phase 2), Jalo metadata (`ComposedType`/`AttributeDescriptor` — JPA entities are the type system now).

---

## 14b. Schema V2 — apparel, pickup, reviews, notifications, compiled rules

Applied after the [brief reconciliation](migration-brief-reconciliation.md). **123 tables** (was 108). Fifteen new tables plus column additions.

### Apparel model — the three tiers in practice

| Tier | Concepts | Mechanism |
|---|---|---|
| **1 — Variant dimensions** | Size, Color | `variant_axis` / `variant_axis_value` (unchanged) |
| **2 — Structural** | Brand, Collection, Gender, AgeGroup, Season | Real columns/FKs on `product`; `season` + `collection` as tables |
| **3 — Descriptive facets** | Fabric, Material, Pattern, Fit, Occasion, Style, Care | EAV via `attribute_definition` + `category_attribute` (unchanged) |

`season` is a **table, not a CHECK enum** — a new season must be a data change, never a migration. `collection` is deliberately distinct from `category`: category is taxonomy ("Women > Dresses"), collection is merchandising ("Festive Edit 26"), and a product has one taxonomy home but many collections, each with its own launch window.

```mermaid
erDiagram
    season ||--o{ product : ""
    season ||--o{ collection : ""
    collection ||--o{ collection_translation : ""
    collection ||--o{ product_collection : ""
    product ||--o{ product_collection : "many collections"
    collection ||--o{ collection_store : "per-store visibility"
    product {
        varchar gender "WOMEN|MEN|UNISEX|GIRLS|BOYS|BABY"
        varchar age_group "ADULT|TEEN|KIDS|INFANT"
        uuid season_id FK
        numeric average_rating "denormalised for PLP sort"
        int review_count
    }
    collection {
        varchar collection_type "SEASONAL|CAMPAIGN|CAPSULE|COLLAB|EVERGREEN"
        timestamptz launch_at
    }
```

### Store pickup (requirement C1)

**A retail outlet is a `warehouse` with `warehouse_type = 'RETAIL_STORE'`** — not a parallel entity. Stock levels, reservations and the movement ledger then work identically for a distribution centre and a shop floor: one inventory model, not two. `store` remains the sales channel.

```mermaid
erDiagram
    warehouse ||--o{ warehouse_opening_hours : "store locator"
    warehouse ||--o{ stock_level : "same model as a DC"
    warehouse ||--o{ customer_order : "pickup_warehouse_id"
    warehouse ||--o{ consignment : ""
    warehouse {
        varchar warehouse_type "DISTRIBUTION_CENTER|RETAIL_STORE|DARK_STORE|PARTNER_3PL"
        boolean pickup_enabled
        numeric latitude
        numeric longitude
    }
    customer_order {
        varchar fulfilment_type "DELIVERY|PICKUP"
        uuid pickup_warehouse_id FK
        varchar pickup_contact_name "collector may differ from buyer"
    }
```

A DB-level `CHECK` enforces that `fulfilment_type = 'PICKUP'` requires a `pickup_warehouse_id`. `consignment` gains `READY_FOR_PICKUP` and `PICKED_UP`, which bypass `SHIPPED`/`IN_TRANSIT`.

### Reviews, notifications, compiled rules

- **`product_review`** + `review_media` (photo reviews) + `review_vote`. Matches the OCC contract found in the Spartacus source (`products/{code}/reviews`, `averageRating`, `numberOfReviews`). Moderation is mandatory — this is public UGC. Includes `fit_feedback` (RUNS_SMALL / TRUE_TO_SIZE / RUNS_LARGE), a fashion-specific signal with real conversion value. One review per customer per product, enforced by partial unique index.
- **`notification_template` / `_preference` / `_log`** — channels EMAIL, SMS, **WHATSAPP**, PUSH. Per-channel, per-category consent is a DPDP requirement. `provider_template_ref` carries the pre-approved WhatsApp/SMS template id.
- **`back_in_stock_subscription`** — a core fashion flow (size sells out, shopper waits); supports guests via `contact`.
- **`promotion_compiled_rule`** — the `CompiledRule` artifact. "Compile" = JSON condition tree → validated executable plan, **not** → DRL. It is a cache plus publish audit, rebuilt from `promotion.conditions/actions` and safely discardable; `compiler_version` and `source_checksum` let stale plans be detected.
- **`promotion_template`** — same JSONB contract as `promotion`, so a template instantiates directly in the rule builder.

## 15. Review checklist before this becomes Flyway V1

1. Confirm or overturn the seven working defaults in §1 — Q6/Q7 (multi-tenancy) is the only one that's structurally expensive to reverse.
2. Inventory context needs its dedicated design pass (ATP, back-in-stock notifications, safety stock) before real traffic.
3. Decide sequence strategy for human-readable `order_number` (per-store Postgres sequence vs. central allocator) — left unspecified in DDL.
4. Agree the seed catalog for `rule_condition_definition`/`rule_action_definition` (the promotion-mechanic list from discovery §5.1 is the starting set).
5. Partitioning/archival policy for the high-volume tables (`order_*`, `payment_transaction_entry`, `webhook_event`, `event_outbox`, `agent_activity_log`) — not needed at launch, worth deciding before year one closes.
