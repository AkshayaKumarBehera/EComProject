package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreAdminService;
import com.fashion.commerce.store.api.StoreStatus;
import com.fashion.commerce.store.persistence.StoreRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultStoreAdminService implements StoreAdminService {

    private final StoreRepository stores;
    private final WebsiteRepository websites;
    private final JdbcTemplate jdbc;

    DefaultStoreAdminService(StoreRepository stores, WebsiteRepository websites, JdbcTemplate jdbc) {
        this.stores = stores;
        this.websites = websites;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public StorePage search(String query, StoreStatus status, String country,
                            int page, int size, String sort, String direction) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        String sortField = switch (sort == null ? "updatedAt" : sort) {
            case "code" -> "code";
            case "name" -> "name";
            case "country" -> "country";
            case "status" -> "status";
            default -> "updatedAt";
        };
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Specification<Store> spec = Specification.where(null);
        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase() + "%";
            spec = spec.and((root, ignored, cb) -> cb.or(
                cb.like(cb.lower(root.get("name")), like), cb.like(cb.lower(root.get("code")), like)));
        }
        if (status != null) spec = spec.and((root, ignored, cb) -> cb.equal(root.get("status"), status));
        if (country != null && !country.isBlank()) {
            String normalizedCountry = country.trim().toUpperCase();
            spec = spec.and((root, ignored, cb) -> cb.equal(root.get("country"), normalizedCountry));
        }
        var result = stores.findAll(spec, PageRequest.of(Math.max(page, 0), safeSize, Sort.by(dir, sortField)));
        return new StorePage(result.getContent().stream().map(this::toView).toList(),
            new PageMetadata(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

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
    @EvictsCommerceConfiguration
    public StoreView create(String code, String name, String defaultLocale, String defaultCurrency,
                            String country, String timezone, int returnWindowDays) {
        if (stores.existsByCodeIgnoreCase(code)) {
            throw BusinessException.conflict("store.exists", "Store " + code + " already exists");
        }
        if (stores.existsByNameIgnoreCase(name)) {
            throw BusinessException.conflict("store.name_exists", "A store named " + name + " already exists");
        }
        Store store = new Store(code.trim().toUpperCase(), name.trim(), defaultLocale.trim(),
            defaultCurrency.trim().toUpperCase());
        store.setCountry(country.trim().toUpperCase());
        store.setTimezone(timezone);
        store.setReturnWindowDays(returnWindowDays);
        Store saved = stores.saveAndFlush(store);
        jdbc.update("INSERT INTO store_locale (store_id, locale) VALUES (?, ?)",
            saved.getId(), saved.getDefaultLocale());
        jdbc.update("INSERT INTO store_currency (store_id, currency) VALUES (?, ?)",
            saved.getId(), saved.getDefaultCurrency());
        return toView(saved);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void update(String code, String name, String country, String timezone, int returnWindowDays,
                       String themeCode, String urlPath, long expectedVersion) {
        Store store = require(code);
        if (store.getRowVersion() != expectedVersion) {
            throw BusinessException.conflict("store.conflict",
                "This store was changed by someone else — reload and reapply your changes");
        }
        if (stores.existsByNameIgnoreCaseAndCodeNot(name, code)) {
            throw BusinessException.conflict("store.name_exists", "A store named " + name + " already exists");
        }
        store.rename(name.trim());
        store.setCountry(country.trim().toUpperCase());
        store.setTimezone(timezone);
        store.setReturnWindowDays(returnWindowDays);
        store.setThemeCode(themeCode);
        // null means the field was not supplied — keep the store's current URL.
        // An explicit empty string is a decision to take the store off the web,
        // and is honoured. Distinguishing the two matters because a client that
        // has never heard of url_path must not silently unpublish a storefront.
        if (urlPath != null) {
            // Checked here rather than left to the unique index, so a clash comes
            // back as a stable business code instead of a constraint-violation 500.
            if (!urlPath.isBlank()
                    && stores.existsByUrlPathIgnoreCaseAndCodeNot(urlPath.trim(), code)) {
                throw BusinessException.conflict("store.url_path_taken",
                    "Another store already answers to /" + urlPath.trim());
            }
            store.setUrlPath(urlPath);
        }
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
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
    @EvictsCommerceConfiguration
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
    @EvictsCommerceConfiguration
    public void activate(String code) {
        Store store = require(code);
        if (store.getStatus() == StoreStatus.ARCHIVED) {
            store.activate(); // delegates to the lifecycle guard and returns the stable conflict
        }
        validateActivation(store);
        store.activate();
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void deactivate(String code) {
        require(code).deactivate();
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public StoreView changeStatus(String code, StoreStatus status) {
        Store store = require(code);
        if (status == StoreStatus.ACTIVE && store.getStatus() != StoreStatus.ARCHIVED) validateActivation(store);
        store.changeStatus(status);
        return toView(store);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public StoreView duplicate(String code, String newCode, String newName) {
        Store source = require(code);
        return create(newCode, newName, source.getDefaultLocale(), source.getDefaultCurrency(),
            source.getCountry(), source.getTimezone(), source.getReturnWindowDays());
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void delete(String code) {
        Store store = require(code);
        if (store.getStatus() != StoreStatus.DRAFT) {
            throw BusinessException.conflict("store.delete_requires_draft",
                "Only a draft store can be deleted; archive configured stores instead");
        }
        stores.delete(store);
    }

    private Store require(String code) {
        return stores.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Store", code));
    }

    private void validateActivation(Store store) {
        List<String> errors = new ArrayList<>();
        UUID storeId = store.getId();
        if (websites.countByStoreIdAndStatus(storeId,
                com.fashion.commerce.store.api.WebsiteStatus.ACTIVE) == 0) {
            errors.add("At least one active website is required");
        }
        if (count("SELECT count(*) FROM store_channel WHERE store_id = ? " +
                "AND status = 'ACTIVE' AND customer_facing = true", storeId) == 0) {
            errors.add("At least one active customer-facing channel is required");
        }
        if (count("SELECT count(*) FROM store_locale WHERE store_id = ? AND locale = ?",
                storeId, store.getDefaultLocale()) == 0) {
            errors.add("The default language must be supported by the store");
        }
        if (count("SELECT count(*) FROM store_currency WHERE store_id = ? AND currency = ?",
                storeId, store.getDefaultCurrency()) == 0) {
            errors.add("The default currency must be supported by the store");
        }
        if (count("SELECT count(*) FROM website WHERE store_id = ? AND status = 'ACTIVE' " +
                "AND checkout_enabled = true", storeId) > 0) {
            if (count("SELECT count(*) FROM store_warehouse sw JOIN warehouse w ON w.id = sw.warehouse_id " +
                    "WHERE sw.store_id = ? AND w.active = true", storeId) == 0) {
                errors.add("An active warehouse is required while checkout is enabled");
            }
            if (count("SELECT count(*) FROM website w WHERE w.store_id = ? AND w.status = 'ACTIVE' " +
                    "AND w.checkout_enabled = true AND NOT EXISTS (SELECT 1 FROM website_payment_method pm " +
                    "WHERE pm.website_id = w.id AND pm.enabled = true)", storeId) > 0) {
                errors.add("Every active checkout website requires an enabled payment method");
            }
            if (count("SELECT count(*) FROM website w WHERE w.store_id = ? AND w.status = 'ACTIVE' " +
                    "AND w.checkout_enabled = true AND NOT EXISTS (SELECT 1 FROM website_delivery_method dm " +
                    "WHERE dm.website_id = w.id AND dm.enabled = true)", storeId) > 0) {
                errors.add("Every active checkout website requires an enabled delivery method");
            }
        }
        if (!errors.isEmpty()) {
            throw BusinessException.unprocessable("store.activation_incomplete", String.join("; ", errors));
        }
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private StoreView toView(Store s) {
        TaxConfiguration tax = new TaxConfiguration(s.isNetPricing(), s.isExternalTaxEnabled(),
            s.isTaxEstimationEnabled());
        CheckoutConfiguration configuration = new CheckoutConfiguration(s.getOrderProcessCode(),
            s.getReturnProcessCode(), s.isCodEnabled(), s.getCodSurcharge(), s.getCodMaxOrderValue(),
            s.isCustomerAllowedToIgnoreSuggestions(), s.isCaptchaCheckEnabled(), s.isExpressCheckoutEnabled(),
            s.getCheckoutFlowGroup(), s.getPickupInStoreMode(), s.isRequestedRetrievalDateEnabled());
        return new StoreView(s.getId(), s.getCode(), s.getName(), s.getDefaultLocale(),
            s.getDefaultCurrency(), s.getCountry(), s.getTimezone(), s.getReturnWindowDays(),
            s.getStatus(), s.isActive(), s.getThemeCode(), s.getUrlPath(), s.isDefaultSite(),
            websites.countByStoreId(s.getId()), s.getCreatedAt(), s.getUpdatedAt(),
            tax, configuration, s.getRowVersion());
    }
}
