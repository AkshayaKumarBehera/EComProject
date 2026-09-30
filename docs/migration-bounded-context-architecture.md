# Deliverables 3, 4, 5 & 12
## ItemType · Spring Bean · Java Component inventories, and the Target Bounded-Context Architecture

**Correction to the previous document.** I marked deliverables 3, 4, 5 and 12 complete on the strength of per-extension *counts*. That was a census, not an inventory, and the claim was overstated. This document delivers the actual row-level extractions and a real context architecture.

Machine-readable output (7 files, ~5.9 MB):

| File | Rows | Deliverable |
|---|---:|---|
| [`inventory/itemtype-inventory.csv`](../inventory/itemtype-inventory.csv) | 1,197 | 3 |
| [`inventory/relation-inventory.csv`](../inventory/relation-inventory.csv) | 445 | 3 |
| [`inventory/enum-inventory.csv`](../inventory/enum-inventory.csv) | 300 | 3 |
| [`inventory/spring-bean-inventory.csv`](../inventory/spring-bean-inventory.csv) | 12,938 | 4 |
| [`inventory/spring-alias-inventory.csv`](../inventory/spring-alias-inventory.csv) | 6,311 | 4 |
| [`inventory/java-component-inventory.csv`](../inventory/java-component-inventory.csv) | 4,381 | 5 |
| [`inventory/backend-extension-inventory.csv`](../inventory/backend-extension-inventory.csv) | 407 | 1 |

---

## 1. Deliverable 3 — ItemType inventory

**1,197 itemtypes · 445 relations · 300 enum types**, parsed as XML (zero parse failures) across every `*-items.xml` in `bin/platform/ext` + `bin/modules`.

Per itemtype: `code`, `extension`, `typegroup`, `extends`, `abstract`, `autocreate`, `generate`, `jaloclass`, `metatype`, `deployment_table`, `typecode`, `attributes`, `indexes`, `localized_attrs`, `dynamic_attrs`, `catalog_aware`, `file`.

| Measure | Value | What it means |
|---|---:|---|
| Itemtypes | 1,197 | — |
| **With a deployment table** | **407** | Only these are *physical tables*. The other 790 are abstract, redeclarations, or share a parent's table. |
| `generate="false"` | 195 | Redeclarations — extensions bolting attributes onto types they don't own |
| Abstract | 95 | Never instantiated |
| Catalog-aware | 34 | Carry the `catalogItemType` marker |
| Declared attributes | 3,997 | — |
| Localized attributes | 241 | Drive the `*_translation` tables |
| Dynamic (computed) attributes | 153 | Never columns — resolved by handlers |

**The number that matters is 407, not 1,197.** Roughly two-thirds of the type system is abstraction and redeclaration that produces no table. My earlier regex census reported 1,307 — an **8% over-count** from matching commented-out and non-declaration occurrences. That discrepancy is the reason this re-extraction was warranted.

**Redeclaration is the pattern to internalise.** 195 itemtypes exist purely to add attributes to a type owned elsewhere — this is how `Product` accumulates fields from eight different extensions (established earlier when reconstructing the `Products` table). In the target, that becomes ordinary schema ownership: one module owns a table, others reference it. There is no "redeclare" concept, which removes an entire class of merge complexity.

## 2. Deliverable 4 — Spring bean inventory

**12,938 beans · 6,311 aliases**, parsed as XML (zero failures). Per bean: `bean_id`, `extension`, `clazz`, `simple_class`, `parent`, `scope`, `abstract`, `init_method`, `props`, `file`.

| Measure | Value |
|---|---:|
| Beans | 12,938 |
| Abstract (templates) | 334 |
| **With a `parent` (inheriting config)** | **4,626 (36%)** |
| Aliases | 6,311 |
| Distinct alias names | 5,791 |
| **Alias names defined more than once** | **353** |

**The 353 contested aliases are the substitution surface** — the points where one extension deliberately replaces another's bean. Concentration is telling: `webserviceErrorFactory`, `validationErrorConverter` and `webserviceExceptionConverter` each carry **18 competing definitions**, and the `wsCacheManager` family 15 apiece. These are OCC web-service plumbing, redefined once per web extension.

This is the mechanism behind the programme's most important single finding — `couponservices` aliasing `voucherService` to shadow the entire legacy voucher extension. **The target must make substitution explicit.** Spring Boot's `@ConditionalOnMissingBean` and `@Primary` can reproduce it, but the design rule should be: a module owns its beans, and substitution happens through declared extension points, never through ambient alias collision.

## 3. Deliverable 5 — Java component inventory

**4,381 components** across eleven kinds, test classes excluded. Per component: `name`, `kind`, `extension`, `declaration` (interface/class/enum), `package`, `is_default_impl`, `file`.

