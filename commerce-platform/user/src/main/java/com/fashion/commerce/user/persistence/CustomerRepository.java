package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    @Query("select c from Customer c where lower(c.email) = lower(:email) and c.customerType = 'REGISTERED'")
    Optional<Customer> findRegisteredByEmail(@Param("email") String email);

    @Query("select c from Customer c where c.phone = :phone and c.customerType = 'REGISTERED'")
    Optional<Customer> findRegisteredByPhone(@Param("phone") String phone);
}
