package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.Website;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WebsiteRepository extends JpaRepository<Website, UUID> {

    Optional<Website> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByDomain(String domain);

    Page<Website> findByStoreId(UUID storeId, Pageable pageable);

    long countByStoreId(UUID storeId);

    long countByStoreIdAndStatus(UUID storeId, com.fashion.commerce.store.api.WebsiteStatus status);
}
