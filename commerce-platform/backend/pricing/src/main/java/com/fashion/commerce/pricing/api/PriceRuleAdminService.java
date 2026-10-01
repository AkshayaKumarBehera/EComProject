package com.fashion.commerce.pricing.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Writes to the reusable rule model. Every mutation is version-checked. */
public interface PriceRuleAdminService {
    UUID create(PriceRuleCommand command, String actor);
    RuleView update(UUID id, long expectedVersion, PriceRuleCommand command, String actor);
    RuleView changeStatus(UUID id, long expectedVersion, String status, String actor);
    RuleView get(UUID id);
    List<RuleView> list();
    List<RuleView> forScope(RuleScopeType scopeType, UUID scopeId);

    record TierView(UUID id, int minQuantity, Integer maxQuantity,
                    PriceAdjustmentType adjustmentType, java.math.BigDecimal adjustmentValue,
                    int priority, Instant validFrom, Instant validTo) {}

    record RuleView(UUID id, String code, String name, String description,
                    RuleScopeType scopeType, UUID scopeId,
                    RuleTargetType targetType, UUID targetId,
                    PriceAdjustmentType adjustmentType, java.math.BigDecimal adjustmentValue,
                    String currencyCode, UUID marketId, UUID websiteMarketId, UUID storeId,
                    int priority, StackingPolicy stackingPolicy, String stackingGroup,
                    PromotionPolicy promotionPolicy, Instant validFrom, Instant validTo,
                    String status, List<TierView> tiers, long version) {}
}
