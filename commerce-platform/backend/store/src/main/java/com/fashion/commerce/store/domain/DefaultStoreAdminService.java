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
    public StoreView updateTaxConfiguration(String code, TaxConfiguration config, long expectedVersion) {
        Store store = require(code);
        checkVersion(store, expectedVersion);
        store.setNetPricing(config.netPricing());
        store.setExternalTaxEnabled(config.externalTaxEnabled());
        store.setTaxEstimationEnabled(config.taxEstimationEnabled());
        return toView(store);
    }

    @Override
    @Transactional
    public StoreView updateConfiguration(String code, CheckoutConfiguration config, long expectedVersion) {
        Store store = require(code);
        checkVersion(store, expectedVersion);
        store.setOrderProcessCode(config.orderProcessCode());
        store.setReturnProcessCode(config.returnProcessCode());
        store.setCodEnabled(config.codEnabled());
        store.setCodSurcharge(config.codSurcharge());
        store.setCodMaxOrderValue(config.codMaxOrderValue());
        store.setCustomerAllowedToIgnoreSuggestions(config.customerAllowedToIgnoreSuggestions());
        store.setCaptchaCheckEnabled(config.captchaCheckEnabled());
        store.setExpressCheckoutEnabled(config.expressCheckoutEnabled());
        store.setCheckoutFlowGroup(config.checkoutFlowGroup());
        store.setPickupInStoreMode(config.pickupInStoreMode());
        store.setRequestedRetrievalDateEnabled(config.requestedRetrievalDateEnabled());
        return toView(store);
    }

    private void checkVersion(Store store, long expectedVersion) {
        if (store.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("store.conflict",
                "This store was changed by someone else — reload and reapply your changes");
        }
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
        TaxConfiguration tax = new TaxConfiguration(s.isNetPricing(), s.isExternalTaxEnabled(),
            s.isTaxEstimationEnabled());
        CheckoutConfiguration configuration = new CheckoutConfiguration(s.getOrderProcessCode(),
            s.getReturnProcessCode(), s.isCodEnabled(), s.getCodSurcharge(), s.getCodMaxOrderValue(),
            s.isCustomerAllowedToIgnoreSuggestions(), s.isCaptchaCheckEnabled(), s.isExpressCheckoutEnabled(),
            s.getCheckoutFlowGroup(), s.getPickupInStoreMode(), s.isRequestedRetrievalDateEnabled());
        return new StoreView(s.getId(), s.getCode(), s.getName(), s.getDefaultLocale(),
            s.getDefaultCurrency(), s.getCountry(), s.getTimezone(), s.getReturnWindowDays(), s.isActive(),
            tax, configuration, s.getRowVersion());
    }
}
