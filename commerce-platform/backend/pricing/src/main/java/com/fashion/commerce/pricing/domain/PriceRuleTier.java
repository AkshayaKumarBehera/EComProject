package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PriceAdjustmentType;
import com.fashion.commerce.pricing.api.PriceRuleCommand;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A quantity band on a rule.
 *
 * <p>Three rows say "1-49 at 20%, 50-99 at 25%, 100+ at 30%" for an entire
 * category. The model this replaced needed those three bands written against
 * every SKU in the category, so adding a colourway meant re-entering the whole
 * contract's tier structure for it.
 *
 * <p>Bands are inclusive at both ends, because that is how a merchandiser reads
 * and writes them. The database stores the exclusion constraint in half-open
 * form; the translation lives in the migration so both representations are
 * defined in exactly one place each.
 */
@Entity
@Table(name = "price_rule_tier")
public class PriceRuleTier extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "price_rule_id", nullable = false)
    private PriceRule rule;

    @Column(name = "min_quantity", nullable = false) private int minQuantity = 1;
    @Column(name = "max_quantity") private Integer maxQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 30)
    private PriceAdjustmentType adjustmentType;

    @Column(name = "adjustment_value", nullable = false, precision = 19, scale = 6)
    private BigDecimal adjustmentValue;

    @Column(name = "priority", nullable = false) private int priority;
    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to") private Instant validTo;

    protected PriceRuleTier() {}

    static PriceRuleTier of(PriceRule rule, PriceRuleCommand.Tier command) {
        PriceRuleTier tier = new PriceRuleTier();
        tier.rule = rule;
        tier.minQuantity = command.minQuantity();
        tier.maxQuantity = command.maxQuantity();
        tier.adjustmentType = command.adjustmentType();
        tier.adjustmentValue = command.adjustmentValue();
        tier.priority = command.priority();
        tier.validFrom = command.validFrom();
        tier.validTo = command.validTo();
        return tier;
    }

    /**
     * Refuses bands that both cover the same quantity.
     *
     * <p>The database enforces this too, and that is not redundancy worth
     * removing: the constraint is the guarantee, and this is the error message.
     * A merchandiser who overlaps two bands should be told which two, not shown
     * a constraint-violation stack trace.
     */
    static void rejectOverlaps(List<PriceRuleTier> tiers) {
        List<PriceRuleTier> ordered = tiers.stream()
            .sorted(Comparator.comparingInt(PriceRuleTier::getMinQuantity)).toList();
        for (int i = 1; i < ordered.size(); i++) {
            PriceRuleTier previous = ordered.get(i - 1);
            PriceRuleTier current = ordered.get(i);
            if (previous.maxQuantity == null || current.minQuantity <= previous.maxQuantity) {
                throw new IllegalArgumentException(
                    "Quantity bands %s and %s overlap; every quantity must fall in exactly one band"
                        .formatted(previous.describe(), current.describe()));
            }
        }
    }

    private String describe() {
        return minQuantity + "-" + (maxQuantity == null ? "and above" : maxQuantity);
    }

    boolean covers(int quantity, Instant at) {
        return quantity >= minQuantity
            && (maxQuantity == null || quantity <= maxQuantity)
            && (validFrom == null || !at.isBefore(validFrom))
            && (validTo == null || at.isBefore(validTo));
    }

    public int getMinQuantity() { return minQuantity; }
    public Integer getMaxQuantity() { return maxQuantity; }
    public PriceAdjustmentType getAdjustmentType() { return adjustmentType; }
    public BigDecimal getAdjustmentValue() { return adjustmentValue; }
    public int getPriority() { return priority; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public UUID getRuleId() { return rule == null ? null : rule.getId(); }
}
