# Phase 1+2 Discovery: SAP Commerce Catalog/Product/Pricing → Spring Boot (Fashion Retail)

Source repo: `CXCOMCL2211/hybris` (DTNA Trucks B2B parts dealer platform on SAP Commerce / hybris).
Goal: extract the **architectural mechanism**, not the trucking domain data, to reimplement for a
multi-store Indian fashion-commerce platform.

---

## 1. Extension Inventory

| Extension | Purpose | Key ItemTypes | Key Services/Strategies | Key Facades/Populators/Converters | Events/Jobs | Business Capability |
|---|---|---|---|---|---|---|
| `platform/ext/core` | Base platform types | `Product` (master def, `core-items.xml:~3500`, table `Products`/`ProductsLp`), `Category`, `Media`, `Unit`, `ComposedType`/`AttributeDescriptor` (metatype system) | `ProductService`, `CategoryService`, `MediaService` | — | — | Base persistence model for every catalog-aware item |
| `platform/ext/catalog` | Catalog versioning, sync, classification, variants (metadata layer) | `Catalog`, `CatalogVersion`, `Category` (redeclared, catalog-aware), `Product` (redeclared: catalog/catalogVersion/onlineDate/offlineDate/ean/approvalStatus...), `Keyword`, `ProductReference`, `SyncItemJob`/`SyncItemCronJob`/`CatalogVersionSyncJob`, `ItemSyncTimestamp`, `VariantType`, `VariantAttributeDescriptor`, `VariantProduct`, `ClassificationSystem`/`ClassificationSystemVersion`/`ClassificationClass`/`ClassificationAttribute`/`ClassAttributeAssignment`/`ClassificationAttributeValue`/`AttributeValueAssignment`/`ProductFeature` | `CatalogVersionService`, `CatalogSynchronizationService`, `ClassificationService` (`getFeatures(product)`), `VariantsService` | — | `SyncItemJob`/`CatalogVersionSyncCronJob` (per-catalog-version sync), `CompareCatalogVersionsJob`, `RemoveCatalogVersionJob` | Catalog versioning, staged→online promotion, cross-catalog-version diff/compare, classification metadata, variant type metadata |
| `platform/ext/europe1` | Pricing/tax/discount engine (Europe1PriceFactory) | `PDTRow` (abstract base), `PriceRow`, `TaxRow`, `DiscountRow`, `GlobalDiscountRow`, `ProductPriceGroup`/`ProductTaxGroup`/`ProductDiscountGroup` (dynamic enums), `UserPriceGroup`/`UserTaxGroup`/`UserDiscountGroup`, `PriceRowChannel` | `PriceService` (`getPriceInformationsForProduct`), `Europe1PriceFactory` (jalo, compiled — matches rows by product/group/user/group/unit/qty/currency/date/channel) | — | — | Currency/date-range/customer-group/unit/quantity-aware price lookup |
| `bin/modules/commerce-services/commerceservices` | Commerce-level service layer over the above | (uses core/catalog/europe1 models) | `CommerceProductService`, `CommercePriceService`/`DefaultCommercePriceService`/`NetPriceService`, `ExportProductService` | — | — | Orchestrates variant-aware price rollup, category-minus-classification filtering, stock lookups |
| `bin/modules/commerce-services/commercefacades` | DTO/facade layer, product converters | `ProductData`, `VariantMatrixElementData`, `VariantOptionData`, `ClassificationClassModel` DTOs | `ConfigurablePopulator` chain | `ProductPopulator`, `ProductBasicPopulator`, `ProductPricePopulator`, `ProductVolumePricesPopulator`, `ProductPriceRangePopulator`, `ProductClassificationPopulator`, `ProductFeatureListPopulator`, `ProductVariantOptionDataPopulator`, `ProductVariantMatrixPopulator`, `ProductCategoriesPopulator`, `ProductGalleryImagesPopulator`, `ProductPrimaryImagePopulator`, `ProductStockPopulator`, `ProductUrlPopulator`, `ProductReferencesPopulator`, `ProductSAPUnitPopulator` | — | Assembles the full product DTO surface (price, variants, classification features, media, categories, stock) for the storefront API |
| `bin/modules/base-commerce/basecommerce` | Multi-dimensional/generic variants, campaigns, barcodes | `GenericVariantProduct extends VariantProduct`, `VariantCategory extends Category`, `VariantValueCategory extends Category` (with `sequence`) | interceptors (`GenericVariantProductValidateInterceptor`) | — | — | Schema-less variant axis modeling via category trees (no fixed VariantType attribute list needed) — **directly maps to size/color axes** |
| `bin/modules/search-and-navigation/solrfacetsearch` (+backoffice, solrserver) | Faceted search/index over catalog | (indexed config, no items.xml of its own) | indexer services, facet config | — | full/delta/promotion index cron jobs | Turns classification attributes + categories into search facets |
| `bin/modules/search-services/searchservices` | Newer search abstraction layer (provider-based, successor to solrfacetsearch in this codebase) | — | search provider strategies | `GenericVariantProductModelComparator` (search entity) | — | Abstracted search/index provider interface |
| `bin/custom/daimler/daimlercore` | DTNA's product/catalog domain customization | `DaimlerProduct extends Product` (abstract base), `PartProduct extends DaimlerProduct`, `SolutionProduct`/`WarrantyProduct`/`ServiceProduct extends Product`, `DealerProduct extends DaimlerProduct`, `PartType`, `SupersededPart`, `ProductReferenceBrandBoostRule`, `SolutionProductGroup` (+ subtypes), `BrandCategory extends Category`, custom `ProductFeature`/`ClassificationAttributeUnit`/`PriceRow` redeclarations, custom dynamic attribute handlers (`productDisplayNameAttributeHandler`, `daimlerProductBrandAttributeHandler`, etc.) | — | — | `DaimlerPartsProDirectImportJob`, `DaimlerAzurePartsProHotFolderCopyJob`, `DaimlerVmrsCategoriesImportJob` (feed-driven catalog ingestion) | Shows the **pattern** for tenant-specific product subtyping: extend `Product`, add domain attrs (VIN fitment, part numbers), reuse `catalogItemType`/`catalogVersionAttributeQualifier` custom-properties on every new catalog-scoped type |
| `bin/custom/productlistservices` | Favorites / saved product lists ("wishlist") | `ProductList`, `ProductListEntry`, `ProductListsBin`, `ProductListCompanyShare` | `ProductListService`, `ProductListEntryService`, `ProductListsBinService` | `ProductListFacade`, `ProductListPopulator`, `ProductFavoriteListPopulator` | — | Not core catalog — a saved-list/wishlist feature layered on top of `ProductService`; relevant to fashion (wishlists, "save for later") but architecturally peripheral |

