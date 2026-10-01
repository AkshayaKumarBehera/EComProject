package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.PriceRoundingRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PriceRoundingRuleRepository extends JpaRepository<PriceRoundingRule, UUID> {
    List<PriceRoundingRule> findByStatus(String status);
    List<PriceRoundingRule> findAllByOrderByPriorityDesc();
}
