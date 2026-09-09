package com.fashion.commerce.admin;

import com.fashion.commerce.shared.store.StoreAdminService;
import com.fashion.commerce.shared.store.StoreAdminService.StoreView;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Store writes, audited — the same reason {@link MerchandisingService}
 * exists rather than letting a controller call a module directly: the
 * audit row has to commit in the same transaction as the change it
 * describes. Kept separate from {@code MerchandisingService} because a
 * store is not merchandise; bundling it in there would make that class's
 * name a lie.
 */
@Service
public class StoreOperationsService {

    private final StoreAdminService stores;
    private final StaffAudit audit;

    StoreOperationsService(StoreAdminService stores, StaffAudit audit) {
        this.stores = stores;
        this.audit = audit;
    }

    @Transactional
    public StoreView createStore(String code, String name, String defaultLocale, String defaultCurrency,
                                 String country, String timezone, int returnWindowDays) {
        StoreView created = stores.create(code, name, defaultLocale, defaultCurrency,
            country, timezone, returnWindowDays);
        audit.record("STORE_CREATED", "STORE", code, Map.of("name", name));
        return created;
    }

    @Transactional
    public void updateStore(String code, String name, String country, String timezone,
                            int returnWindowDays) {
        stores.update(code, name, country, timezone, returnWindowDays);
        audit.record("STORE_UPDATED", "STORE", code, Map.of("name", name));
    }

    @Transactional
    public void activateStore(String code) {
        stores.activate(code);
        audit.record("STORE_ACTIVATED", "STORE", code, Map.of());
    }

    @Transactional
    public void deactivateStore(String code) {
        stores.deactivate(code);
        audit.record("STORE_DEACTIVATED", "STORE", code, Map.of());
    }
}
