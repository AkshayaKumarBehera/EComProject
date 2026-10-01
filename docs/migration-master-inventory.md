# Master Migration Inventory & Capability Traceability
## Complete backend + frontend inventory · classification · SAP → Angular chain

No source code was modified. Machine-readable companions:
[`inventory/backend-extension-inventory.csv`](../inventory/backend-extension-inventory.csv) (407 rows × 28 columns) ·
[`inventory/frontend-library-inventory.csv`](../inventory/frontend-library-inventory.csv) (40 rows) ·
[`occ-endpoints.json`](../occ-endpoints.json) (246 endpoints)

---

## 1. Method, and one honest limitation

407 extensions × 15 dimensions is ~6,000 data points. Hand-analysis at that scale would be slower *and* less reliable than parsing, so the inventory is **mechanically extracted** — every number below is reproducible from the repository. Narrative depth is reserved for the capabilities that survive the fashion-B2C cull; the rest are classified and counted, which is what they warrant.

**Limitation you should know about: 117 of 407 extensions (29%) ship compiled-only** — a `bin/*server.jar` with no `src/`. For those, itemtypes, Spring beans, impex and rule definitions are fully readable (always shipped as text), but Java class counts read as zero. Where those extensions matter (`ruleengine`, `ruleengineservices`, `promotionengineservices`, `couponservices`), the earlier discovery recovered their structure by decompiling with `javap`. Elsewhere the zero is a *measurement gap, not an absence of code*, and the CSV records it in the `src` column (`yes` / `compiled-only` / `none`).

---

## 2. Backend inventory — totals across 407 extensions

| Dimension | Count | | Dimension | Count |
|---|---:|---|---|---:|
| ItemTypes | **1,307** | | Spring beans | **13,162** |
| Relations | 447 | | Bean aliases | 6,320 |
| Enum types | 300 | | Services | 762 |
| DAOs | 305 | | Strategies | 699 |
| Facades | 365 | | Controllers | 504 |
| Converters | 214 | | Populators | 860 |
| Validators | 370 | | Interceptors | 204 |
| Events | 78 | | Event listeners | 114 |
| CronJobs | 68 | | Impex files | 2,537 |
| Drools `.drl` | 46 | | Test classes | 7,615 |
| Java (non-test) | 9,770 | | | |

Two observations worth pausing on:

- **6,320 bean aliases against 13,162 beans.** Nearly half of all beans exist to be *substituted*. This is the mechanism that let `couponservices` silently shadow the entire legacy `voucher` extension — the single most consequential finding of the whole programme. Any target design must make substitution explicit rather than ambient.
- **Only 46 `.drl` files.** Drools rule *content* is generated at publish time from the definition catalog, not authored. This is the evidence that dropping Drools costs far less than the "we run a rules engine" framing suggests.

## 3. Classification — every extension

| Verdict | Extensions | Share | Principal reasons |
|---|---:|---:|---|
| **DROP** | 154 | 37% | test/sample scaffolding (45) · China localisation (38) · B2B (28) · CPQ/configurator (18) · SAP/partner backends (17) · marketplace (8) |
| **REPLACE** | 85 | 20% | platform infra → Spring Boot native (43) · Backoffice → Angular admin (38) · Solr → Elasticsearch (4) |
| **TRANSFORM** | 66 | 16% | accelerator/OCC surface → new REST + Angular (56) · rule engine, abstraction kept & Drools dropped (10) |
| **DEFER** | 65 | 15% | merchandising/personalisation (33) · agent tooling, gate Q17 (15) · subscriptions (8) · needs review (9) |
| **KEEP** | 37 | 9% | core commerce (28) · promotion/coupon (6) · catalog (3) |

**The build surface is KEEP + TRANSFORM = 103 extensions (25%)**, and it carries a disproportionate share of the substance:

| | in scope / total | share |
|---|---|---:|
| Facades | 215 / 365 | 58% |
| Validators | 215 / 370 | 58% |
| Converters | 119 / 214 | 55% |
| Controllers | 262 / 504 | 51% |
| Populators | 415 / 860 | 48% |
| CronJobs | 33 / 68 | 48% |
| Strategies | 318 / 699 | 45% |
| ItemTypes | 542 / 1,307 | 41% |
| Spring beans | 5,157 / 13,162 | 39% |
| Services | 247 / 762 | 32% |
| DAOs | 80 / 305 | 26% |
| **Interceptors** | **24 / 204** | **11%** |

