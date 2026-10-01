package com.fashion.commerce.pricing.persistence;

import com.fashion.commerce.pricing.domain.FxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface FxRateRepository extends JpaRepository<FxRate, UUID> {
    List<FxRate> findAllByOrderByCreatedAtDesc();
    @Query("""
        select r from FxRate r
         where r.baseCurrency = :base and r.targetCurrency = :target
           and r.status = 'ACTIVE' and r.validFrom <= :at
           and (r.validTo is null or r.validTo > :at)
         order by r.rateTimestamp desc, r.createdAt desc
        """)
    List<FxRate> applicable(@Param("base") String base, @Param("target") String target,
                            @Param("at") Instant at);
}
