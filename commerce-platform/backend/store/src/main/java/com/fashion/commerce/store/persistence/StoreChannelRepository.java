package com.fashion.commerce.store.persistence;

import com.fashion.commerce.store.domain.StoreChannel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StoreChannelRepository extends JpaRepository<StoreChannel, UUID> {

    List<StoreChannel> findByStoreIdOrderByCode(UUID storeId);

    List<StoreChannel> findByStoreIdAndPrimaryTrue(UUID storeId);

    boolean existsByStoreIdAndCode(UUID storeId, String code);
}
