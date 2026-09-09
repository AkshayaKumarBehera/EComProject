package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreAdminService;
import com.fashion.commerce.store.persistence.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
class DefaultStoreAdminService implements StoreAdminService {

    private final StoreRepository stores;

    DefaultStoreAdminService(StoreRepository stores) { this.stores = stores; }

    @Override
    @Transactional(readOnly = true)
    public List<StoreView> listAll() {
        return stores.findAll().stream()
            .sorted(Comparator.comparing(Store::getCode))
            .map(this::toView)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoreView> find(String code) {
        return stores.findByCode(code).map(this::toView);
    }

    @Override
    @Transactional
    public StoreView create(String code, String name, String defaultLocale, String defaultCurrency,
                            String country, String timezone, int returnWindowDays) {
        stores.findByCode(code).ifPresent(s -> {
            throw BusinessException.conflict("store.exists", "Store " + code + " already exists");
        });
        Store store = new Store(code, name, defaultLocale, defaultCurrency);
        store.setCountry(country);
        store.setTimezone(timezone);
        store.setReturnWindowDays(returnWindowDays);
        return toView(stores.save(store));
    }

    @Override
    @Transactional
    public void update(String code, String name, String country, String timezone, int returnWindowDays,
                       long expectedVersion) {
        Store store = require(code);
        if (store.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("store.conflict",
                "This store was changed by someone else — reload and reapply your changes");
        }
        store.rename(name);
        store.setCountry(country);
        store.setTimezone(timezone);
        store.setReturnWindowDays(returnWindowDays);
    }

    @Override
    @Transactional
    public void activate(String code) {
        require(code).activate();
    }

    @Override
    @Transactional
    public void deactivate(String code) {
        require(code).deactivate();
    }

    private Store require(String code) {
        return stores.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Store", code));
    }

    private StoreView toView(Store s) {
        return new StoreView(s.getId(), s.getCode(), s.getName(), s.getDefaultLocale(),
            s.getDefaultCurrency(), s.getCountry(), s.getTimezone(), s.getReturnWindowDays(), s.isActive(),
            s.getRowVersion());
    }
}