---

## 2. Architecture Narrative

### 2.1 Catalog versioning (Staged vs Online)

A `Catalog` (e.g. "dtnaProductCatalog") is a named container that owns one or more
`CatalogVersion`s — conventionally exactly two per catalog: **Staged** (editable, where
content teams work) and **Online** (what the storefront reads). Every catalog-scoped
item — `Category`, `Product`, `PriceRow`, `TaxRow`, `DiscountRow`, plus any custom itemtype
a tenant adds — carries an explicit FK to `CatalogVersion` and is made catalog-aware purely
through **`<custom-properties>` markers**, not inheritance:

```xml
<custom-properties>
    <property name="catalogItemType"><value>java.lang.Boolean.TRUE</value></property>
    <property name="catalogVersionAttributeQualifier"><value>"catalogVersion"</value></property>
    <property name="uniqueKeyAttributeQualifier"><value>"product,pg,user,ug,unit,minqtd,currency,net"</value></property>
</custom-properties>
```

- `catalogItemType=true` tells the platform "this type participates in catalog sync."
- `catalogVersionAttributeQualifier` names which attribute holds the `CatalogVersion` FK
  (almost always `catalogVersion`, but the *mechanism* is name-driven, not hardcoded).
- `uniqueKeyAttributeQualifier` is the **cross-version identity key** — the set of
  attributes (excluding `catalogVersion` itself) that identifies "the same conceptual row"
  across Staged and Online. For `Product` it's `code`; for `PriceRow` it's the tuple
  `product,pg,user,ug,unit,minqtd,currency,net` (see §2.3); for `DiscountRow` it's
  `product,pg,user,ug,discount`.
- Same pattern is reused verbatim by DTNA's own custom types (`SolutionProductGroup`,
  `DaimlerBrochureEntry`) — proof this is a **generic, reusable mechanism**, not
  hybris-internal magic.

