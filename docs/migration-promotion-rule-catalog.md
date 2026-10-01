# Deliverables 7, 8 & 9 — Promotion Condition, Action & Rule-Engine Inventory
## Parsed from the canonical SAP `essentialdata` impex files

Companion seed: [`sql/_shared/promotion/20-rule-definitions.sql`](../sql/_shared/promotion/20-rule-definitions.sql) — 39 validated `INSERT`s ready for Wave 3.

---

## 1. Method and scope

The discovery phase established that **the promotion mechanic catalog is not discoverable from `items.xml`** — the modern engine has a single generic `RuleBasedPromotion` type, and every actual mechanic lives in impex-seeded definition rows. This deliverable parses those rows.

**106 impex files** mention `RuleConditionDefinition`/`RuleActionDefinition`. Only **five are canonical**; the rest are locale translations (`_de`, `_hi`, `_ja` …) or test fixtures. Sources used:

| Source | Contributes |
|---|---|
| `rule-engine/ruleengineservices/…/essentialdata-coredefinitions.impex` | Structural conditions (`y_group`, `y_container`, `y_rule_executed`) + `y_halt` |
| `rule-engine/ruledefinitions/…/essentialdata-definitions.impex` | The bulk — 8 conditions, 14 actions |
| `promotion-engine/promotionengineservices/…/essentialdata-definitions.impex` | 3 parameterised message actions |
| `coupon/couponservices/…/essentialdata-definitions.impex` | `y_qualifying_coupons`, `y_given_coupon` |
| `personalization-promotion/…/essentialdata_personalizationpromotions.impex` | `cx_aware_promotion` |

**Excluded:** `sapproductconfigrules` (CPQ — dropped in Phase 2), all `_xx` locale files, all `test/` fixtures.

**Totals: 13 condition definitions · 19 action definitions · 33 condition parameters · 42 action parameters · 10 categories.**

---

## 2. The finding that makes the catalog make sense: containers

The brief lists BOGO, multi-buy and stepped multi-buy as promotion types. **None of them exists as a distinct action.** There is no `y_bogo`.

Instead the engine expresses all of them through a **container** mechanism — two parameters that appear across the partner/subset/bundle actions:

- `qualifying_containers` — `Map(containerId → quantity)`: what must be in the cart to trigger
- `target_containers` — `Map(containerId → quantity)`: what actually receives the benefit

A container is a named group of order entries produced by a qualifying condition. So:

| Brief's "promotion type" | Actually expressed as |
|---|---|
| BOGO | `y_qualifying_products` (qty 2) → `y_partner_order_entry_percentage_discount` with target qty 1 @ 100% |
| Multi-buy (3 for ₹2000) | `y_qualifying_products` (qty 3) → `y_target_bundle_price` |
| Stepped multi-buy | Multiple rules, one per tier, with `maxAllowedRuns` and priority ordering |
| Perfect partner | `qualifying_containers` = group A, `target_containers` = group B |

**Consequence for the target build:** the interpreter must implement the container concept as a first-class runtime notion — a condition doesn't just return true/false, it *yields matched entries into a named container* that actions later consume. Get this wrong and roughly half the mechanic set becomes unbuildable. It is also precisely what `promotion_consumed_entry` records, which is why that table matters as much as the discovery phase claimed.

---

## 3. Deliverable 7 — Condition inventory (13)

