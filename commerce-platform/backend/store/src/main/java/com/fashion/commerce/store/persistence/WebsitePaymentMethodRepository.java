package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsitePaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsitePaymentMethodRepository extends JpaRepository<WebsitePaymentMethod, UUID> {

    List<WebsitePaymentMethod> findByWebsiteIdOrderByDisplayOrder(UUID websiteId);

    boolean existsByWebsiteIdAndMerchantAccountId(UUID websiteId, UUID merchantAccountId);

    Optional<WebsitePaymentMethod> findByWebsiteIdAndPrimaryTrue(UUID websiteId);
}