Every catalog-aware table also gets a `codeVersionIDX` unique index on `(uniqueKey..., catalogVersion)`
and a plain index on `catalogVersion` — the sync/lookup hot paths.

### 2.2 Sync mechanism

`SyncItemJob` (extends `Job`) declares a source `CatalogVersion` → target `CatalogVersion`
pairing plus which root `ComposedType`s to sync (`SyncJob2TypeRel`), which languages
(`SyncJob2LangRel`), and per-attribute sync config (`SyncAttributeDescriptorConfig` —
per attribute: `includedInSync`, `copyByValue`, `untranslatable`, `translateValue`,
`presetValue`). `CatalogVersionSyncJob` is the specialization used for the
Staged→Online promotion.

Execution (`SyncItemCronJob`/`CatalogVersionSyncCronJob`) walks every root-typed item in
source, matches it to its counterpart in target via the `uniqueKeyAttributeQualifier`
tuple, and either creates, updates, or (if `removeMissingItems`) deletes the target row.
Each root type declares its own priority via `catalog.sync.default.root.type.order`
(e.g. `TaxRow`=4, `PriceRow`=5, `DiscountRow`=7 — taxes and prices sync before discounts
that reference them) and can restrict itself to only-root-level rows via
`catalog.sync.root.type.restriction` (e.g. `"{product} IS NULL"` — global price/tax/discount
rows sync as their own root, product-scoped ones sync as part of their owning `Product`).

Per-item, per-target-version sync state is tracked in `ItemSyncTimestamp`
(`lastSyncSourceModifiedTime`, `lastSyncTime`, `pendingAttributeQualifiers`) — this is how
hybris knows an item is "out of sync" without re-diffing everything. `SyncItemStatus` enum
(`IN_SYNC`, `NOT_SYNC`, `COUNTERPART_MISSING`, `ITEM_MISSING`, `IN_PROGRESS`,
`SYNC_RULES_VIOLATED`) is the per-item status surfaced in tooling.

Separately, `CompareCatalogVersionsJob`/`CronJob` produces a **diff report**
(`ProductCatalogVersionDifference`, `CategoryCatalogVersionDifference`) between two versions
without mutating anything — used for "what changed since last publish" review, including
price-tolerance-aware price-difference detection.

### 2.3 Variants: two coexisting mechanisms

**Mechanism A — typed/metadata-driven (`catalog` extension):**
`VariantType extends ComposedType` (component-mapped `superType`) declares a set of
`VariantAttributeDescriptor`s (each an `AttributeDescriptor` with a `position`). A base
`Product` points to its `VariantType` (`p_varianttype_pk`); each `VariantProduct extends Product`
points back to its `baseProduct` (`Product2VariantRelation`, one:many). This is the
"strongly-typed" path: e.g. a `ShirtVariantProduct` type generated with real `size`/`color`
columns, validated against the `VariantType`'s attribute list.

**Mechanism B — generic/schema-less (`basecommerce` module, what DTNA and most modern
storefronts actually use):** `GenericVariantProduct extends VariantProduct` — a variant with
**no fixed attribute schema**. Instead, the variant *axes* are modeled as category trees:
`VariantCategory extends Category` is the axis (e.g. "Color"), and `VariantValueCategory
extends Category` (with a `sequence` for display order) is each value under that axis (e.g.
"Red", "Blue"). The variant product is simply linked into the relevant
`VariantValueCategory` nodes via the ordinary Category↔Product relation. This is exactly the
size/color/style pattern fashion needs, and it needs **zero code generation** per new axis —
adding "Fabric" as a new variant axis is a data change, not a schema migration.

At the facade layer, `ProductVariantOptionDataPopulator` walks a base product's variants and
assembles a **`VariantMatrixElementData` tree** (nested-axis matrix: e.g. Color → Size →
concrete SKU), copying representative code/URL/qualifiers up to parent nodes so "pick color"
then "pick size" UI flows work without loading every leaf SKU. `ProductVariantMatrixPopulator`
builds the tree shape; `ProductVariantOptionDataPopulator` fills the leaves.

### 2.4 Classification: metadata-driven attribute/feature system