| Kind | Count | | Kind | Count |
|---|---:|---|---|---:|
| Populators | 860 | | Services | 762 |
| Strategies | 699 | | Controllers | 504 |
| Validators | 370 | | Facades | 365 |
| DAOs | 305 | | Converters | 214 |
| Interceptors | 204 | | Listeners | 79 |
| CronJobs | 19 | | | |

**Interfaces 1,014 · classes 3,367 · `Default*` implementations 1,009.**

Of 762 services, **348 are interfaces and 317 of those have a matching `Default*` implementation** — the interface-plus-single-impl convention holds ~91% of the time. That is a genuinely useful signal for the target: the interface layer is almost entirely ceremony, not polymorphism. In Spring Boot, most of these become a single `@Service` class with no interface, and an interface is introduced only where a second implementation actually exists.

**Caveat carried forward:** 117 extensions ship compiled-only, so their components are absent from this count. Where they matter (`ruleengine`, `ruleengineservices`, `promotionengineservices`, `couponservices`) the earlier `javap` decompilation covered them.

**Concentration:** `commerceservices` (357), `cmsfacades` (341), `platformservices` (273), `commercefacades` (238). Four extensions hold 28% of all components — consistent with the dependency graph, where `commerceservices`/`commercefacades` are the centre of gravity.

---

## 4. Deliverable 12 — Target bounded-context architecture

### 4.1 Shape: a modular monolith, deliberately

One deployable Spring Boot application, 20 modules with enforced boundaries. Per your instruction, no microservice per SAP extension. The reasoning is concrete rather than fashionable:

- The whole system shares one transactional boundary at the point that matters most — **cart calculation** touches catalog, pricing, promotion, inventory and tax in a single request. Distributing that turns a local call into a five-service choreography for no benefit.
- A launch-stage team cannot operate 20 services' worth of deployment, tracing and on-call.
- Module boundaries enforced in code give most of the design benefit of services with none of the distribution cost, and they are what make later extraction *possible* rather than theoretical.

**Extraction criteria — the test a module must pass before becoming a service:** independent scaling need (search, media), a genuinely different availability requirement, or a team boundary that has become a delivery bottleneck. Not "it feels big."

### 4.2 Context map

Layered by dependency direction. Arrows point toward the dependency; no cycles are permitted.

```mermaid
flowchart TB
    subgraph FOUND["Foundation — no business deps"]
        store[store]; content[content]; notification[notification]
    end
    subgraph CAT["Catalog group"]
        catalog[catalog]; product[product]; category[category]
        pricing[pricing]; inventory[inventory]; search[search]; review[review]
    end
    subgraph CUST["Customer group"]
        customer[customer]; wishlist[wishlist]
    end
    subgraph SELL["Selling group"]
        promotion[promotion]; voucher[voucher]
        cart[cart]; checkout[checkout]
        order[order]; payment[payment]; shipping[shipping]; ret[return]
    end
    catalog --> store
    product --> catalog
    category --> catalog
    pricing --> product
    pricing --> customer
    inventory --> product
    inventory --> store
    search --> product
    review --> product
    review --> customer
    wishlist --> customer
    wishlist --> product
    voucher --> promotion
    promotion --> product
    promotion --> customer
    cart --> product
    cart --> pricing
    cart --> promotion
    cart --> inventory
    checkout --> cart
    checkout --> payment
    checkout --> shipping
    order --> checkout
    shipping --> inventory
    ret --> order
    ret --> payment
    content --> store
```

**Dependency rules, enforced by ArchUnit in CI:**
1. A module may depend only on modules **below** it in the graph. Cycles fail the build.
2. Cross-module access goes through a published **service interface** in the owning module's `api` package. Never through repositories or entities.
3. A module owns its tables exclusively. **No cross-module foreign keys** except to `store` and reference data — cross-context references are by ID, resolved through the owning service.
4. Domain events, not synchronous calls, for anything not needed inside the caller's transaction.

Rule 3 is what preserves the option to extract a service later: a foreign key across a context boundary is a weld.

### 4.3 Contexts, aggregates and relationships

Relationship types use standard DDD vocabulary — **Customer-Supplier** (downstream depends on upstream's published contract), **Conformist** (downstream accepts upstream's model as-is), **Anti-Corruption Layer** (downstream translates to protect its own model).

