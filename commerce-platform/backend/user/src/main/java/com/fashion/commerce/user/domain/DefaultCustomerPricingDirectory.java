package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.CustomerPricingDirectory;
import com.fashion.commerce.user.api.CustomerPricingIdentity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultCustomerPricingDirectory implements CustomerPricingDirectory {

    private final JdbcTemplate jdbc;

    DefaultCustomerPricingDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public CustomerPricingIdentity identityFor(UUID customerId) {
        if (customerId == null) return CustomerPricingIdentity.anonymous();

        List<UUID> organizations = jdbc.query(
            "SELECT organization_id FROM customer WHERE id = ?",
            (rs, n) -> rs.getObject(1, UUID.class), customerId);
        UUID organizationId = organizations.isEmpty() ? null : organizations.get(0);

        Set<UUID> segments = new LinkedHashSet<>(jdbc.query(
            "SELECT segment_id FROM customer_segment_member WHERE customer_id = ?",
            (rs, n) -> rs.getObject(1, UUID.class), customerId));

        return new CustomerPricingIdentity(customerId, organizationId,
            ancestorsOf(organizationId), segments);
    }

    /**
     * Every organization above this one.
     *
     * <p>Walked with a recursive query rather than parsed out of the
     * materialized {@code path}: the path is a string built for display and
     * ordering, and deriving identity from it would break the first time a code
     * contained a separator. UNION rather than UNION ALL so a cycle introduced
     * by bad data terminates instead of running forever.
     */
    private Set<UUID> ancestorsOf(UUID organizationId) {
        if (organizationId == null) return Set.of();
        return new LinkedHashSet<>(jdbc.query("""
            WITH RECURSIVE ancestor(id) AS (
                SELECT parent_id FROM organization WHERE id = ? AND parent_id IS NOT NULL
                UNION
                SELECT o.parent_id FROM organization o
                  JOIN ancestor a ON a.id = o.id
                 WHERE o.parent_id IS NOT NULL
            )
            SELECT id FROM ancestor
            """, (rs, n) -> rs.getObject(1, UUID.class), organizationId));
    }
}