| # | Code | Category | Translator | Parameters | Fashion B2C |
|---|---|---|---|---|---|
| 1 | `y_group` | general | `ruleGroupConditionTranslator` | `operator` (AND/OR/NOT) | ✅ **Core** — the AND/OR/NOT tree |
| 2 | `y_container` | general | `ruleContainerConditionTranslator` | `id` | ✅ **Core** — see §2 |
| 3 | `y_rule_executed` | general | `ruleActionConditionTranslator` | `rule`, `allowed` | ✅ Rule interdependency |
| 4 | `y_cart_total` | cart | `ruleCartTotalConditionTranslator` | `operator`, `value` (currency→amount) | ✅ Threshold promos |
| 5 | `y_qualifying_products` | cart | `ruleQualifyingProductsConditionTranslator` | `operator`, `quantity`, `products_operator`, `products`, ~~`catalog`~~ | ✅ Product promos |
| 6 | `y_qualifying_categories` | cart | `qualifyingCategoriesConditionTranslator` | `operator`, `quantity`, `categories_operator`, `categories`, `excluded_categories`, `excluded_products`, ~~`catalog`~~ | ✅ Category promos |
| 7 | `y_target_customers` | customer | `ruleTargetCustomersConditionTranslator` | `customer_groups_operator`, `customer_groups`, `customers`, `excluded_customer_groups`, `excluded_customers` | ✅ Segment targeting |
| 8 | `y_product_price` | cart | `ruleProductPriceConditionTranslator` | `operator`, `value` | ✅ Price-band promos |
| 9 | `y_qualifying_coupons` | coupon | `ruleQualifyingCouponsConditionTranslator` | `coupons` | ✅ **Coupon gate** |
| 10 | `y_order_threshold_perfect_partner` | cart | `ruleOrderThresholdPerfectPartnerConditionTranslator` | `product`, `cart_threshold`, `is_discounted_price_included`, ~~`catalog`~~ | ✅ Threshold + partner |
| 11 | `y_customer_support` | customer | `ruleCustomerSupportConditionTranslator` | `value` | 🟡 Agent-only promos (gate Q17) |
| 12 | `y_qualifying_group_types` | cart | `ruleEntryGroupTypeConditionTranslator` | `operator`, `groupTypes` | ❌ Bundle/CPQ entry groups |
| 13 | `cx_aware_promotion` | general | `ruleCxPromotionActionResultTranslator` | — | 🟡 Needs a personalization engine |

**10 of 13 port directly. `catalog` parameters are dropped throughout** — the target has no catalog versioning.

## 4. Deliverable 8 — Action inventory (19)

| # | Code | Category | Executor | Key parameters | Fashion B2C |
|---|---|---|---|---|---|
| 1 | `y_order_percentage_discount` | cart_discounts | `ruleOrderPercentageDiscountAction` | `value` | ✅ |
| 2 | `y_order_fixed_discount` | cart_discounts | `ruleOrderFixedDiscountAction` | `value` (per currency) | ✅ |
| 3 | `y_order_entry_percentage_discount` | product_discounts | `ruleOrderEntryPercentageDiscountAction` | `value` | ✅ |
| 4 | `y_order_entry_fixed_discount` | product_discounts | `ruleOrderEntryFixedDiscountAction` | `value` | ✅ |
| 5 | `y_order_entry_fixed_price` | product_discounts | `ruleOrderEntryFixedPriceAction` | `value` | ✅ Fixed price |
| 6 | `y_target_bundle_price` | product_discounts | `ruleTargetBundlePriceAction` | `value`, `selection_strategy`, `qualifying_containers` | ✅ **Bundle / multi-buy** |
| 7 | `y_free_gift` | product_discounts | `ruleFreeGiftAction` | `product`, `quantity`, `qualifying_containers` | ✅ |
| 8 | `y_partner_order_entry_percentage_discount` | partner_product_discounts | `rulePartnerOrderEntryPercentageDiscountAction` | `value`, `selection_strategy`, `qualifying_containers`, `target_containers` | ✅ **BOGO** |
| 9 | `y_partner_order_entry_fixed_discount` | partner_product_discounts | `rulePartnerOrderEntryFixedDiscountAction` | as above | ✅ |
| 10 | `y_partner_order_entry_fixed_price` | partner_product_discounts | `rulePartnerOrderEntryFixedPriceAction` | as above | ✅ |
| 11 | `y_subset_order_entry_percentage_discount` | subset_discounts | `ruleSubsetOrderEntryPercentageDiscountAction` | `select_currency`, `value`, containers | ✅ Multi-buy subset |
| 12 | `y_subset_order_entry_fixed_discount` | subset_discounts | `ruleSubsetOrderEntryFixedDiscountAction` | + `distribute_strategy` (UNIFORM) | ✅ |
| 13 | `y_change_delivery_mode` | shipping | `ruleChangeDeliveryModeAction` | `delivery_mode` | ✅ **Free shipping** |
| 14 | `y_given_coupon` | coupon | `ruleGiveCouponAction` | `value` (coupon) | ✅ Award-a-coupon |
| 15 | `y_trigger_message` | general | `ruleTriggerMessageAction` | — | ✅ Potential-promo message |
| 16 | `y_trigger_message_parameterized_cart_total_threshold` | general | `ruleTriggerMessageAction` | `cart_total_threshold_parameter` | ✅ "Add ₹200 more…" |
| 17 | `y_trigger_message_parameterized_category` | general | `ruleTriggerMessageAction` | `qualifying_categories`, quantity | ✅ |
| 18 | `y_trigger_message_parameterized_product` | general | `ruleTriggerMessageAction` | `qualifying_products`, quantity | ✅ |
| 19 | `y_halt` | general | `ruleHaltAction` | — | ✅ Stops evaluation |