`ClassificationSystem extends Catalog` / `ClassificationSystemVersion extends CatalogVersion`
— classification is **itself a catalog**, versioned the same way as the product catalog.
`ClassificationClass extends Category` is a classification node (e.g. "Fasteners" or, for
fashion, "Dresses > Party Wear"). `ClassificationAttribute` is a named, typed attribute
definition (type = `string|number|boolean|enum|date|reference`, scoped to a
`ClassificationSystemVersion`, so the same attribute code can mean different things in
different classification systems — e.g. eClass vs. a custom one). `ClassAttributeAssignment`
(join of class↔attribute) is where the *real* metadata lives: `mandatory`, `localized`,
`range`, `multiValued`, `searchable`, `listable`, `comparable`, `visibility`
(`visible|not_visible|visible_in_base|visible_in_variant`), `unit`, `position`.
`ClassificationAttributeValue` + `AttributeValueAssignment` handle enum-typed attribute
values (e.g. "Cotton", "Silk" as `ClassificationAttributeValue`s under a "Fabric" attribute).

A product is classified by being placed as a member of one or more `ClassificationClass`
nodes (via the ordinary Category-Product relation, since `ClassificationClass extends
Category`). The **actual per-product attribute values** are materialized as `ProductFeature`
rows — one row per (product, attribute-assignment, language, value-position) tuple, storing
whichever of `stringValue`/`booleanValue`/`numberValue`/`rawValue` matches the attribute's
declared type, plus `unit` and `valueDetails`. `ClassificationService.getFeatures(product)`
returns a `FeatureList` by resolving the product's classification-class memberships →
their attribute assignments → the matching `ProductFeature` rows, and
`ProductClassificationPopulator`/`ProductFeatureListPopulator` push that into the storefront
DTO. This is precisely a generic EAV (entity-attribute-value) layer bolted onto a normal
category tree, and it's exactly the "fabric/fit/season/occasion" filterable-attribute system
fashion retail needs — **the class = a product-type-specific attribute template, the
attribute assignment = which fields that template exposes, the feature = the actual value.**

### 2.5 Europe1 pricing: price-row-per-dimension-combination model

`PDTRow` (abstract) is the shared shape for **prices, taxes, and discounts**: it always
carries `product` (nullable — null means "applies globally / to a group"), `pg` (an
`EnumerationValue` — the product's price/tax/discount *group*, not the product itself — this
is the "or apply to this whole group of products" lever), `startTime`/`endTime` (the
date-range), `user`/`ug` (the customer/customer-group, same either/or pattern), plus internal
`productMatchQualifier`/`userMatchQualifier` longs that pre-resolve "product PK, product-group
PK, or 0 for any" for fast row-matching without conditional joins.

`PriceRow extends PDTRow` adds `currency`, `minqtd` (quantity break — tiered pricing),
`net` (gross vs. net price flag), `unit` (price is per-Unit, so a garment priced "per piece" vs
a fabric roll priced "per meter" both fit), `unitFactor`, `price` (the actual `double`),
`channel` (`desktop`/`mobile` — omni-channel differential pricing), `giveAwayPrice`.
Its **uniqueKeyAttributeQualifier is `product,pg,user,ug,unit,minqtd,currency,net`** — i.e. a
price is uniquely identified by *product-or-group × user-or-group × unit × quantity-break ×
currency × net-or-gross*, all layered under catalog-version. `TaxRow` and `DiscountRow`
follow the identical shape (tax: `product,pg,user,ug,tax,startTime`; discount:
`product,pg,user,ug,discount`).

Price/tax/discount **group membership** is attached directly to `Product`
(`Europe1PriceFactory_PPG`/`_PTG`/`_PDG`, dynamic `EnumerationValue`-typed enums so new
groups are data, not schema) and to `User`/`UserGroup` (`_UPG`/`_UTG`/`_UDG`) — so pricing can
target "all products in group X for all users in group Y" without a row per SKU.

Lookup (`PriceService.getPriceInformationsForProduct` → `Europe1PriceFactory`) resolves by
matching the current context (product, its groups, current user, their groups, requested
currency, requested unit, requested quantity, current date, channel) against all applicable
`PriceRow`s and picking the most specific/cheapest match; `CommercePriceService` layers
variant-aware rollup on top (`getFromPriceForProduct` walks all variants recursively and picks
the globally lowest price for "from ₹X" display). Volume pricing falls out for free — it's
just multiple `PriceRow`s for the same product with different `minqtd` breaks
(`ProductVolumePricesPopulator` surfaces the full ladder).

