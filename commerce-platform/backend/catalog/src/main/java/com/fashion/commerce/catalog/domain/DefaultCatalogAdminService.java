package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.CatalogAdminService;
import com.fashion.commerce.catalog.persistence.CatalogRepository;
import com.fashion.commerce.catalog.persistence.CategoryRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class DefaultCatalogAdminService implements CatalogAdminService {

    private final CatalogRepository catalogs;
    private final CategoryRepository categories;
    private final JdbcTemplate jdbc;

    DefaultCatalogAdminService(CatalogRepository catalogs, CategoryRepository categories,
                               JdbcTemplate jdbc) {
        this.catalogs = catalogs;
        this.categories = categories;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public UUID create(String code, String name) {
        catalogs.findByCode(code).ifPresent(c -> {
            throw BusinessException.conflict("catalog.exists", "Catalog " + code + " already exists");
        });
        return catalogs.save(new Catalog(code, name)).getId();
    }

    @Override
    @Transactional
    public void rename(String code, String name) {
        require(code).rename(name);
    }

    @Override
    @Transactional
    public void archive(String code) {
        Catalog catalog = require(code);

        if (catalog.isDefaultCatalog()) {
            throw BusinessException.unprocessable("catalog.archive_default",
                "The default catalog cannot be archived — every category created without a "
                + "catalog named would have nowhere to go. Make another catalog the default first.");
        }

        Integer stores = jdbc.queryForObject(
            "SELECT count(*) FROM store_catalog WHERE catalog_id = ?", Integer.class,
            catalog.getId());
        if (stores != null && stores > 0) {
            // Silently taking merchandise off a live storefront is the kind of
            // change nobody sees until a shopper does.
            throw BusinessException.unprocessable("catalog.archive_in_use",
                stores + " store(s) still carry this catalog. Remove it from them first.");
        }

        jdbc.update("UPDATE catalog SET status = 'ARCHIVED', updated_at = now() WHERE id = ?",
            catalog.getId());
    }

    @Override
    @Transactional
    public void setDefault(String code) {
        Catalog catalog = require(code);
        if ("ARCHIVED".equals(catalog.getStatus())) {
            throw BusinessException.unprocessable("catalog.default_archived",
                "An archived catalog cannot be the default.");
        }
        // Two statements, not one. A partial unique index allows a single
        // default, and an UPDATE that set one while another still held it would
        // trip over itself.
        jdbc.update("UPDATE catalog SET is_default = false WHERE is_default");
        jdbc.update("UPDATE catalog SET is_default = true, updated_at = now() WHERE id = ?",
            catalog.getId());
    }

    @Override
    @Transactional
    public void assignToStore(String catalogCode, String storeCode) {
        UUID catalogId = require(catalogCode).getId();
        UUID storeId = storeId(storeCode);

        Integer existing = jdbc.queryForObject(
            "SELECT count(*) FROM store_catalog WHERE store_id = ? AND catalog_id = ?",
            Integer.class, storeId, catalogId);
        if (existing != null && existing > 0) {
            throw BusinessException.conflict("catalog.already_assigned",
                storeCode + " already carries " + catalogCode);
        }

        jdbc.update("""
            INSERT INTO store_catalog (store_id, catalog_id, position)
            SELECT ?, ?, COALESCE(MAX(position) + 1, 0) FROM store_catalog WHERE store_id = ?
            """, storeId, catalogId, storeId);
    }

    @Override
    @Transactional
    public void removeFromStore(String catalogCode, String storeCode) {
        UUID catalogId = require(catalogCode).getId();
        UUID storeId = storeId(storeCode);

        int removed = jdbc.update(
            "DELETE FROM store_catalog WHERE store_id = ? AND catalog_id = ?", storeId, catalogId);
        if (removed == 0) {
            throw BusinessException.notFound("catalog.not_assigned",
                storeCode + " does not carry " + catalogCode);
        }
    }

    @Override
    @Transactional
    public void moveCategory(String categoryCode, String catalogCode) {
        Category category = categories.findByCode(categoryCode).orElseThrow(() ->
            BusinessException.notFound("category.not_found", "No category " + categoryCode));
        Catalog target = require(catalogCode);

        if ("ARCHIVED".equals(target.getStatus())) {
            throw BusinessException.unprocessable("catalog.move_to_archived",
                "Cannot move a category into an archived catalog.");
        }
        category.moveToCatalog(target);
    }

    private Catalog require(String code) {
        return catalogs.findByCode(code).orElseThrow(() ->
            BusinessException.notFound("catalog.not_found", "No catalog " + code));
    }

    private UUID storeId(String storeCode) {
        try {
            return jdbc.queryForObject("SELECT id FROM store WHERE code = ?", UUID.class, storeCode);
        } catch (org.springframework.dao.EmptyResultDataAccessException missing) {
            throw BusinessException.notFound("store.not_found", "No store " + storeCode);
        }
    }
}
