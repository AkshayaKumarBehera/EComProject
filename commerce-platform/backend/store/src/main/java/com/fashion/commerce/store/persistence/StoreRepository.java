package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface StoreRepository extends JpaRepository<Store, UUID>, JpaSpecificationExecutor<Store> {

    Optional<Store> findByCode(String code);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndCodeNot(String name, String code);

    boolean existsByUrlPathIgnoreCaseAndCodeNot(String urlPath, String code);
}
