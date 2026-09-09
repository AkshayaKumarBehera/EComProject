package com.fashion.commerce.sales.persistence;

import com.fashion.commerce.sales.domain.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {
    Optional<CustomerOrder> findByOrderNumber(String orderNumber);
    Optional<CustomerOrder> findByGuestLookupToken(String guestLookupToken);
}
