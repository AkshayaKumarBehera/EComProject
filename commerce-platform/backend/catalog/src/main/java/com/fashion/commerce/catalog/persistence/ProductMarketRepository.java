package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductMarket;
import com.fashion.commerce.catalog.domain.ProductMarketId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProductMarketRepository extends JpaRepository<ProductMarket, ProductMarketId> {

    /**
     * Which of these products are withdrawn in this market.
     *
     * <p>Returns the withdrawn ones rather than the available ones: withdrawals
     * are the exception, so the result set stays small however large the
     * catalogue grows.
     */
    @Query("""
        select pm.id.productId from ProductMarket pm
         where pm.id.marketId = :marketId
           and pm.id.productId in :productIds
           and pm.available = false
        """)
    List<UUID> withdrawnIn(@Param("marketId") UUID marketId,
                           @Param("productIds") Collection<UUID> productIds);

    List<ProductMarket> findByIdMarketId(UUID marketId);
}
