package com.fashion.commerce.wishlist.persistence;

import com.fashion.commerce.wishlist.domain.WishlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface WishlistEntryRepository extends JpaRepository<WishlistEntry, UUID> {

    /**
     * One entry, but only if it belongs to this customer's own list — joined
     * through the owning wishlist rather than trusted from the id alone, the
     * same ownership-in-the-predicate rule as {@link WishlistRepository}.
     */
    @Query("select e from WishlistEntry e join fetch e.wishlist w where e.id = :entryId and w.customerId = :customerId")
    Optional<WishlistEntry> findByIdAndCustomerId(@Param("entryId") UUID entryId,
                                                  @Param("customerId") UUID customerId);
}
