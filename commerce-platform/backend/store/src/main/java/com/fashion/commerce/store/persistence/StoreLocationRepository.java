package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.StoreLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StoreLocationRepository extends JpaRepository<StoreLocation, UUID> {

    List<StoreLocation> findByStoreIdOrderByCode(UUID storeId);

    List<StoreLocation> findByStoreIdAndPrimaryTrue(UUID storeId);

    List<StoreLocation> findByActiveTrueAndCountry(String country);

    List<StoreLocation> findByActiveTrue();
}
