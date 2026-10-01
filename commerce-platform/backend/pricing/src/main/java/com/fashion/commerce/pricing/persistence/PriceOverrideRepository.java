package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.PriceOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PriceOverrideRepository extends JpaRepository<PriceOverride, UUID> {

    /**
     * Negotiated prices for these SKUs that could belong to this buyer.
     *
     * <p>Both dimensions are selective here, unlike rules: an override always
     * names exactly one SKU, so the SKU set prunes the scan before the party
     * columns do. This is the query the whole sparse model is designed around —
     * thirty rows for an organization, not fifty thousand.
     */
    @Query("""
        select o from PriceOverride o
        where o.status = 'ACTIVE'
          and o.skuId in :skuIds
          and o.currencyCode = :currency
          and ( o.customerId = :customerId
             or o.organizationId = :organizationId
             or o.contractId = :contractId )
        """)
    List<PriceOverride> findApplicable(@Param("skuIds") Collection<UUID> skuIds,
                                       @Param("customerId") UUID customerId,
                                       @Param("organizationId") UUID organizationId,
                                       @Param("contractId") UUID contractId,
                                       @Param("currency") String currency);

    List<PriceOverride> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    List<PriceOverride> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<PriceOverride> findByContractIdOrderByCreatedAtDesc(UUID contractId);
    List<PriceOverride> findBySkuIdOrderByCreatedAtDesc(UUID skuId);
}
