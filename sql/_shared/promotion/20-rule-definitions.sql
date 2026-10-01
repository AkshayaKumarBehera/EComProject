-- ============================================================================
-- Seed: rule_condition_definition / rule_action_definition
-- Deliverables 7 & 8. Derived from the canonical SAP essentialdata impex:
--   rule-engine/ruleengineservices  (structural)
--   rule-engine/ruledefinitions     (core commerce conditions + actions)
--   promotion-engine/promotionengineservices (parameterised messages)
--   coupon/couponservices           (coupon condition + give-coupon action)
--   personalization-promotion       (segment-aware condition)
-- CPQ (sapproductconfigrules) deliberately excluded - dropped in Phase 2.
--
-- Adaptations for the target:
--   * `catalog` parameters removed  - no catalog versioning in the target
--   * SAP `translatorId` -> evaluator_key / executor_key
--   * typed parameters -> JSON Schema in parameter_schema
-- ============================================================================

-- ---------- CONDITIONS (13 ported) ----------
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_group', 'general', 1100, 'group', true, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"RuleGroupOperator"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_container', 'general', 1000, 'container', true, '{"type":"object","properties":{"id":{"type":"string"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_rule_executed', 'general', 1200, 'action', false, '{"type":"object","properties":{"rule":{"type":"string","x-ref":"AbstractRule"},"allowed":{"type":"boolean"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_cart_total', 'general', 1200, 'cartTotal', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_products', 'general', 1100, 'qualifyingProducts', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"quantity":{"type":"integer"},"products_operator":{"type":"string","x-enum":"CollectionOperator"},"products":{"type":"array","items":{"type":"string"},"x-ref":"Product"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_categories', 'general', 1000, 'qualifyingCategories', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"quantity":{"type":"integer"},"categories_operator":{"type":"string","x-enum":"CollectionOperator"},"categories":{"type":"array","items":{"type":"string"},"x-ref":"Category"},"excluded_categories":{"type":"array","items":{"type":"string"},"x-ref":"Category"},"excluded_products":{"type":"array","items":{"type":"string"},"x-ref":"Product"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_target_customers', 'general', 1000, 'targetCustomers', false, '{"type":"object","properties":{"customer_groups_operator":{"type":"string","x-enum":"CollectionOperator"},"customer_groups":{"type":"array","items":{"type":"string"},"x-ref":"UserGroup"},"customers":{"type":"array","items":{"type":"string"},"x-ref":"Customer"},"excluded_customer_groups":{"type":"array","items":{"type":"string"},"x-ref":"UserGroup"},"excluded_customers":{"type":"array","items":{"type":"string"},"x-ref":"Customer"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_product_price', 'general', 900, 'productPrice', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_customer_support', 'general', 1000, 'customerSupport', false, '{"type":"object","properties":{"value":{"type":"boolean"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_group_types', 'general', 800, 'entryGroupType', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"MembershipOperator"},"groupTypes":{"type":"array","items":{"type":"string"},"x-ref":"GroupType"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_order_threshold_perfect_partner', 'general', 700, 'orderThresholdPerfectPartner', false, '{"type":"object","properties":{"product":{"type":"string","x-ref":"Product"},"cart_threshold":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}},"is_discounted_price_included":{"type":"boolean"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_coupons', 'general', 800, 'qualifyingCoupons', false, '{"type":"object","properties":{"coupons":{"type":"array","items":{"type":"string"},"x-ref":"AbstractCoupon"}}}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('cx_aware_promotion', 'general', 200, 'cxPromotionActionResult', false, '{"type":"object","properties":{}}'::jsonb, TRUE);

-- ---------- ACTIONS (19 ported) ----------
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_halt', 'general', 1000, 'ruleHaltAction', '{"type":"object","properties":{}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_order_percentage_discount', 'general', 1100, 'ruleOrderPercentageDiscountAction', '{"type":"object","properties":{"value":{"type":"number"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_order_fixed_discount', 'general', 1000, 'ruleOrderFixedDiscountAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_order_entry_percentage_discount', 'general', 1400, 'ruleOrderEntryPercentageDiscountAction', '{"type":"object","properties":{"value":{"type":"number"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_order_entry_fixed_discount', 'general', 1300, 'ruleOrderEntryFixedDiscountAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_order_entry_fixed_price', 'general', 1200, 'ruleOrderEntryFixedPriceAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_target_bundle_price', 'general', 1100, 'ruleTargetBundlePriceAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}},"selection_strategy":{"type":"string","x-enum":"OrderEntrySelectionStrategy"},"qualifying_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_free_gift', 'general', 1000, 'ruleFreeGiftAction', '{"type":"object","properties":{"product":{"type":"string","x-ref":"Product"},"quantity":{"type":"integer"},"qualifying_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_partner_order_entry_percentage_discount', 'general', 1200, 'rulePartnerOrderEntryPercentageDiscountAction', '{"type":"object","properties":{"value":{"type":"number"},"selection_strategy":{"type":"string","x-enum":"OrderEntrySelectionStrategy"},"qualifying_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}},"target_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_partner_order_entry_fixed_discount', 'general', 1100, 'rulePartnerOrderEntryFixedDiscountAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}},"selection_strategy":{"type":"string","x-enum":"OrderEntrySelectionStrategy"},"qualifying_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}},"target_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_partner_order_entry_fixed_price', 'general', 1000, 'rulePartnerOrderEntryFixedPriceAction', '{"type":"object","properties":{"value":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}},"selection_strategy":{"type":"string","x-enum":"OrderEntrySelectionStrategy"},"qualifying_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}},"target_containers":{"type":"object","description":"container id -> quantity","additionalProperties":{"type":"integer"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_subset_order_entry_percentage_discount', 'general', 1300, 'ruleSubsetOrderEntryPercentageDiscountAction', '{"type":"object","properties":{"select_currency":{"type":"string","x-ref":"Currency"},"value":{"type":"number"},"qualifying_containers":{"type":"object","description":"container id -> amount","additionalProperties":{"type":"number"}},"target_containers":{"type":"array","items":{"type":"string"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_subset_order_entry_fixed_discount', 'general', 1200, 'ruleSubsetOrderEntryFixedDiscountAction', '{"type":"object","properties":{"select_currency":{"type":"string","x-ref":"Currency"},"value":{"type":"number"},"qualifying_containers":{"type":"object","description":"container id -> amount","additionalProperties":{"type":"number"}},"target_containers":{"type":"array","items":{"type":"string"}},"distribute_strategy":{"type":"string","x-enum":"FixedDiscountDistributeStrategy"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_change_delivery_mode', 'general', 1000, 'ruleChangeDeliveryModeAction', '{"type":"object","properties":{"delivery_mode":{"type":"string","x-ref":"DeliveryMode"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_trigger_message', 'general', 1000, 'ruleTriggerMessageAction', '{"type":"object","properties":{}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_trigger_message_parameterized_cart_total_threshold', 'general', 100, 'ruleTriggerMessageAction', '{"type":"object","properties":{"cart_total_threshold_parameter":{"type":"object","description":"currency code -> amount","additionalProperties":{"type":"number"}}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_trigger_message_parameterized_category', 'general', 100, 'ruleTriggerMessageAction', '{"type":"object","properties":{"qualifying_categorizied_products_quantity":{"type":"integer"},"qualifying_categories":{"type":"array","items":{"type":"string"},"x-ref":"Category"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_trigger_message_parameterized_product', 'general', 100, 'ruleTriggerMessageAction', '{"type":"object","properties":{"qualifying_products_quantity":{"type":"integer"},"qualifying_products":{"type":"array","items":{"type":"string"},"x-ref":"Product"}}}'::jsonb, TRUE);
INSERT INTO rule_action_definition (code, category, position, executor_key, parameter_schema, active) VALUES
  ('y_given_coupon', 'general', 1500, 'ruleGiveCouponAction', '{"type":"object","properties":{"value":{"type":"string","x-ref":"AbstractCoupon"}}}'::jsonb, TRUE);

-- ---------- NET-NEW (7): required by the brief, no SAP OOTB equivalent ----------
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_is_new_customer', 'customer', 210, 'isNewCustomerEvaluator', false, '{"type":"object","properties":{"value":{"type":"boolean"}},"required":["value"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_customer_order_count', 'customer', 220, 'customerOrderCountEvaluator', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"count":{"type":"integer"}},"required":["count","operator"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_customer_lifetime_spend', 'customer', 230, 'customerLifetimeSpendEvaluator', false, '{"type":"object","properties":{"operator":{"type":"string","x-enum":"AmountOperator"},"value":{"type":"object","additionalProperties":{"type":"number"}}},"required":["value"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_brands', 'cart', 240, 'qualifyingBrandsEvaluator', false, '{"type":"object","properties":{"brands":{"type":"array","items":{"type":"string"},"x-ref":"Brand"},"quantity":{"type":"integer"}},"required":["brands"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_qualifying_collections', 'cart', 250, 'qualifyingCollectionsEvaluator', false, '{"type":"object","properties":{"collections":{"type":"array","items":{"type":"string"},"x-ref":"Collection"},"quantity":{"type":"integer"}},"required":["collections"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_target_stores', 'general', 260, 'targetStoresEvaluator', false, '{"type":"object","properties":{"stores":{"type":"array","items":{"type":"string"},"x-ref":"Store"}},"required":["stores"]}'::jsonb, TRUE);
INSERT INTO rule_condition_definition (code, category, position, evaluator_key, allows_children, parameter_schema, active) VALUES
  ('y_fulfilment_type', 'cart', 270, 'fulfilmentTypeEvaluator', false, '{"type":"object","properties":{"fulfilmentType":{"type":"string","enum":["DELIVERY","PICKUP"]}},"required":["fulfilmentType"]}'::jsonb, TRUE);
