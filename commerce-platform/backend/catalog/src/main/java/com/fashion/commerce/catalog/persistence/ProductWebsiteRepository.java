package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.ProductWebsite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ProductWebsiteRepository extends JpaRepository<ProductWebsite, ProductWebsite.Key> {

    Optional<ProductWebsite> findByProductIdAndWebsiteId(UUID productId, UUID websiteId);

    List<ProductWebsite> findByWebsiteIdAndVisibleTrue(UUID websiteId);
}
