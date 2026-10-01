package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PriceRoundingAdminService;
import com.fashion.commerce.pricing.persistence.PriceRoundingRuleRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultPriceRoundingAdminService implements PriceRoundingAdminService {
    private final PriceRoundingRuleRepository rules;

    DefaultPriceRoundingAdminService(PriceRoundingRuleRepository rules) { this.rules = rules; }

    @Override @Transactional
    public RuleView create(RuleCommand command) {
        return view(rules.save(PriceRoundingRule.create(command.code(), command.currency(),
            command.marketId(), command.strategy(), command.roundingMode(), command.decimalPlaces(),
            command.endingValue(), command.priority())));
    }

    @Override @Transactional
    public RuleView changeStatus(UUID id, long expectedVersion, String status) {
        PriceRoundingRule rule = require(id);
        if (rule.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("rounding.concurrent_update",
                "The rounding rule was changed by another user; reload it before saving");
        }
        rule.changeStatus(status);
        rules.flush();
        return view(rule);
    }

    @Override @Transactional(readOnly = true)
    public List<RuleView> list() { return rules.findAllByOrderByPriorityDesc().stream().map(this::view).toList(); }

    private PriceRoundingRule require(UUID id) {
        return rules.findById(id).orElseThrow(() -> BusinessException.notFound("PriceRoundingRule", id));
    }

    private RuleView view(PriceRoundingRule rule) {
        return new RuleView(rule.getId(), rule.code(), rule.getCurrency(), rule.getMarketId(),
            rule.strategy(), rule.mode().name(), rule.decimalPlaces(), rule.endingValue(),
            rule.priority(), rule.getStatus(), rule.getRowVersion());
    }
}
