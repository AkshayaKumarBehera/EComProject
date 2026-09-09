package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    Optional<Category> findByCode(String code);

    /**
     * Every category reachable downward from {@code root}, including root itself.
     *
     * <p>Recursive CTE rather than an application-side walk: a category tree is
     * read on every navigation request, and N+1 round-trips per level is exactly
     * the pattern that made the SAP category service slow enough to need a cache.
     *
     * <p>{@code UNION} (not {@code UNION ALL}) is load-bearing. In a DAG the same
     * node is reachable by several paths, so ALL would both duplicate rows and,
     * if a cycle ever slipped through, never terminate.
     */
    @Query(value = """
        WITH RECURSIVE d(id) AS (
            SELECT CAST(:root AS uuid)
          UNION
            SELECT cp.category_id FROM category_parent cp JOIN d ON cp.parent_id = d.id
        )
        SELECT id FROM d
        """, nativeQuery = true)
    Set<UUID> findDescendantIds(@Param("root") UUID root);

    /**
     * The departments: active categories with no parent above them.
     *
     * <p>In display order, so a caller reordering them sees the same sequence
     * the customer does rather than having to sort it themselves.
     */
    @Query(value = """
        SELECT c.code FROM category c
         WHERE c.status = 'ACTIVE'
           AND NOT EXISTS (SELECT 1 FROM category_parent cp WHERE cp.category_id = c.id)
         ORDER BY c.position, c.code
        """, nativeQuery = true)
    List<String> findRootCodes();

    /** The active children directly under a parent, in display order. */
    @Query(value = """
        SELECT c.code FROM category c
          JOIN category_parent cp ON cp.category_id = c.id
         WHERE cp.parent_id = CAST(:parent AS uuid) AND c.status = 'ACTIVE'
         ORDER BY cp.position, c.code
        """, nativeQuery = true)
    List<String> findChildCodes(@Param("parent") UUID parent);

    /**
     * Moves one child within one parent.
     *
     * <p>A native update because {@code category_parent} is mapped as a plain
     * JPA join table: the association carries no entity of its own, so its
     * position column is invisible to the persistence context and cannot be set
     * by assigning to a field.
     */
    @Modifying
    @Query(value = """
        UPDATE category_parent SET position = :position
         WHERE category_id = CAST(:child AS uuid) AND parent_id = CAST(:parent AS uuid)
        """, nativeQuery = true)
    int moveChild(@Param("child") UUID child, @Param("parent") UUID parent,
                  @Param("position") int position);

    /** Every category reachable upward from {@code node}, including node itself. */
    @Query(value = """
        WITH RECURSIVE a(id) AS (
            SELECT CAST(:node AS uuid)
          UNION
            SELECT cp.parent_id FROM category_parent cp JOIN a ON cp.category_id = a.id
        )
        SELECT id FROM a
        """, nativeQuery = true)
    Set<UUID> findAncestorIds(@Param("node") UUID node);

    /**
     * The primary category of a product, for its breadcrumb.
     *
     * <p>Ordered by {@code position} first, because that is the field a
     * merchandiser controls and their choice must win. The tiebreak is the
     * number of parents the category has, ascending — and that is the part worth
     * explaining.
     *
     * <p>A garment sits in a type category with one parent ("Sarees" under
     * Clothing) and often in cross-cutting collections with several ("Festive"
     * hangs under both Women and Men). A breadcrumb has to name one trail, and
     * only the single-parent category has one that is unambiguous. Tie-breaking
     * alphabetically instead put a Banarasi saree under "Men &rsaquo; Collections
     * &rsaquo; Festive Edit", which is both arbitrary and wrong.
     *
     * <p>The code is the final tiebreak so the answer is stable across requests.
     */
    @Query(value = """
        SELECT c.code FROM product_category pc
          JOIN category c ON c.id = pc.category_id
          JOIN product p ON p.id = pc.product_id
         WHERE p.code = :productCode
         ORDER BY pc.position,
                  (SELECT count(*) FROM category_parent cp WHERE cp.category_id = c.id),
                  c.code
         LIMIT 1
        """, nativeQuery = true)
    Optional<String> primaryCategoryCode(@Param("productCode") String productCode);
}
