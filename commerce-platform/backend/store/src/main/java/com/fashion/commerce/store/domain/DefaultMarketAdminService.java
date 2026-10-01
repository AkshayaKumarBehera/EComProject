package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketStatus;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import com.fashion.commerce.store.persistence.MarketCountryRepository;
import com.fashion.commerce.store.persistence.MarketRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultMarketAdminService implements MarketAdminService {

    private static final Set<String> ISO_COUNTRIES = Set.of(Locale.getISOCountries());

    private final MarketRepository markets;
    private final MarketCountryRepository countries;
    private final WebsiteMarketRepository websiteMarkets;
    private final JdbcTemplate jdbc;

    DefaultMarketAdminService(MarketRepository markets, MarketCountryRepository countries,
                              WebsiteMarketRepository websiteMarkets, JdbcTemplate jdbc) {
        this.markets = markets;
        this.countries = countries;
        this.websiteMarkets = websiteMarkets;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MarketView> list() {
        return markets.findAll().stream().sorted(java.util.Comparator.comparing(Market::getCode))
            .map(this::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarketView> find(UUID marketId) { return markets.findById(marketId).map(this::view); }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarketView> findByCode(String code) {
        return markets.findByCodeIgnoreCase(code).map(this::view);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView create(String code, MarketCommand command) {
        requireText(code, "Market code");
        requireText(command.name(), "Market name");
        if (markets.existsByCodeIgnoreCase(code)) {
            throw BusinessException.conflict("market.code_exists", "Market " + code + " already exists");
        }
        validateFields(command.defaultCountry(), command.defaultCurrency(),
            command.defaultLanguage(), command.timezone());
        Market market = new Market(code, command.name());
        market.update(command.name(), command.defaultCountry(), command.defaultCurrency(),
            command.defaultLanguage(), command.timezone());
        return view(markets.save(market));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView update(UUID marketId, MarketCommand command) {
        Market market = require(marketId);
        checkVersion(market, command.expectedVersion());
        requireText(command.name(), "Market name");
        validateFields(command.defaultCountry(), command.defaultCurrency(),
            command.defaultLanguage(), command.timezone());
        market.update(command.name(), command.defaultCountry(), command.defaultCurrency(),
            command.defaultLanguage(), command.timezone());
        return view(market);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView changeStatus(UUID marketId, MarketStatus status) {
        Market market = require(marketId);
        if (status == MarketStatus.ACTIVE) validateActivation(market);
        if (status == MarketStatus.ARCHIVED &&
                websiteMarkets.countByMarketIdAndStatus(marketId, WebsiteMarketStatus.ACTIVE) > 0) {
            throw BusinessException.conflict("market.active_website_assignments",
                "Deactivate active Website Market assignments before archiving this Market");
        }
        market.changeStatus(status);
        return view(market);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView addCountry(UUID marketId, String countryCode, boolean isDefault) {
        Market market = require(marketId);
        String country = validCountry(countryCode);
        MarketCountryId id = new MarketCountryId(marketId, country);
        // The saved instance, not the one passed in. MarketCountry's id is an
        // assigned @EmbeddedId, so Spring Data sees a non-null id, treats the
        // entity as existing and calls merge — which returns a managed copy and
        // leaves the argument detached. Mutating the argument after that writes
        // to an object nothing will flush, which is exactly how a brand new
        // country silently failed to become the market's default.
        MarketCountry link = countries.save(
            countries.findById(id).orElseGet(() -> new MarketCountry(id)));
        if (isDefault || countries.countByIdMarketId(marketId) == 1) setDefault(market, link);
        return view(market);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView setDefaultCountry(UUID marketId, String countryCode) {
        Market market = require(marketId);
        MarketCountry country = countries.findById(new MarketCountryId(marketId, validCountry(countryCode)))
            .orElseThrow(() -> BusinessException.notFound("MarketCountry", countryCode));
        setDefault(market, country);
        return view(market);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public MarketView removeCountry(UUID marketId, String countryCode) {
        Market market = require(marketId);
        MarketCountry country = countries.findById(new MarketCountryId(marketId, validCountry(countryCode)))
            .orElseThrow(() -> BusinessException.notFound("MarketCountry", countryCode));
        if (country.isPrimary()) {
            throw BusinessException.unprocessable("market.default_country_required",
                "Select another default country before removing " + countryCode);
        }
        if (market.getStatus() == MarketStatus.ACTIVE && countries.countByIdMarketId(marketId) <= 1) {
            throw BusinessException.unprocessable("market.country_required",
                "An active Market must contain at least one country");
        }
        countries.delete(country);
        return view(market);
    }

    private void setDefault(Market market, MarketCountry selected) {
        countries.findByIdMarketIdAndPrimaryTrue(market.getId()).ifPresent(current -> {
            if (!current.getId().equals(selected.getId())) current.setPrimary(false);
        });
        selected.setPrimary(true);
        market.setDefaultCountry(selected.getId().getCountryCode());
    }

    private void validateActivation(Market market) {
        if (countries.countByIdMarketId(market.getId()) == 0) {
            throw BusinessException.unprocessable("market.activation_incomplete",
                "At least one country is required to activate a Market");
        }
        if (market.getDefaultCountry() == null || !countries.existsByIdMarketIdAndIdCountryCode(
                market.getId(), market.getDefaultCountry())) {
            throw BusinessException.unprocessable("market.activation_incomplete",
                "The default country must belong to the Market");
        }
    }

    private Market require(UUID id) {
        return markets.findById(id).orElseThrow(() -> BusinessException.notFound("Market", id.toString()));
    }

    private void checkVersion(Market market, long expected) {
        if (market.getRowVersion() != expected) {
            throw BusinessException.conflict("market.conflict",
                "This Market was changed by someone else — reload and reapply your changes");
        }
    }

    private void validateFields(String country, String currency, String language, String timezone) {
        if (country != null && !country.isBlank()) validCountry(country);
        if (currency != null && !currency.isBlank()
                && count("SELECT count(*) FROM currency WHERE code = ?", currency.trim().toUpperCase()) == 0) {
            throw BusinessException.unprocessable("market.currency_invalid", "Unknown currency " + currency);
        }
        if (language != null && !language.isBlank()
                && count("SELECT count(*) FROM locale WHERE code = ?", language.trim()) == 0) {
            throw BusinessException.unprocessable("market.language_invalid", "Unknown language " + language);
        }
        if (timezone != null && !timezone.isBlank()) {
            try { ZoneId.of(timezone.trim()); }
            catch (DateTimeException ex) {
                throw BusinessException.unprocessable("market.timezone_invalid", "Unknown timezone " + timezone);
            }
        }
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private static String validCountry(String value) {
        requireText(value, "Country code");
        String country = value.trim().toUpperCase();
        if (!ISO_COUNTRIES.contains(country)) {
            throw BusinessException.unprocessable("market.country_invalid", "Unknown country " + value);
        }
        return country;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw BusinessException.unprocessable("market.required", field + " is required");
        }
    }

    private MarketView view(Market market) {
        List<CountryView> assigned = countries.findByIdMarketIdOrderByIdCountryCode(market.getId()).stream()
            .map(c -> new CountryView(c.getId().getCountryCode(), c.isPrimary())).toList();
        return new MarketView(market.getId(), market.getCode(), market.getName(), market.getStatus(),
            market.getDefaultCountry(), market.getDefaultCurrency(), market.getDefaultLanguage(),
            market.getTimezone(), assigned, market.getRowVersion(), market.getCreatedAt(), market.getUpdatedAt());
    }
}
