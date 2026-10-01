package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.ProductPricingTargets;
import com.fashion.commerce.catalog.api.ProductTargetingDirectory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultProductTargetingDirectory implements ProductTargetingDirectory {

    private final NamedParameterJdbcTemplate jdbc;

    DefaultProductTargetingDirectory(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ProductPricingTargets> targetsFor(Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) return Map.of();
        Set<UUID> ids = new LinkedHashSet<>(productIds);
        ids.remove(null);
        if (ids.isEmpty()) return Map.of();
        MapSqlParameterSource parameters = new MapSqlParameterSource("ids", ids);

        Map<UUID, UUID> brands = new HashMap<>();
        Set<UUID> known = new LinkedHashSet<>();
        jdbc.query("SELECT id, brand_id FROM product WHERE id IN (:ids)", parameters, rs -> {
            UUID id = rs.getObject(1, UUID.class);
            known.add(id);
            UUID brandId = rs.getObject(2, UUID.class);
            if (brandId != null) brands.put(id, brandId);
        });
        if (known.isEmpty()) return Map.of();

        // Direct categories plus every ancestor, in one walk. The recursion runs
        // in the database because the alternative is fetching category_parent
        // whole and walking it per product, which is the same work done worse.
        // UNION rather than UNION ALL terminates the walk on a cyclic or
        // diamond-shaped graph — both of which this DAG permits.
        Map<UUID, Set<UUID>> categories = collect("""
            WITH RECURSIVE reachable(product_id, category_id) AS (
                SELECT pc.product_id, pc.category_id
                  FROM product_category pc
                 WHERE pc.product_id IN (:ids)
                UNION
                SELECT r.product_id, cp.parent_id
                  FROM reachable r
                  JOIN category_parent cp ON cp.category_id = r.category_id
            )
            SELECT product_id, category_id FROM reachable
            """, parameters);

        Map<UUID, Set<UUID>> collections = collect(
            "SELECT product_id, collection_id FROM product_collection WHERE product_id IN (:ids)",
            parameters);

        // product.price_group_id remains the primary group and product_price_group
        // carries the rest; V60 seeds the former into the latter, so reading the
        // join table alone would still be right. Both are read because an import
        // that writes only the column must not silently lose its group.
        Map<UUID, Set<UUID>> priceGroups = collect("""
            SELECT product_id, price_group_id FROM product_price_group WHERE product_id IN (:ids)
            UNION
            SELECT id, price_group_id FROM product
             WHERE id IN (:ids) AND price_group_id IS NOT NULL
            """, parameters);

        Map<UUID, ProductPricingTargets> targets = new LinkedHashMap<>();
        for (UUID id : known) {
            targets.put(id, new ProductPricingTargets(id, brands.get(id),
                categories.getOrDefault(id, Set.of()),
                collections.getOrDefault(id, Set.of()),
                priceGroups.getOrDefault(id, Set.of())));
        }
        return Map.copyOf(targets);
    }

    private Map<UUID, Set<UUID>> collect(String sql, MapSqlParameterSource parameters) {
        Map<UUID, Set<UUID>> byProduct = new HashMap<>();
        jdbc.query(sql, parameters, rs -> {
            UUID productId = rs.getObject(1, UUID.class);
            UUID value = rs.getObject(2, UUID.class);
            if (value != null) {
                byProduct.computeIfAbsent(productId, key -> new LinkedHashSet<>()).add(value);
            }
        });
        return byProduct;
    }
}
