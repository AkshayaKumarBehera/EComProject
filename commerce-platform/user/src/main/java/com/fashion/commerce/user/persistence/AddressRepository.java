package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.Address;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface AddressRepository extends JpaRepository<Address, UUID> {

    List<Address> findByCustomerIdOrderByCreatedAtAsc(UUID customerId);

    /**
     * Always fetched with the owner in the predicate, never by id alone.
     * Looking up by id and checking ownership afterwards is how one customer
     * ends up reading another's address.
     */
    Optional<Address> findByIdAndCustomerId(UUID id, UUID customerId);
}
