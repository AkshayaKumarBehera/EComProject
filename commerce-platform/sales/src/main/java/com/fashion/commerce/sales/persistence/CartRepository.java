package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.Cart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface CartRepository extends JpaRepository<Cart, UUID> {
    Optional<Cart> findByGuestToken(String guestToken);
    Optional<Cart> findByCustomerIdAndStoreIdAndStatus(UUID customerId, UUID storeId, String status);
}