---

## 3. Domain Model — Restated Abstractly for Fashion Retail

| SAP Commerce concept | Abstract mechanism | Fashion-platform restatement |
|---|---|---|
| `Catalog` + `CatalogVersion` (Staged/Online) | Named container of versioned content; every scoped item FK's to a version; sync promotes staged→online | **Store catalog** (per brand/store-front) with **draft vs. published** content states; multi-store = multiple `Catalog`s sharing category/classification systems where useful |
| `catalogItemType`/`catalogVersionAttributeQualifier`/`uniqueKeyAttributeQualifier` custom-properties | Generic "make any entity catalog-scoped + diffable-across-versions" marker mechanism | A `@CatalogScoped` annotation/interface + a declared natural-key per entity, used by a generic sync/diff service — reusable for products, prices, even CMS content |
| `Product` + localized `ProductsLp` | Header record (code, base attrs) + one row per language for translated fields | Product with `Map<Locale, ProductTranslation>` (name, description) — same split, avoids N nullable columns |
| `Category` + self-referencing `Cat2CatRel` (many:many, ordered) | DAG-capable category tree (a category can have multiple parents, ordered children) | Category tree per store, supporting cross-listing (a dress under both "New Arrivals" and "Party Wear") |
| `VariantType`/`VariantAttributeDescriptor` (typed) **or** `GenericVariantProduct` + `VariantCategory`/`VariantValueCategory` (schema-less) | Either compile-time-typed variant axes, or fully data-driven axes-as-categories | **Use the schema-less pattern**: a `VariantAxis` entity (Color, Size, Fit...) with ordered `VariantAxisValue`s; a `ProductVariant` (SKU) is a Product-like row carrying one value per applicable axis + its own price/stock/media/barcode |
| `ClassificationSystem`/`Class`/`Attribute`/`ClassAttributeAssignment`/`AttributeValue`/`ProductFeature` | EAV: attribute *definitions* templated per product-type/class, *values* stored per product | **Attribute Template system**: `AttributeDefinition` (fabric, fit, season, sleeve-length, occasion...) scoped per category/product-type, `AttributeValue` for enum-typed ones (e.g. Fabric: Cotton/Silk/Linen), `ProductAttributeValue` (EAV row) per product — powers both PDP spec tables and search facets from the same source of truth |
| `Media`/`MediaContainer`, `Cat2MedRel`, `galleryImages` | Ordered media collections attached to product/category, container groups multiple formats/qualities of "the same shot" | Product image gallery (ordered), with a `MediaContainer`-like abstraction for "same photo, multiple resolutions/crops" (hero, thumbnail, zoom) — critical for fashion PDP |
| `ProductPriceGroup`/`ProductTaxGroup`/`ProductDiscountGroup` + `UserPriceGroup`/etc. (dynamic enums) | Group-level pricing/tax/discount targeting without per-SKU rows | Customer segment / store-tier pricing groups (e.g. wholesale vs retail vs VIP), tax jurisdiction groups (India GST slabs by category) |
| `PriceRow` (`product,pg,user,ug,unit,minqtd,currency,net` + date range + channel) | Price = f(product-or-group, customer-or-group, unit, qty-break, currency, date-range, channel) | **PriceBook row**: (SKU-or-productGroup, customerSegment, currency, store/channel, effectiveFrom/To, minQty) → amount — directly supports multi-currency, multi-store, seasonal-sale-window pricing, and wholesale quantity breaks |
| `TaxRow` | Same shape as PriceRow, separate axis | Tax rate table keyed the same way — supports India's category-dependent GST rates |
| `DiscountRow`/`GlobalDiscountRow` | Same shape, `value`+`absolute` flag (% vs flat) | Promotion/markdown rows — same date-range/group-scoped shape, feeds seasonal sale campaigns |
| `SyncItemJob`/`ItemSyncTimestamp`/`SyncItemStatus` | Declarative, per-type, per-attribute content promotion pipeline with drift tracking | A **publish pipeline**: draft→live promotion job with per-entity-type sync rules and a `last_synced_at`/`sync_status` audit trail — reusable for products, prices, and collections alike |
| `ProductReference` (+ DTNA's `CrossReference`/`FrequentlyBoughtTogether`) | Typed, directional product-to-product links with qualifier/quantity/preselected | Cross-sell/upsell/"complete the look"/"frequently bought together" links |

---

## 4. Classification Table (KEEP / TRANSFORM / REPLACE / DEPRECATE / DROP)

| Component | Verdict | Reasoning |
|---|---|---|
| Catalog + CatalogVersion (Staged/Online) versioning model | **KEEP the pattern** | Draft→publish content lifecycle is universal; every modern headless commerce platform (Contentful, commercetools) reinvents this same shape. Implement as an explicit "version state" on catalog entities, not a full duplicate-row-per-version system unless true structural diffing is needed. |
| Generic `catalogItemType`/`uniqueKeyAttributeQualifier` metadata-driven sync mechanism | **KEEP the pattern, simplify the mechanism** | The *idea* (declare a natural key per entity, let one generic service diff/sync any entity type) is worth keeping as a shared `Publishable`/`VersionedEntity` interface. Drop hybris's XML-custom-property indirection — express it as code (annotations/interfaces), not string-typed metadata. |
| `SyncItemJob`/`CatalogVersionSyncCronJob`/`ItemSyncTimestamp` batch cron-job sync engine | **TRANSFORM** | The batch-cron-diff-and-copy approach is a product of hybris's monolithic single-DB architecture. In a modern Spring Boot service, replace with either (a) event-driven publish (publish action emits domain events, subscribers materialize the "live" read model) or (b) a lighter explicit "publish" transaction with audit log — keep the *sync-status/audit-trail* idea, drop the cron-diff mechanics. |
| `VariantType`/`VariantAttributeDescriptor` (compile-time-typed variant axes, ComposedType/AttributeDescriptor metatype system) | **DROP** | Requires runtime code generation (hybris's `ybuild`/typesystem compiler) to add a variant axis. Far too heavyweight for a Spring Boot app; the schema-less alternative below covers the same need better. |
| `GenericVariantProduct` + `VariantCategory`/`VariantValueCategory` (schema-less variant axes via categories) | **KEEP the pattern (as its own model, not literally as categories)** | This is exactly right for size/color/style: data-driven axes, no schema migration to add "Sleeve Length" as a new axis. Reimplement as a first-class `VariantAxis`/`VariantAxisValue`/`ProductVariant` model rather than overloading the category tree (overloading category-for-variants caused real confusion in hybris — keep them conceptually separate even though the *pattern* of "ordered, named value sets" is worth keeping). |
| `ClassificationSystem`/`ClassificationClass`/`ClassificationAttribute`/`ClassAttributeAssignment`/`AttributeValue`/`ProductFeature` (EAV classification) | **KEEP the pattern, DROP the DTNA-specific classes (eClass/ETIM/ProfiClass import formats, VIN/fitment attributes)** | The metadata-driven attribute-template-per-class idea is *precisely* what fashion attribute filtering (fabric, fit, season, occasion, sleeve type) needs, and it's what powers faceted search for free. Implement as a leaner EAV: `AttributeDefinition` (typed, scoped to product-type/category) + `AttributeValue` (for enum-typed) + `ProductAttributeValue`. Drop the industry-standard classification import formats (`EclassVersion`, `EtimVersion`, `ProfiClassVersion` enums) — irrelevant outside B2B industrial parts. |
| Europe1 `PriceRow`/`TaxRow`/`DiscountRow` (`PDTRow` shape: product/group × user/group × unit × qty-break × currency × date-range × channel) | **KEEP the pattern**, DROP DTNA's specific group codes/values | This row shape is exactly what a multi-currency, multi-store, seasonal-sale, wholesale-tier fashion platform needs. Reimplement as a `PriceBookEntry` table with the same dimensional shape (product-or-segment, customer-segment, currency, store/channel, date-range, min-qty) — this is a proven, battle-tested pricing model, not something to redesign from scratch. |
| `ProductPriceGroup`/`ProductTaxGroup`/`ProductDiscountGroup` + user-side mirrors (dynamic enums for group-level targeting) | **KEEP the pattern** | Group-level (not per-SKU) price/tax/discount targeting is essential at fashion scale (thousands of SKUs × multiple stores × seasonal campaigns) — reimplement as first-class `CustomerSegment`/`ProductPriceGroup` entities rather than dynamic enum values (a cleaner, queryable model than hybris's enum-as-group trick). |
| DTNA-specific product subtypes (`PartProduct`, `SolutionProduct`, `WarrantyProduct`, `DealerProduct`, VIN/fitment/master-number attributes) | **DROP entirely** | Pure trucking-parts business data; no architectural value for fashion. The *pattern they demonstrate* — subtype `Product` per product line with domain attributes, reuse the catalog-scoped custom-properties — is captured separately in the "abstract model" row above; the specific subtypes themselves are not needed. |
| `ProductReference`/`CrossReference`/`FrequentlyBoughtTogether` (typed directional product links) | **KEEP the pattern** | Directly reusable for "complete the look," "you may also like," size-fallback links. |
| `productlistservices` (favorites/wishlist) | **KEEP as a feature, REPLACE the implementation** | The capability (saved lists, shareable lists) is valuable for fashion (wishlists are a core UX pattern), but the implementation is small enough to rebuild cleanly rather than port hybris jalo-model code. |
| `solrfacetsearch`/`searchservices` (dual search abstraction, two competing generations of the same idea in this codebase) | **REPLACE** | Use a single modern search engine (Elasticsearch/OpenSearch/Algolia) fed by the EAV attribute values and variant axes above — don't port either hybris search abstraction; port the *concept* that classification attributes become search facets. |
| Jalo-layer persistence (`de.hybris.platform.jalo.*`, dual jalo/servicelayer model, attribute handlers as Spring beans keyed by convention) | **DROP** | Legacy hybris persistence architecture (pre-servicelayer); irrelevant to a Spring Boot/JPA target. The *dynamic-attribute-handler* idea (computed/derived fields resolved at read time, e.g. `displayName`, `originalCode`) is worth keeping as a pattern (`@Transient` + service-computed fields or a view/projection layer), not the handler-bean-naming-convention mechanism itself. |
| `Company`/`Agreement` (B2B catalog assignment: which supplier/buyer company owns/can-purchase a catalog) | **DEPRECATE for MVP, revisit if B2B/wholesale storefront is in scope** | Fashion B2C doesn't need company-scoped catalog agreements; a B2B wholesale channel later might want a lighter version (store/tenant scoping is likely sufficient). |

---

## 5. Open Questions for the Architect

1. **Variant SKU identity**: should a `ProductVariant` (e.g. "Red, Size M") be a fully
   independent orderable/priceable/stockable entity (own price rows, own stock), or should
   pricing/stock live at a coarser "style" level with variant-level deltas? Europe1's
   product-or-group pricing axis supports either, but the choice drives the whole PriceBook
   and inventory schema.
2. **Multi-store catalog topology**: one shared master catalog with per-store category/price
   overlays (hybris's typical B2B pattern — one `Catalog`, price-group-scoped `PriceRow`s), or
   fully separate `Catalog`s per store/brand with an explicit sync/copy step between them? This
   determines whether "multi-store" is a pricing/visibility concern or a full catalog-fork
   concern.
3. **Attribute template scope**: should `AttributeDefinition`s (fabric, fit, season...) be
   global, or scoped per category/product-type the way `ClassAttributeAssignment` scopes them
   per `ClassificationClass`? The latter is more powerful (a "Saree" needs different attributes
   than a "Sneaker") but adds modeling overhead up front.
4. **Sync mechanism**: is a full draft/live content-versioning pipeline (hybris-style
   Staged→Online promotion with audit trail) actually required for launch, or is a simpler
   "products are always live, changes are just updates with an approval-gate flag" model
   sufficient for a v1 fashion platform? This is the single biggest complexity lever in the
   whole system.
5. **Search engine choice and facet source of truth**: should search facets be generated
   live from the `ProductAttributeValue`/variant-axis tables (always consistent, extra query
   cost) or from a denormalized search index synced on write (faster, needs a sync/consistency
   story similar to the catalog-sync mechanism being retired)?
6. **Currency/date-range pricing granularity**: does the fashion platform need hybris's full
   `minqtd` (quantity-break) dimension, or is that purely a B2B wholesale concern that can be
   deferred? Keeping it costs little schema-wise and may be wanted for a wholesale channel.
7. **Media model**: is a single ordered image gallery per product/variant sufficient, or is
   the `MediaContainer` "same shot, multiple resolutions" abstraction needed from day one
   (relevant if a CDN/image-transformation pipeline is in scope)?
