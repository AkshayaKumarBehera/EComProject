package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.WebsiteDeliveryMethod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebsiteDeliveryMethodRepository extends JpaRepository<WebsiteDeliveryMethod, UUID> {

    List<WebsiteDeliveryMethod> findByWebsiteIdOrderByDisplayOrder(UUID websiteId);

    boolean existsByWebsiteIdAndDeliveryModeId(UUID websiteId, UUID deliveryModeId);

    Optional<WebsiteDeliveryMethod> findByWebsiteIdAndPrimaryTrue(UUID websiteId);
}
