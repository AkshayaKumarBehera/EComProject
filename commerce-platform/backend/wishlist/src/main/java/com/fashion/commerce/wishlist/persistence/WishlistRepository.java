package com.fashion.commerce.wishlist.persistence;

import com.fashion.commerce.wishlist.domain.Wishlist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface WishlistRepository extends JpaRepository<Wishlist, UUID> {

    /**
     * Always fetched by owner. A wishlist id alone would let one customer read
     * another's saved products by guessing — ownership belongs in the predicate,
     * not in a check afterwards.
     */
    Optional<Wishlist> findByCustomerIdAndDefaultListTrue(UUID customerId);

    /** One specific list, ownership-checked the same way. */
    Optional<Wishlist> findByIdAndCustomerId(UUID id, UUID customerId);

    /** Every list a customer has, oldest first — so cards don't reorder themselves as items move. */
    List<Wishlist> findByCustomerIdOrderByCreatedAtAsc(UUID customerId);

    long countByCustomerId(UUID customerId);

    /** Who to promote when the default list is deleted. */
    Optional<Wishlist> findFirstByCustomerIdOrderByCreatedAtAsc(UUID customerId);
}
