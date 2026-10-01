package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.CategoryNavigationService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultCategoryNavigationService implements CategoryNavigationService {

    private static final String FALLBACK_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;
    private final com.fashion.commerce.catalog.persistence.CatalogListingRepository listings;

    DefaultCategoryNavigationService(JdbcTemplate jdbc,
            com.fashion.commerce.catalog.persistence.CatalogListingRepository listings) {
        this.jdbc = jdbc;
        this.listings = listings;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NavigationStanding> standingFor(UUID storeId, String locale) {
        return listings.navigationStanding(storeId,
                locale == null ? FALLBACK_LOCALE : locale, FALLBACK_LOCALE).stream()
            .map(row -> new NavigationStanding(row.id(), row.code(), row.name(),
                row.visible(), row.decision()))
            .toList();
    }

    @Override
    @Transactional
    public void show(String categoryCode, UUID storeId, String actor) {
        set(categoryCode, storeId, true, actor);
    }

    @Override
    @Transactional
    public void hide(String categoryCode, UUID storeId, String actor) {
        set(categoryCode, storeId, false, actor);
    }

    private void set(String categoryCode, UUID storeId, boolean visible, String actor) {
        jdbc.update("""
            INSERT INTO category_store (category_id, store_id, visible, updated_by)
            SELECT id, ?, ?, ? FROM category WHERE code = ?
            ON CONFLICT (category_id, store_id)
            DO UPDATE SET visible = EXCLUDED.visible, updated_by = EXCLUDED.updated_by,
                          updated_at = now()
            """, storeId, visible, actor, require(categoryCode));
    }

    @Override
    @Transactional
    public void derive(String categoryCode, UUID storeId) {
        jdbc.update("""
            DELETE FROM category_store
             WHERE store_id = ?
               AND category_id = (SELECT id FROM category WHERE code = ?)
            """, storeId, require(categoryCode));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NavigationOverride> overridesFor(UUID storeId) {
        return jdbc.query("""
            SELECT c.id, c.code, cs.visible, cs.updated_by
              FROM category_store cs
              JOIN category c ON c.id = cs.category_id
             WHERE cs.store_id = ?
             ORDER BY c.code
            """,
            (rs, n) -> new NavigationOverride(rs.getObject(1, UUID.class), rs.getString(2),
                rs.getBoolean(3), rs.getString(4)), storeId);
    }

    /** Fails loudly rather than writing a decision about a category nobody has. */
    private String require(String categoryCode) {
        Integer found = jdbc.queryForObject(
            "SELECT count(*) FROM category WHERE code = ?", Integer.class, categoryCode);
        if (found == null || found == 0) {
            throw BusinessException.notFound("Category", categoryCode);
        }
        return categoryCode;
    }
}
