package com.fashion.commerce.admin;

import com.fashion.commerce.catalog.api.CatalogAdminService;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Catalog-structure writes, with the audit row in the same transaction.
 *
 * <p>The same reasoning as {@link MerchandisingService}: {@link StaffAudit}
 * joins its caller's transaction on purpose, and a controller is not
 * transactional, so the boundary has to be here. An audit row saying a catalog
 * was archived, written beside a rollback that left it active, asserts something
 * that did not happen.
 *
 * <p>These are worth auditing in particular. Taking a catalog off a store
 * removes merchandise from a live storefront, and moving a category between
 * catalogs changes what every storefront carrying either one sells — neither
 * leaves a trace anywhere else.
 */
@Service
public class CatalogOperationsService {

    private final CatalogAdminService catalogs;
    private final StaffAudit audit;

    CatalogOperationsService(CatalogAdminService catalogs, StaffAudit audit) {
        this.catalogs = catalogs;
        this.audit = audit;
    }

    @Transactional
    public UUID create(String code, String name) {
        UUID id = catalogs.create(code, name);
        audit.record("CATALOG_CREATED", "CATALOG", code, Map.of("name", name));
        return id;
    }

    @Transactional
    public void rename(String code, String name) {
        catalogs.rename(code, name);
        audit.record("CATALOG_RENAMED", "CATALOG", code, Map.of("name", name));
    }

    @Transactional
    public void archive(String code) {
        catalogs.archive(code);
        audit.record("CATALOG_ARCHIVED", "CATALOG", code, Map.of());
    }

    @Transactional
    public void setDefault(String code) {
        catalogs.setDefault(code);
        audit.record("CATALOG_MADE_DEFAULT", "CATALOG", code, Map.of());
    }

    @Transactional
    public void assignToStore(String catalogCode, String storeCode) {
        catalogs.assignToStore(catalogCode, storeCode);
        audit.record("CATALOG_ASSIGNED_TO_STORE", "CATALOG", catalogCode,
            Map.of("store", storeCode));
    }

    @Transactional
    public void removeFromStore(String catalogCode, String storeCode) {
        catalogs.removeFromStore(catalogCode, storeCode);
        audit.record("CATALOG_REMOVED_FROM_STORE", "CATALOG", catalogCode,
            Map.of("store", storeCode));
    }

    @Transactional
    public void moveCategory(String categoryCode, String catalogCode) {
        catalogs.moveCategory(categoryCode, catalogCode);
        // Recorded against the category: it is the thing that moved, and "which
        // catalog was this in before" is the question asked afterwards.
        audit.record("CATEGORY_MOVED_CATALOG", "CATEGORY", categoryCode,
            Map.of("catalog", catalogCode));
    }
}