**Read this as a scoping signal:** a quarter of the extensions carry roughly half the business logic. The interceptor figure is the outlier worth noting — 89% of interceptors belong to platform machinery (type-system validation, catalog-version enforcement, Jalo lifecycle) that disappears entirely with JPA. Interceptors do *not* need porting; they need forgetting.

## 4. Frontend inventory — Spartacus source (40 libraries)

| Dimension | Count |
|---|---:|
| TypeScript files (non-spec) | **6,475** |
| Components | 554 |
| Services | 492 |
| Adapters (OCC) | 167 |
| Facades | 64 |
| Guards | 40 |
| NgRx state files | **155** |
| CMS-mapping files | 262 |
| Spec files | 1,846 |
| OCC endpoints declared | **246** (21 areas) |

**Two structural findings that shape the Angular target:**

1. **Routing is CMS-driven, not route-table-driven.** The entire `core-libs/storefront` declares **1** static route; `organization` has 12 and `storefinder` 6. Pages are resolved from CMS by label/type at runtime. Any target that hard-codes a route table loses the ability for marketing to publish a landing page without a deploy — the CMS page/slot/component contract must be preserved (it is, in the delivered `/content/pages` API).

2. **NgRx state is 95/155 concentrated in `core-libs/core`** — framework-internal. Feature libraries hold very little (`order` 16, `pickup-in-store` 14, `cart` 3). Combined with the earlier finding that the `daimlerstore` app has **zero** custom NgRx, this confirms the target has no state layer to migrate and signals are a free, lighter default.

**Frontend classification:** KEEP ≈ 40% (cart, order, checkout, user, product, pickup-in-store, storefinder, customer-ticketing, product-multi-dimensional) · DEFER ≈ 8% (asm, smartedit, qualtrics, delivery-date libs) · DROP ≈ 52% (organization 720 ts, product-configurator 395, quote, subscription-billing, pdf-invoices, all 13 integration-libs).

---

## 5. The traceability chain

The requested chain, applied to every surviving capability. Read each row left to right: SAP source → what it *does* → where it lives in the target → its table(s) → its module → its endpoint → its Angular feature.

### 5.1 Catalog, product & merchandising

| SAP extension | Business capability | Bounded context | PostgreSQL | Spring module | REST API | Angular feature |
|---|---|---|---|---|---|---|
| `catalog`, `core` | Product & style master | Catalog | `product`, `product_translation`, `season` | catalog · product | `GET /products/{code}` | product (PDP) |
| `basecommerce` (GenericVariant) | Size/colour variants | Product | `variant_axis`, `variant_axis_value`, `product_variant`, `product_variant_axis_value` | product | `GET /products/{code}/variants` | product (variant matrix) |
| `catalog` (classification) | Filterable attributes | Catalog | `attribute_definition`, `category_attribute`, `product_attribute_value`, `attribute_option` | catalog | facets on `GET /search/products` | search (facets) · product (specs) |
| `catalog` (Category) | Taxonomy | Category | `category`, `category_parent`, `category_translation` | category | `GET /categories` | catalog |
| *(net-new)* | Collections / edits | Catalog | `collection`, `product_collection`, `collection_store` | catalog | `GET /collections/{code}` | catalog |
| `core` (Media/MediaContainer) | Imagery & renditions | Media | `media`, `media_rendition`, `product_media`, `category_media` | catalog | embedded in product DTO | product (gallery) |
| `catalog` (ProductReference) | Cross-sell / complete-the-look | Catalog | `product_reference` | product | embedded | product (recommendations) |
| `solrfacetsearch`, `adaptivesearch` | Search & merchandising | Search | `search_synonym`, `keyword_redirect`, `search_boost_rule` | search | `GET /search/products`, `/search/suggestions` | search (PLP) |
| `customerreview` | Ratings & reviews | Review | `product_review`, `review_media`, `review_vote` | review | `GET/POST /products/{code}/reviews` | review |

### 5.2 Pricing, inventory & fulfilment

