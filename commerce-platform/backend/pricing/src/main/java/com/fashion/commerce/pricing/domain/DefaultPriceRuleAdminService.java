package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.persistence.PriceRuleRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultPriceRuleAdminService implements PriceRuleAdminService {

    private final PriceRuleRepository rules;

    DefaultPriceRuleAdminService(PriceRuleRepository rules) { this.rules = rules; }

    @Override @Transactional
    public UUID create(PriceRuleCommand command, String actor) {
        rules.findByCode(command.code() == null ? "" : command.code().trim().toUpperCase())
            .ifPresent(existing -> {
                throw BusinessException.conflict("price_rule.duplicate_code",
                    "A rule with code " + existing.getCode() + " already exists");
            });
        return rules.save(PriceRule.create(validated(command), actor)).getId();
    }

    @Override @Transactional
    public RuleView update(UUID id, long expectedVersion, PriceRuleCommand command, String actor) {
        PriceRule rule = require(id);
        requireVersion(rule, expectedVersion);
        rule.revise(validated(command), actor);
        return view(rules.save(rule));
    }

    @Override @Transactional
    public RuleView changeStatus(UUID id, long expectedVersion, String status, String actor) {
        PriceRule rule = require(id);
        requireVersion(rule, expectedVersion);
        rule.changeStatus(status, actor);
        return view(rules.save(rule));
    }

    @Override @Transactional(readOnly = true)
    public RuleView get(UUID id) { return view(require(id)); }

    @Override @Transactional(readOnly = true)
    public List<RuleView> list() {
        return rules.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    @Override @Transactional(readOnly = true)
    public List<RuleView> forScope(RuleScopeType scopeType, UUID scopeId) {
        return rules.findByScopeTypeAndScopeIdOrderByCreatedAtDesc(scopeType, scopeId)
            .stream().map(this::view).toList();
    }

    /**
     * Translates the domain's own complaints into the platform's 422.
     *
     * <p>The rules live on the command so an import and a screen are held to the
     * same standard; this is only about which status code a human sees.
     */
    private static PriceRuleCommand validated(PriceRuleCommand command) {
        try {
            command.validate();
            return command;
        } catch (IllegalArgumentException invalid) {
            throw BusinessException.unprocessable("price_rule.invalid", invalid.getMessage());
        }
    }

    private PriceRule require(UUID id) {
        return rules.findById(id).orElseThrow(() -> BusinessException.notFound("PriceRule", id));
    }

    private static void requireVersion(PriceRule rule, long expectedVersion) {
        if (rule.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("price_rule.concurrent_update",
                "This rule was changed by someone else — reload and reapply your changes");
        }
    }

    private RuleView view(PriceRule rule) {
        List<TierView> tiers = rule.getTiers().stream()
            .sorted(java.util.Comparator.comparingInt(PriceRuleTier::getMinQuantity))
            .map(tier -> new TierView(tier.getId(), tier.getMinQuantity(), tier.getMaxQuantity(),
                tier.getAdjustmentType(), tier.getAdjustmentValue(), tier.getPriority(),
                tier.getValidFrom(), tier.getValidTo()))
            .toList();
        return new RuleView(rule.getId(), rule.getCode(), rule.getName(), rule.getDescription(),
            rule.getScopeType(), rule.getScopeId(), rule.getTargetType(), rule.getTargetId(),
            rule.getAdjustmentType(), rule.getAdjustmentValue(), rule.getCurrencyCode(),
            rule.getMarketId(), rule.getWebsiteMarketId(), rule.getStoreId(), rule.getPriority(),
            rule.getStackingPolicy(), rule.getStackingGroup(), rule.getPromotionPolicy(),
            rule.getValidFrom(), rule.getValidTo(), rule.getStatus(), tiers, rule.getRowVersion());
    }
}
