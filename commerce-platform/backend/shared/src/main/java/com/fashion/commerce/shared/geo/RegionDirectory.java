package com.fashion.commerce.shared.geo;

import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The states, provinces and emirates of a country ({@code country_region}).
 *
 * <p>One vocabulary for the three places a region appears — a tax rate, an
 * address, and the destination tax is computed for — so a rate entered for
 * "NY" applies to an address in New York whether the customer picked it from
 * the list or the address book holds the name.
 */
@Component
public class RegionDirectory {

    public record Region(String code, String name) {}

    private final JdbcTemplate jdbc;

    public RegionDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** A country's regions by name; empty for a country that has none. */
    public List<Region> regionsOf(String country) {
        if (country == null) return List.of();
        return jdbc.query("""
            SELECT code, name FROM country_region
             WHERE country = ? AND active ORDER BY name
            """, (rs, n) -> new Region(rs.getString("code"), rs.getString("name")),
            country.trim().toUpperCase(Locale.ROOT));
    }

    public boolean hasRegions(String country) {
        if (country == null) return false;
        Integer n = jdbc.queryForObject(
            "SELECT count(*) FROM country_region WHERE country = ? AND active",
            Integer.class, country.trim().toUpperCase(Locale.ROOT));
        return n != null && n > 0;
    }

    /**
     * The region {@code codeOrName} denotes in {@code country}, by code or by
     * name, ignoring case. Empty when it names nothing there.
     */
    public Optional<Region> resolve(String country, String codeOrName) {
        if (country == null || codeOrName == null || codeOrName.isBlank()) return Optional.empty();
        return jdbc.query("""
            SELECT code, name FROM country_region
             WHERE country = ? AND active
               AND (upper(code) = upper(?) OR lower(name) = lower(?))
             ORDER BY (upper(code) = upper(?)) DESC
             LIMIT 1
            """, (rs, n) -> new Region(rs.getString("code"), rs.getString("name")),
            country.trim().toUpperCase(Locale.ROOT), codeOrName.trim(), codeOrName.trim(),
            codeOrName.trim()).stream().findFirst();
    }

    /**
     * Resolves a region that must exist when given.
     *
     * @return the region, or empty when none was given or the country has none
     * @throws BusinessException 400 when the country has regions and this is not one
     *         of them, or when the country has none and one was given anyway
     */
    public Optional<Region> require(String country, String codeOrName, String errorCode) {
        if (codeOrName == null || codeOrName.isBlank()) return Optional.empty();
        if (!hasRegions(country)) {
            throw BusinessException.badRequest(errorCode,
                "%s has no states or regions on this platform, so none can be given"
                    .formatted(country));
        }
        return Optional.of(resolve(country, codeOrName).orElseThrow(() ->
            BusinessException.badRequest(errorCode,
                "'%s' is not a state or region of %s".formatted(codeOrName.trim(), country))));
    }
}