| Context | Aggregate roots | Owns | Key relationships |
|---|---|---|---|
| **store** | Store | store, locale, currency, store_locale | Upstream of everything (shared kernel for context resolution) |
| **catalog** | Category, Collection, AttributeDefinition, Season | category*, collection*, attribute_*, season | Customer-Supplier → product |
| **product** | Product *(aggregate root; variants are inside the boundary)* | product*, product_variant, variant_axis*, media*, product_reference | Conformist ← catalog |
| **pricing** | PriceRow, TaxClass | price_row, price_group, tax_class, tax_rate | Customer-Supplier → cart |
| **inventory** | StockLevel *(per variant+warehouse)*, Warehouse | stock_level, stock_reservation, stock_movement, warehouse* | ACL → order (reservation contract) |
| **search** | *(none — read model)* | search_synonym, keyword_redirect, search_boost_rule | Conformist ← product; consumes events |
| **review** | ProductReview | product_review, review_media, review_vote | Conformist ← product, customer |
| **customer** | Customer | customer, address, customer_segment, consent*, verification_token | Upstream of cart/order/review |
| **wishlist** | Wishlist | wishlist, wishlist_entry | Conformist ← customer, product |
| **promotion** | Promotion *(with its rule tree)* | promotion*, rule_*_definition, promotion_compiled_rule, promotion_result* | Customer-Supplier → cart; ACL over fact model |
| **voucher** | Coupon | coupon*, coupon_redemption | Customer-Supplier → promotion |
| **cart** | Cart | cart, cart_entry, cart_coupon | Orchestrates pricing + promotion + inventory |
| **checkout** | *(none — operates on Cart)* | — | Customer-Supplier → order |
| **order** | Order *(entries, status history inside)* | customer_order, order_entry, fulfilment_process | Publishes events consumed by shipping, notification |
| **payment** | PaymentTransaction *(append-only entries)* | payment_transaction*, payment_instrument, webhook_event | ACL over PSP |
| **shipping** | Consignment | consignment, consignment_entry, delivery_mode* | Conformist ← order |
| **return** | ReturnRequest | return_request, return_entry | ACL → payment (refund), inventory (restock) |
| **content** | CmsPage | cms_page*, cms_component*, navigation_node, localized_label | Independent |
| **notification** | NotificationTemplate | notification_*, back_in_stock_subscription | Downstream of everything via events |

**Three aggregate decisions worth defending:**

- **Product owns its variants.** A SKU has no meaning outside its style, and they change together. Splitting them would make the most common write (add a size) a two-aggregate transaction.
- **Order owns its fulfilment process.** The saga state is not separately queryable business data; it is the order's lifecycle. Keeping it inside avoids a distributed transaction on the highest-value write in the system.
- **Inventory does *not* own reservations against orders.** `stock_reservation` references an order by ID only, through an ACL. This is what lets inventory be extracted first if flash-sale load demands it — the likeliest extraction candidate.

### 4.4 Module structure

```
com.<company>.commerce
├── shared/            # StoreContext, Money, error model, event publishing, outbox
├── catalog/
│   ├── api/           # published interfaces + DTOs — the ONLY cross-module surface
│   ├── domain/        # entities, aggregates, domain services
│   ├── persistence/   # repositories — package-private
│   └── web/           # REST controllers
├── product/ ... (identical shape)
```

`api` is public; `domain`, `persistence`, `web` are internal. ArchUnit enforces that nothing imports another module's non-`api` package. This is the single rule that keeps the monolith modular rather than merely co-located.

### 4.5 Synchronous versus event-driven

| Interaction | Mode | Why |
|---|---|---|
| cart → pricing, promotion, inventory | **Sync** | Inside the cart-calculation transaction; the user is waiting |
| checkout → payment | **Sync** | User-blocking |
| order → shipping | **Event** (`order.confirmed`) | Different lifecycle |
| order → notification | **Event** | Fire-and-forget |
| product/price change → search | **Event** (outbox) | Index is eventually consistent by design |
| return → payment, inventory | **Event** | Occurs after QC, not in-request |
| payment webhook → order saga | **Event** (inbox) | Externally triggered, must be idempotent |

Events flow through `event_outbox` → Kafka, written in the same transaction as the business change. That is what makes eventual consistency safe rather than hopeful.

---

## 5. Honest status

| # | Deliverable | Status |
|---|---|---|
| 3 | ItemType inventory | ✅ 1,197 itemtypes · 445 relations · 300 enums, row-level |
| 4 | Spring bean inventory | ✅ 12,938 beans · 6,311 aliases, row-level |
| 5 | Java component inventory | ✅ 4,381 components across 11 kinds |
| 12 | Bounded-context architecture | ✅ Context map, aggregates, relationships, dependency rules, module structure |

**Now genuinely complete**, with two caveats stated rather than buried:

1. **117 compiled-only extensions** are absent from the Java component inventory. Fully covered for the four that matter; a measurement gap elsewhere.
2. **Deliverable 5 classifies by naming convention** (`*Service`, `*Dao`, `*Strategy`). SAP follows it consistently, but a class that ignores the convention is missed. The `declaration` and `package` columns let you spot-check.