**All 19 port.** Categories: `general`, `cart_discounts`, `product_discounts`, `partner_product_discounts`, `subset_discounts`, `shipping`, `coupon` — these drive the rule-builder UI grouping and carry over as-is.

---

## 5. Gaps — required by the brief, absent from SAP OOTB

Cross-checking the brief's voucher-restriction and promotion lists against the parsed catalog:

| Brief requires | OOTB | Resolution |
|---|---|---|
| Minimum order value | ✅ `y_cart_total` | — |
| Product / category / quantity restriction | ✅ | — |
| Customer restriction | ✅ `y_target_customers` | — |
| Date restriction | ✅ *(promotion `start_at`/`end_at`, not a condition)* | — |
| Free shipping | ✅ `y_change_delivery_mode` | — |
| **New customer** | ❌ | **`y_is_new_customer`** — net-new |
| **Customer order count** | ❌ | **`y_customer_order_count`** — net-new |
| **Customer lifetime spend** | ❌ | **`y_customer_lifetime_spend`** — net-new |
| **Brand promotion** (fashion) | ❌ | **`y_qualifying_brands`** — net-new |
| **Collection promotion** (fashion) | ❌ | **`y_qualifying_collections`** — net-new |
| **Per-store promotion** (multi-store) | ❌ *(SAP used PromotionGroup↔website, not a condition)* | **`y_target_stores`** — net-new |
| **Pickup-only promotion** | ❌ | **`y_fulfilment_type`** — net-new |

**Seven net-new condition definitions**, all in the seed file. The first three are exactly why `PromotionFactContext` carries `orderCount`, `lifetimeSpend` and `isNewCustomer` — that decision now has a concrete driver rather than being speculative.

---

## 6. Deliverable 9 refresh — rule engine inventory

Confirmed against the parsed data, consistent with discovery §5.1:

| Concept | SAP | Target |
|---|---|---|
| Definition catalog | `RuleConditionDefinition` / `RuleActionDefinition` + `*Parameter` + `*Category` + `*RuleTypeMapping` | `rule_condition_definition` / `rule_action_definition` with `parameter_schema` JSONB (parameter and category tables collapsed) |
| Authored rule | `SourceRule.conditions/actions` CLOB | `promotion.conditions/actions` **JSONB** (queryable) |
| Translation | `translatorId` → Spring bean | `evaluator_key` / `executor_key` → strategy registry |
| Compilation | IR → DRL → KIE module | `RuleCompiler` → `promotion_compiled_rule` (executable plan, cached) |
| Runtime | Drools KIE session (pooled) | `RuleRuntime` over `PromotionFactContext` |
| Result | `PromotionResult` + consumed entries | `promotion_result` + `promotion_consumed_entry` |
| Rule type mapping | `RuleToEngineRuleTypeMapping` | Dropped — single rule domain |

**Parameter type translation** applied in the seed: `Map(ItemType(Currency),BigDecimal)` → JSON object *(currency→amount)*; `List(ItemType(X))` → array of codes with `x-ref`; `Enum(...)` → string with `x-enum`; `ItemType(Catalog)` → **removed**.

---

## 7. What ships

[`sql/_shared/promotion/20-rule-definitions.sql`](../sql/_shared/promotion/20-rule-definitions.sql) — **39 INSERT statements**, parenthesis-balanced, all 39 JSONB literals parse:

- 13 condition definitions ported
- 19 action definitions ported
- 7 net-new conditions for the fashion/multi-store gaps

This is Wave-3 build input, not documentation: it populates the two tables the rule builder reads to render its palette.

**Two build implications:**
1. **Implement containers first** (§2). Half the mechanic set is unreachable without them, and they are the least obvious part of the design.
2. **Each `evaluator_key` / `executor_key` needs a strategy bean.** That is **32 strategies** (13+19 ported) plus 7 net-new evaluators = **39 implementations** — a concrete, countable Wave-3 backlog, each one directly testable against the scenarios already written in `promotion-scenario-suite.feature`.

---

## 8. Deliverable status

| # | Deliverable | Status |
|---|---|---|
| 7 | Promotion condition inventory | ✅ **Done** — 13 + 7 net-new |
| 8 | Promotion action inventory | ✅ **Done** — 19 |
| 9 | Rule engine inventory | ✅ Refreshed against parsed data |

**Remaining partial: 3 (ItemType), 4 (Spring bean), 5 (Java service), 12 (bounded-context restatement).** All four are bulk enumeration rather than analysis — mechanically extractable whenever wanted.
