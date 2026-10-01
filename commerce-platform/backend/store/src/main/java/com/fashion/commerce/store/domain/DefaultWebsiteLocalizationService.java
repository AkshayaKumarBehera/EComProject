package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteLocalizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * JDBC rather than JPA: {@code website_language}/{@code website_currency}
 * have no surrogate id, only the {@code (website_id, locale|currency)}
 * composite key, and every operation here is a single-statement upsert or
 * delete — the same reasoning {@link StoreDirectory} already applies to
 * their sibling {@code store_locale}/{@code store_currency} tables.
 */
@Service
class DefaultWebsiteLocalizationService implements WebsiteLocalizationService {

    private final JdbcTemplate jdbc;

    DefaultWebsiteLocalizationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LanguageAssignment> languages(UUID websiteId) {
        return jdbc.query(
            "SELECT locale, enabled, is_default FROM website_language WHERE website_id = ? ORDER BY locale",
            (rs, n) -> new LanguageAssignment(rs.getString("locale"), rs.getBoolean("enabled"),
                rs.getBoolean("is_default")),
            websiteId);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void addLanguage(UUID websiteId, String locale) {
        jdbc.update("""
            INSERT INTO website_language (website_id, locale) VALUES (?, ?)
            ON CONFLICT (website_id, locale) DO NOTHING
            """, websiteId, locale);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void removeLanguage(UUID websiteId, String locale) {
        Boolean isDefault = jdbc.queryForObject(
            "SELECT is_default FROM website_language WHERE website_id = ? AND locale = ?",
            Boolean.class, websiteId, locale);
        if (Boolean.TRUE.equals(isDefault)) {
            throw BusinessException.unprocessable("website.default_language_required",
                "Assign a different default language before removing " + locale);
        }
        jdbc.update("DELETE FROM website_language WHERE website_id = ? AND locale = ?", websiteId, locale);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void setDefaultLanguage(UUID websiteId, String locale) {
        addLanguage(websiteId, locale);
        jdbc.update("UPDATE website_language SET is_default = FALSE WHERE website_id = ?", websiteId);
        jdbc.update("UPDATE website_language SET is_default = TRUE, enabled = TRUE " +
            "WHERE website_id = ? AND locale = ?", websiteId, locale);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void setLanguageEnabled(UUID websiteId, String locale, boolean enabled) {
        if (!enabled) {
            Boolean isDefault = jdbc.queryForObject(
                "SELECT is_default FROM website_language WHERE website_id = ? AND locale = ?",
                Boolean.class, websiteId, locale);
            if (Boolean.TRUE.equals(isDefault)) {
                throw BusinessException.unprocessable("website.default_language_required",
                    "The default language cannot be disabled — assign a different default first");
            }
        }
        jdbc.update("UPDATE website_language SET enabled = ? WHERE website_id = ? AND locale = ?",
            enabled, websiteId, locale);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CurrencyAssignment> currencies(UUID websiteId) {
        return jdbc.query(
            "SELECT currency, enabled, is_default FROM website_currency WHERE website_id = ? ORDER BY currency",
            (rs, n) -> new CurrencyAssignment(rs.getString("currency"), rs.getBoolean("enabled"),
                rs.getBoolean("is_default")),
            websiteId);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void addCurrency(UUID websiteId, String currency) {
        jdbc.update("""
            INSERT INTO website_currency (website_id, currency) VALUES (?, ?)
            ON CONFLICT (website_id, currency) DO NOTHING
            """, websiteId, currency);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void removeCurrency(UUID websiteId, String currency) {
        Boolean isDefault = jdbc.queryForObject(
            "SELECT is_default FROM website_currency WHERE website_id = ? AND currency = ?",
            Boolean.class, websiteId, currency);
        if (Boolean.TRUE.equals(isDefault)) {
            throw BusinessException.unprocessable("website.default_currency_required",
                "Assign a different default currency before removing " + currency);
        }
        jdbc.update("DELETE FROM website_currency WHERE website_id = ? AND currency = ?", websiteId, currency);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void setDefaultCurrency(UUID websiteId, String currency) {
        addCurrency(websiteId, currency);
        jdbc.update("UPDATE website_currency SET is_default = FALSE WHERE website_id = ?", websiteId);
        jdbc.update("UPDATE website_currency SET is_default = TRUE, enabled = TRUE " +
            "WHERE website_id = ? AND currency = ?", websiteId, currency);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void setCurrencyEnabled(UUID websiteId, String currency, boolean enabled) {
        if (!enabled) {
            Boolean isDefault = jdbc.queryForObject(
                "SELECT is_default FROM website_currency WHERE website_id = ? AND currency = ?",
                Boolean.class, websiteId, currency);
            if (Boolean.TRUE.equals(isDefault)) {
                throw BusinessException.unprocessable("website.default_currency_required",
                    "The default currency cannot be disabled — assign a different default first");
            }
        }
        jdbc.update("UPDATE website_currency SET enabled = ? WHERE website_id = ? AND currency = ?",
            enabled, websiteId, currency);
    }
}