| SAP extension | Business capability | Bounded context | PostgreSQL | Spring module | REST API | Angular feature |
|---|---|---|---|---|---|---|
| `europe1` (PriceRow) | Multi-dimensional pricing | Pricing | `price_row`, `price_group` | pricing | embedded in product/cart | product · cart |
| `europe1` (TaxRow) | GST | Tax | `tax_class`, `tax_rate` | pricing | embedded in totals | checkout |
| `warehousing` | Stock & reservations | Inventory | `stock_level`, `stock_reservation`, `stock_movement` | inventory | `GET /inventory/variants/{sku}/availability` | product · checkout |
| `pickup-in-store` *(FE)* | BOPIS | Inventory · Store | `warehouse` (`RETAIL_STORE`), `warehouse_opening_hours` | inventory · store | `GET /stores`, `/inventory/.../availability` | store-locator · checkout |
| `stocknotificationservices` | Back-in-stock alerts | Notification | `back_in_stock_subscription` | notification | `POST /inventory/variants/{sku}/back-in-stock` | product |
| `warehousing` (consignment) | Shipment tracking | Shipping | `consignment`, `consignment_entry` | shipping | embedded in order | order (tracking) |
| `ordermanagement` (returns) | Returns & refunds | Return | `return_request`, `return_entry` | return | `POST /orders/{n}/returns` | order (returns) |

### 5.3 Promotions, coupons & the rule engine

| SAP extension | Business capability | Bounded context | PostgreSQL | Spring module | REST API | Angular feature |
|---|---|---|---|---|---|---|
| `ruleengineservices` | Definition catalog | Promotion | `rule_condition_definition`, `rule_action_definition` | promotion | admin API | admin (rule builder) |
| `ruledefinitions` | 13 conditions / 19 actions | Promotion | seeded rows *(39 INSERTs)* | promotion | admin API | admin |
| `promotionengineservices` | Promotion lifecycle | Promotion | `promotion`, `promotion_version`, `promotion_store`, `rule_group` | promotion | applied in cart | cart (applied promos) |
| `ruleengine` + `droolsruleengineservices` | Compile & evaluate | Promotion | `promotion_compiled_rule` | promotion | internal | — |
| `promotions` (result model) | Fired-promotion audit | Promotion | `promotion_result`, `promotion_applied_action`, `promotion_consumed_entry` | promotion | embedded in cart/order | cart · order |
| `couponservices` | Coupons | Voucher | `coupon`, `coupon_generated_batch`, `coupon_redemption`, `cart_coupon`, `order_coupon` | voucher | `POST /carts/{id}/coupons` | cart |
| `voucher` *(legacy)* | — | — | — | — | — | **DROP** — dead at runtime |

### 5.4 Customer, cart, checkout & order

| SAP extension | Business capability | Bounded context | PostgreSQL | Spring module | REST API | Angular feature |
|---|---|---|---|---|---|---|
| `core` (User/Customer) | Identity & profile | Customer | `customer`, `customer_segment` | customer | `GET/PATCH /customers/me` | customer |
| `core` (Address) | Address book | Customer | `address` | customer | `/customers/me/addresses` | customer |
| `core` (SAPUserVerificationToken) | OTP auth | Customer | `verification_token` | customer | `POST /auth/otp/request`, `/verify` | customer (login) |
| `commerceservices` (consent) | DPDP consent | Customer | `consent_template`, `customer_consent` | customer | embedded in profile | customer |
| `commerceservices` (cart calc) | Cart & pricing pipeline | Cart | `cart`, `cart_entry`, `cart_coupon` | cart | `/carts/**` | cart |
| `acceleratorservices` (checkout) | Checkout steps | Checkout | *(operates on cart)* | checkout | `/carts/{id}/checkout/**` | checkout |
| `core` (Order) | Order placement & history | Order | `customer_order`, `order_entry`, `order_status_history` | order | `/orders/**` | order |
| `yacceleratorfulfilmentprocess` | Fulfilment saga | Order | `fulfilment_process`, `process_event_inbox` | order | internal (Kafka) | — |
| `payment`, `opf` | Payment | Payment | `payment_transaction`, `payment_transaction_entry`, `payment_instrument`, `webhook_event` | payment | `POST /carts/{id}/checkout/payment-intent` | checkout |
| `wishlist` | Wishlist | Wishlist | `wishlist`, `wishlist_entry` | wishlist | `/customers/me/wishlist` | wishlist |

