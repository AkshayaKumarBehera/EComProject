package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.PriceRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriceRuleRepository extends JpaRepository<PriceRule, UUID> {

    Optional<PriceRule> findByCode(String code);

    /**
     * Every ACTIVE rule that could name this request's buyer.
     *
     * <p>Narrowed by scope, not by product. Scope is the selective dimension —
     * a request names at most one customer, one organization, one contract and a
     * handful of groups — whereas the product dimension needs the catalogue
     * targeting sets to evaluate and cannot be pushed into this query without
     * joining the whole of the catalogue to it.
     *
     * <p>The id collections are never empty: the caller substitutes a sentinel
     * that no generated UUID can equal, because an empty IN list is a syntax
     * error in the SQL this compiles to.
     */
    @Query("""
        select distinct r from PriceRule r left join fetch r.tiers
        where r.status = 'ACTIVE'
          and ( r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.GLOBAL
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.MARKET
                  and r.scopeId = :marketId)
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.CUSTOMER
                  and r.scopeId = :customerId)
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.ORGANIZATION
                  and r.scopeId = :organizationId)
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.CONTRACT
                  and r.scopeId = :contractId)
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.CUSTOMER_GROUP
                  and r.scopeId in :customerGroupIds)
             or (r.scopeType = com.fashion.commerce.pricing.api.RuleScopeType.ORGANIZATION_GROUP
                  and r.scopeId in :organizationGroupIds) )
          and (r.currencyCode is null or r.currencyCode = :currency)
          and (r.marketId is null or r.marketId = :marketId)
          and (r.storeId is null or r.storeId = :storeId)
        """)
    List<PriceRule> findApplicable(@Param("customerId") UUID customerId,
                                   @Param("organizationId") UUID organizationId,
                                   @Param("contractId") UUID contractId,
                                   @Param("customerGroupIds") Collection<UUID> customerGroupIds,
                                   @Param("organizationGroupIds") Collection<UUID> organizationGroupIds,
                                   @Param("marketId") UUID marketId,
                                   @Param("storeId") UUID storeId,
                                   @Param("currency") String currency);

    List<PriceRule> findByScopeTypeAndScopeIdOrderByCreatedAtDesc(
        com.fashion.commerce.pricing.api.RuleScopeType scopeType, UUID scopeId);

    List<PriceRule> findAllByOrderByCreatedAtDesc();
}
