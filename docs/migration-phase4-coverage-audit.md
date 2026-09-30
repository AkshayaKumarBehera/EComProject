# Phase 4 — Source-to-Target Coverage Audit
## Every deployment table in the provided items.xml files, traced to the target schema

Companion to [migration-phase4-erd.md](migration-phase4-erd.md) and [migration-phase4-target-schema.sql](../sql/migration-phase4-target-schema.sql) (now **107 tables** after this audit's additions).

**The bar this audit applies:** your master prompt's Phase 4 explicitly forbids a mechanical `ItemType → SQL table` conversion. So "migrated" here means **every source table is accounted for with a stated disposition** — not that every source table gets a target twin. Many SAP tables exist only to serve infrastructure being replaced (Drools, the Jalo type system, catalog-version sync, the Backoffice) and *should not* exist in the target; carrying them forward would be re-importing hybris.

**Result:** all physical deployment tables and relation link tables across the eight files are accounted for. The audit found **5 genuine gaps**, now added to the DDL (§9): `category_media`, `product_search_keyword`, `verification_token`, `campaign`, `promotion_campaign`.

### Legend

| Status | Meaning |
|---|---|
| ✅ MAPPED | Direct target table exists for this capability |
| 🔁 ABSORBED | Capability folded into another target table, a JSONB field, or a translation table |
| ➕ ADDED | Gap found by this audit — table added to the DDL now |
| 🚫 DROPPED | Deliberately absent, reason stated |
| 📋 INFRA | Handled by platform infrastructure (Spring/JPA/Redis/Kafka/Flyway/IdP), not a business table |

---

## 1. core-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| Products (1) + ProductProps | Product | ✅ `product` + `product_translation` + `product_variant`; props-table pattern → real columns |
| Units (10) | Unit | 🚫 Fashion SKUs sell per piece; measurement units live on `attribute_definition.unit` |
| Addresses (23) + AddressProps | Address | ✅ `address` (India-shaped: PIN, landmark); order snapshot → columns on `customer_order` |
| Titles (24) | Title | 🚫 Salutation folded into name fields; add a column later if needed |
| Users (4) + UserProps | User/Customer/Employee | ✅ `customer`; employees/agents authenticate via the admin identity provider, not this table |
| UserGroups (5) + props | UserGroup/PrincipalGroup | 🔁 `customer_segment` (customer side) + `organization` (B2B reserve); admin roles → IdP |
| UserRights (29) | UserRight | 📋 Authorization → OAuth2/OIDC roles + Spring Security, not DB rows |
| UserAudit (6) | AbstractUserAudit, UserPasswordChangeAudit, BruteForceLoginDisabledAudit | 📋 Security audit belongs to the identity layer; agent actions → `agent_activity_log` |
| BruteForceLoginAttempts (9450) | BruteForceLoginAttempts | 📋 Login throttling → auth service + Redis counters |
| SapUserVerifiTokens (62) | SAPUserVerificationToken | ➕ **`verification_token`** — OTP-first login/registration is the Indian B2C norm; hashed token + purpose + expiry + attempt counter, mirroring the SAP shape |
| AbstractContactInfo (26) | PhoneContactInfo | 🔁 `customer.phone`; multi-number book deferred |
| Carts (43) / CartEntries (44) | Cart/CartEntry | ✅ `cart` / `cart_entry` |
| Orders (45) / OrderEntries (46) + props | Order/OrderEntry | ✅ `customer_order` / `order_entry` (immutable snapshots) |
| Quotes (60) / QuoteEntries (61) | Quote/QuoteEntry | 🚫 B2B RFQ — deprecated per Phase 1+2 decision; revisit with wholesale |
| PaymentInfos (42) | PaymentInfo + CreditCard/Debit/Invoice subtypes | ✅ `payment_instrument` (tokenized; subtype-per-class → `method_type` enum) |
| PaymentModes (41) | PaymentMode | 🔁 `payment_instrument.method_type` + gateway config; no separate mode entity needed |
| DeliveryModes (40) | DeliveryMode | ✅ `delivery_mode` + `delivery_mode_translation` + `delivery_cost` |
| Discounts (48) | Discount | 🚫 Legacy discount engine — superseded by the promotion engine (its own §5/§6 below) |
| Taxes (47) | Tax | ✅ `tax_class` + `tax_rate` (GST slabs, HSN, value thresholds) |
| Currencies (33) | Currency | ✅ `currency` |
| Languages (32) | Language | ✅ `locale` (BCP-47) |
| Countries (34) / Regions (35) | Country/Region | 🔁 `CHAR(2)` country codes + state-as-text on `address` (Indian states); no lookup tables until multi-country ships |
| Medias (30) + MediaProps | Media | ✅ `media` |
| DerivedMedias (31) | DerivedMedia | ✅ `media_rendition` |
| MediaContainer (50) / MediaFormat (51) / MediaContext (52) / MediaFormatMapping (53) | container/format model | 🔁 `media_rendition.format` — one asset, many renditions, without the 4-table indirection |
| MediaFolders (54) | MediaFolder | 📋 Object-storage key prefixes (`media.storage_key`) |
| Link (+ ProductMediaLink) | relation storage | 🔁 Every relation is a first-class join table (`product_media`, `product_category`, …), never generic links |
| SavedQueries (150) | SavedQuery | 🚫 FlexibleSearch tooling — no FlexibleSearch in target |
| SavedValues (334) / SavedValueEntry (335) | hMC change audit | 📋 Entity auditing → Hibernate Envers or CDC when required |
| UserProfiles (1119) | UserProfile | 🚫 Backoffice UI preferences — Backoffice is replaced |
| DynamicContent (101) / AuditReportConfig | dynamic scripts | 🚫 Runtime-deployed code is an anti-goal; logic ships via CI/CD |
| SystemSetupAudit (120) | SystemSetupAudit | 📋 Flyway's `flyway_schema_history` |
| StoredHttpSessions (121) | StoredHttpSession | 📋 Spring Session + Redis |
| CorsConfigProperty (800) | CorsConfigurationProperty | 📋 `application.yml` |
| Type system (ComposedType/AttributeDescriptor/EnumerationValue/ViewType/…) | metatypes | 📋 JPA entities *are* the type system; enums are CHECK constraints |
| SearchRestriction | row-level query filters | 📋 Service-layer authorization |
| Test*/IndexTestItem (7777) / GenericTestItem / InMemoryCart* | test & jalo-only types | 🚫 Test fixtures |
| `EntryGroup` atomic + `entryGroups` on AbstractOrder | order entry grouping | 🚫 Bundle/configurator grouping deferred with CPQ (Phase 2 DROP); revisit if "outfit sets" ship |

## 2. catalog-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| Catalogs (600) / CatalogVersions (601) | Catalog/CatalogVersion | 🚫 **Deliberate** (ERD decision Q11): no dual staged/online rows — status lifecycle + `product_store.published_at` + version-audit tables replace the whole mechanism |
| Keywords (602) + Prod2KeywordRel (604) + Cat2KeywordRel (605) | Keyword | ➕ **`product_search_keyword`** (per-locale merchandising terms per product); category keywords 🔁 category translations + `search_synonym` |
| Agreements (603) | Agreement | 🚫 B2B catalog agreements — deprecated with the B2B context |
| ProductReferences (606) | ProductReference | ✅ `product_reference` (typed: CROSS_SELL/UP_SELL/SIMILAR/COMPLETE_THE_LOOK/ACCESSORY) |
| ClassificationAttrs (607) | ClassificationAttribute | ✅ `attribute_definition` + translation |
| ClassAttrValues (608) | ClassificationAttributeValue | ✅ `attribute_option` + translation |
| Attr2ValueRel (609) | AttributeValueAssignment | 🔁 `attribute_option.attribute_id` — direct FK, no assignment join needed |
| Cat2AttrRel (610) | ClassAttributeAssignment | ✅ `category_attribute` (template scoping: mandatory/position per category) |
| ProductFeatures (611) | ProductFeature | ✅ `product_attribute_value` (typed EAV, `num_nonnulls = 1` CHECK) |
| ClAttrUnt (612) | ClassificationAttributeUnit | 🔁 `attribute_definition.unit`; unit-conversion machinery dropped |
| Cat2PrincRel (613) / Pcp2WrtbleCVRel (617) / Pcpl2RdbleCVRel (618) | catalog/category permissions | 🚫 Editorial permissions → admin app roles; storefront visibility → `product_store` |
| CatVerDiffs (615) | catalog compare reports | 🚫 Falls with the sync engine |
| ItemSyncTimestamps (619) / SynAttCfg (620) / SyncJob2TypeRel (621) / SyncJob2LangRel (622) / SyncJob2PcplRel (623) / CatalogVersionSyncJob (624) / CVSyncCronJobHistories (523) | sync engine | 🚫 The batch cron-diff-and-copy machinery is replaced by `event_outbox` + status lifecycle (headline Phase 1+2 TRANSFORM decision) |
| PreviewTickets (667) | PreviewTicket | 📋 Preview-as-user → short-lived signed token, not a table |
| ConfiguratorSettings (130) / AbstrCfgProductInfo (131) | CPQ configurator | 🚫 Complex-products configurator dropped in Phase 2 |
| Categories (142) | Category (+ ClassificationClass, which *extends* Category) | ✅ `category` + `category_translation`; classification-class role → `category_attribute` |
| Cat2ProdRel (143) | CategoryProductRelation | ✅ `product_category` |
| Cat2CatRel (144) | CategoryCategoryRelation | ✅ `category_parent` (DAG, ordered) |
| Cat2MedRel (145) + Category.thumbnail/picture/`normal`/`detail`… MediaCollections | category imagery | ➕ **`category_media`** (BANNER/THUMBNAIL/ICON, ordered) — navigation tiles and PLP banners are core fashion UX |
| VariantType / VariantAttributeDescriptor (type-system) | typed variants | 🚫 Compile-time variant typing dropped; ✅ schema-less equivalent = `variant_axis` / `variant_axis_value` / `product_variant_axis_value` |
| VariantProduct (extends Product, Products table) | VariantProduct | ✅ `product_variant` (full SKU) |
| Company (UserGroups table) | Company | 🔁 `organization` (reserved B2B extension point) |
| ClassificationSystem/Version (Catalogs/CatalogVersions) | classification catalog | 🚫 Classification-as-catalog versioning falls with catalog versions; attribute model is first-class instead |
| CatalogOverview / DuplicateCatalogItemCodesView / ExecutedPublicationsView / ModifiedCatalogItemsView / Item*VersionView | ViewTypes (FlexibleSearch views) | 📋 Plain SQL queries/views in the target when needed |

## 3. europe1-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| PriceRows (1055) | PriceRow | ✅ `price_row` — same dimensional shape (target × segment × store × currency × min_qty × date range) + `mrp`; `channel` → `store_id`; `unit`/`unitFactor` dropped with units; `giveAwayPrice` → `cart_entry.is_gift` |
| TaxRows (1054) | TaxRow | ✅ `tax_class` + `tax_rate` (date-ranged, region-scoped, value-threshold GST) |
| DiscountRows (1052) / GlobalDiscountRows (1053) | DiscountRow/GlobalDiscountRow | 🚫 Legacy row-based discounts superseded by the promotion engine; seasonal markdowns = date-ranged `price_row`s |
| ProductPriceGroup/UserPriceGroup/… (dynamic enums, no tables) | group targeting | ✅ First-class tables: `price_group`, `customer_segment` |

## 4. voucher-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| Discounts (48) | Voucher / SerialVoucher / PromotionVoucher | 🚫 The legacy voucher-as-Discount path is **dead at runtime in the source itself** (shadowed by couponservices via bean aliasing — Phase 1+2 finding); target implements only the coupon model: `coupon` (SINGLE_CODE ≈ PromotionVoucher, MULTI_CODE ≈ SerialVoucher) + `code_generation_config` + `coupon_generated_batch` |
| VoucherInvalidations (1600) | VoucherInvalidation | ✅ `coupon_redemption` (code + customer + order + timestamp; written on placement, removed on cancel) |
| Restrictions (1601) | Restriction + Product/Quantity/Category/Order/Date/User/NewCustomer/OrderQuantity/OrderTotal subtypes | 🔁 Restated as condition predicates in the promotion rule tree (`qualifying_products`, `qualifying_categories`, `cart_total`, `target_segments`, new-customer/order-count/lifetime-spend conditions) — seed rows in `rule_condition_definition`, instances in `promotion.conditions` JSONB |
| `AbstractOrder.appliedVoucherCodes` (StringCollection) | applied codes | ✅ Normalized per your master prompt's explicit rule: `cart_coupon` / `order_coupon` rows, never a string collection |

## 5. promotions-items.xml (legacy engine)

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| Promotion (5010) | AbstractPromotion + 14 concrete mechanic subtypes (FixedPrice, Percentage, BOGOF, MultiBuy, SteppedMultiBuy, Bundle, PerfectPartner ×3, Threshold ×5) | ✅ One `promotion` table; each mechanic = a seeded `rule_action_definition` + parameters (the modern engine's data-driven approach, deliberately not class-per-mechanic) |
| PromotionRestriction (5011) | Product/User restrictions | 🔁 Conditions in `promotion.conditions` JSONB |
| PromotionPriceRow (5012) | per-currency values | 🔁 Per-currency amounts inside action parameters (JSONB) |
| PromotionResult (5013) | PromotionResult | ✅ `promotion_result` (+ `promotion_version` pinning) |
| OrderEntryConsumed (5014) | PromotionOrderEntryConsumed | ✅ `promotion_consumed_entry` (qty + adjusted unit price + entry FK) |
| PromotionAction (5015) | AbstractPromotionAction + subtypes | ✅ `promotion_applied_action` (typed enum + detail JSONB) |
| QuantityAndPricesRow (5016) | stepped multi-buy tiers | 🔁 Tier arrays in action parameters (JSONB) |
| PromotionGroup (5017) | PromotionGroup | 🔁 Split by actual role: exclusivity → `rule_group`; website scoping → `promotion_store` |
| ProdPromRelations (5018) / CatPromRelations (5019) | product/category ↔ promotion | ✅ `promotion_product_index` / `promotion_category_index` |
| Cached* (jalo-only) | caching mirrors | 📋 Redis caching layer |
| `AbstractOrder.previousDeliveryMode` | delivery-mode undo | 🔁 `promotion_applied_action.detail` (replaced mode/cost recorded per action) |

## 6. promotionengineservices-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| (Rules 5103, shared) | PromotionSourceRule / RuleBasedPromotion | ✅ Unified into `promotion` — source rule and generated promotion object are one entity in the target (no compile step, so no split); `excludeFromStorefrontDisplay` → `exclude_from_display` |
| PromotionActionParameter (5406) | PromotionActionParameter | 🔁 `promotion_applied_action.detail` JSONB |
| ProdForPromoSourceRule (5402) | product index | ✅ `promotion_product_index` |
| CatForPromoSourceRule (5403) | category index | ✅ `promotion_category_index` |
| ExcludedCatForRule (5020) / ExcludedProductForRule (5021) | exclusions | ✅ `excluded` flag on the two index tables |
| CombinedCatsForRule (5022) | multi-category AND conditions | 🔁 The JSONB condition tree preserves grouping natively (this table only existed because the CLOB wasn't queryable — the exact defect the JSONB design fixes) |
| PromotionGroup2PromotionSourceRuleRelation | website scoping | ✅ `promotion_store` |
| Campaign2SourceRuleRel (5310, declared in ruleengineservices) | campaign ↔ rule | ➕ **`campaign`** + **`promotion_campaign`** — also closes the previously dangling CAMPAIGN reference in `cms_restriction` |
| PromotionSourceRuleConditionConstraint | validation constraint | 📋 Bean Validation on the authoring API |

## 7. ruleengine-items.xml (Drools runtime — replaced wholesale)

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| EngineRules (5100) | AbstractRuleEngineRule/DroolsRule (compiled DRL text, checksums, versions) | 🚫 No Drools, no compile step, no generated-rule storage; publish history/rollback → `promotion_version` |
| RulesModule (5101) / DroolsKIEBase (5200) / DroolsKIESession (5201) / DroolsKIEModuleMedia | KIE module/base/session config + compiled bytecode blobs | 🚫 Drools deployment infrastructure — nothing to migrate |
| RuleEngineContext (5102) / CatVer2RulesContext (5202) | evaluation-context ↔ catalog-version mapping | 🚫 Falls with both Drools and catalog versions; store scoping via `promotion_store` |

## 8. ruleengineservices-items.xml

| SAP table (typecode) | ItemType(s) | Status → Target |
|---|---|---|
| Rules (5103) | AbstractRule/SourceRule (conditions/actions CLOBs) | ✅ `promotion` with **queryable JSONB** trees (the CLOB-opacity fix); status/priority/dates/max-runs/fired-message all carried (`promotion` + `promotion_translation`) |
| RuleGroup (5104) | RuleGroup | ✅ `rule_group` (incl. `exclusive`) |
| RuleToEngineRuleTypeMap (5105) | rule-type → engine-type mapping | 🚫 Single rule domain (promotions) in the target; extensibility lives in the definition catalog |
| RuleTemplates (5106) | SourceRuleTemplate/PromotionSourceRuleTemplate | 🚫 for v1 — authoring convenience; add a `promotion_template` (same JSONB shape) in phase 2 if merchandisers want it |
| RuleCondDef (5300) / RuleCondDefParam (5301) / RuleCondDefCat (5302) | condition building blocks | ✅ `rule_condition_definition` (+ `parameter_schema` JSONB replacing the parameter rows, `category` column replacing the category table) |
| RuleActionDef (5303) / RuleActionDefParam (5304) / RuleActionDefCat (5305) | action building blocks | ✅ `rule_action_definition` (same consolidation) |
| RuleCondDefCatRel (5306) / RuleActDefCatRel (5307) | definition ↔ category joins | 🔁 `category` column |
| RuleConDefRuleTypeMap (5308) / RuleActDefRuleTypeMap (5309) | definition ↔ rule-type joins | 🚫 Single rule domain |
| RuleEngineCronJob / RuleEngineJob | compile/publish jobs | 🚫 No compile step; publishing is a transaction + `promotion_version` insert |
| ObjectPatternConstraint | validation | 📋 Bean Validation |

---

## 9. Gaps found and fixed by this audit

Added to [migration-phase4-target-schema.sql](../sql/migration-phase4-target-schema.sql) §15 (total now **107 tables**):

| New table | Source it covers | Why it's a real gap, not scope creep |
|---|---|---|
| `category_media` | Cat2MedRel (145) + Category media attributes | Category tiles/banners/icons are core fashion navigation; the schema had product imagery only |
| `product_search_keyword` | Keywords (602) + Prod2KeywordRel (604) | Per-locale merchandising search terms feed the search index; nothing else in the schema carried this |
| `verification_token` | SapUserVerifiTokens (62) | OTP-first login/registration is standard for Indian B2C; hashed token + purpose + expiry + attempt counter |
| `campaign` | Campaign2SourceRuleRel (5310) | `cms_restriction` already referenced CAMPAIGN with no backing table — a dangling concept this closes |
| `promotion_campaign` | same | Many-to-many campaign ↔ promotion, as in the source |

## 10. Items worth a conscious sign-off (accounted for, but by omission)

1. **Quote/RFQ** (Quotes/QuoteEntries) — dropped with B2B; confirm wholesale timeline hasn't changed.
2. **Rule templates** (RuleTemplates 5106) — authoring convenience deferred; cheap to add later since it shares the JSONB shape.
3. **Entry groups** (`EntryGroup` on orders) — bundle grouping deferred with CPQ; revisit if "shop the look" bundles become orderable as a unit.
4. **Country/Region lookup tables** — deliberately strings for an India-only launch; a multi-country expansion reintroduces them.
5. **User/password audit tables** — deferred to the identity layer; if auth ends up fully self-managed (no external IdP), a `security_audit` table should be added alongside `verification_token`.
