package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    @Query("select c from Customer c where lower(c.email) = lower(:email) and c.customerType = 'REGISTERED'")
    Optional<Customer> findRegisteredByEmail(@Param("email") String email);

    @Query("select c from Customer c where c.phone = :phone and c.customerType = 'REGISTERED'")
    Optional<Customer> findRegisteredByPhone(@Param("phone") String phone);

    /** The back office's own browse — registered shoppers only; a guest checkout's throwaway row has nothing to administer. */
    @Query("select c from Customer c where c.customerType = 'REGISTERED'")
    Page<Customer> findAllRegistered(Pageable pageable);

    @Query("""
        select c from Customer c
         where c.customerType = 'REGISTERED'
           and (lower(c.email) like lower(concat('%', :q, '%')) or c.phone like concat('%', :q, '%'))
        """)
    Page<Customer> search(@Param("q") String q, Pageable pageable);
}