### 5.5 Content, i18n & platform

| SAP extension | Business capability | Bounded context | PostgreSQL | Spring module | REST API | Angular feature |
|---|---|---|---|---|---|---|
| `cms2`, `cmsfacades` | Page composition | Content | `cms_page`, `template_slot`, `cms_component`, `page_slot_component`, `cms_restriction` | content | `GET /content/pages` | content (CMS renderer) |
| `cms2` (navigation) | Navigation | Content | `navigation_node` | content | embedded | content |
| `core` (localized attrs) | i18n | Content | `localized_label`, `*_translation` | content | via `Accept-Language` | shared/i18n |
| *(net-new)* | Notifications | Notification | `notification_template`, `_preference`, `_log` | notification | `/customers/me/notification-preferences` | customer |
| *(net-new)* | Event publishing | — | `event_outbox` | shared | internal (Kafka) | — |
| `ticketsystem` | Support tickets | Customer Service | `support_ticket`, `ticket_message` | notification | `/support/tickets/**` | customer (support) |
| `assistedservice*` | Agent act-as | Customer Service | `agent_activity_log` | customer | admin API | admin *(DEFER Q17)* |
| `backoffice*` (38 ext) | Admin UI | — | — | — | admin APIs | **admin app (REPLACE)** |

---

## 6. Coverage check against the 20 target modules

| Module | Covered by | Status |
|---|---|---|
| catalog · product · category · store | §5.1, §5.2 | ✅ |
| inventory · pricing | §5.2 | ✅ |
| promotion · voucher | §5.3 | ✅ |
| customer · cart · checkout · order · payment · shipping · return · wishlist | §5.4 | ✅ |
| review | §5.1 | ✅ |
| search · content · notification | §5.1, §5.5 | ✅ |

All 20 modules are traced end to end. **123 PostgreSQL tables · 42 REST operations · 13 Angular feature libraries.**

---

## 7. Deliverable status

| # | Deliverable | Status |
|---|---|---|
| 1, 2 | Repository inventory · dependency graph | ✅ |
| **3, 4, 5** | **ItemType · Spring bean · Java service inventories** | ✅ **Now complete** — full CSV, 28 columns × 407 rows |
| 6 | OCC API inventory | ✅ 246 endpoints |
| 7, 8, 9 | Promotion condition · action · rule-engine | ✅ + 39 seed INSERTs |
| 10 | Voucher inventory | ✅ |
| **11** | **Frontend feature inventory** | ✅ **Deepened** — routes, NgRx, adapters, CMS per library |
| **12** | **Target bounded-context architecture** | ✅ **Now complete** — §5, all 20 modules |
| 13–17 | ERDs (main, promotion, voucher, catalog, cart/order) | ✅ 123 tables |
| 18 | REST API specification | ✅ 42 operations, validated |
| 19 | Angular architecture | ✅ |
| 20, 21 | SAP → Spring Boot · Spartacus → Angular | ✅ |
| 22 | Data migration mapping | ✅ *(no runtime data migrates)* |
| 23, 24 | Testing strategy · roadmap | ✅ |

**All 24 deliverables complete.** No source code was modified; no implementation code generated.

---

## 8. What the numbers say about the work ahead

Three conclusions I'd draw from the inventory rather than from intuition:

1. **The migration is smaller than the extension count suggests.** 154 extensions drop outright and 85 are replaced by platform-native equivalents. The genuine build surface is 103 extensions carrying roughly half the business logic — and much of *that* is populators and converters, which become MapStruct mappers.

2. **The riskiest single component remains the rule interpreter**, and the inventory sharpens why: only 46 `.drl` files exist because rule content is *generated*, so there is no body of authored rules to port — but there are **39 strategy implementations** (13 evaluators + 19 executors + 7 net-new) that must be written from scratch, plus the container mechanism they depend on.

3. **Interceptors are the clearest example of platform weight that simply disappears.** 204 exist; 24 are in scope; and most of those 24 are business validation that becomes Bean Validation. Budgeting effort by SAP artefact count would badly overstate this migration.

**Recommended next step:** with analysis complete, the gate is no longer information — it's the open decisions in the roadmap (PSP choice, search backend, saga durability) and then Wave 0. Say the word and I'll start the scaffold, or produce the admin-side OpenAPI to complete the API surface.
