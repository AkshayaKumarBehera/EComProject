package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteDomain;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteDomainRepository extends JpaRepository<WebsiteDomain, UUID> {

    List<WebsiteDomain> findByWebsiteIdOrderByCreatedAtAsc(UUID websiteId);

    Optional<WebsiteDomain> findByWebsiteIdAndPrimaryTrue(UUID websiteId);

    boolean existsByDomain(String domain);

    long countByWebsiteId(UUID websiteId);
}
