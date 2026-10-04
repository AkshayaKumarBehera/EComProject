package com.fashion.commerce.tax.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.tax.api.StoreTaxAdminService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
class DefaultStoreTaxAdminService implements StoreTaxAdminService {

    private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final JdbcTemplate jdbc;
    private final RegionDirectory regions;

    DefaultStoreTaxAdminService(JdbcTemplate jdbc, RegionDirectory regions) {
        this.jdbc = jdbc;
        this.regions = regions;
    }

    private record Row(UUID id, UUID classId, String region, BigDecimal rate,
                       BigDecimal minItemValue, UUID storeId) {}

    @Override
    @Transactional(readOnly = true)
    public List<ClassRates> ratesFor(UUID storeId, String country) {
        String c = country(country);
        List<Row> rows = jdbc.query("""
            SELECT id, tax_class_id, region, rate, min_item_value, store_id
              FROM tax_rate
             WHERE country = ? AND (store_id IS NULL OR store_id = ?)
               AND (valid_to IS NULL OR valid_to > now())
             ORDER BY region NULLS FIRST, min_item_value NULLS FIRST
            """,
            (rs, n) -> new Row(rs.getObject("id", UUID.class),
                rs.getObject("tax_class_id", UUID.class), rs.getString("region"),
                rs.getBigDecimal("rate"), rs.getBigDecimal("min_item_value"),
                rs.getObject("store_id", UUID.class)),
            c, storeId);

        record TaxClass(UUID id, String code, String name) {}
        List<TaxClass> classes = jdbc.query(
            "SELECT id, code, COALESCE(name, code) AS name FROM tax_class ORDER BY code",
            (rs, n) -> new TaxClass(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name")));

        List<ClassRates> out = new ArrayList<>();
        for (TaxClass tc : classes) {
            List<RateView> platform = new ArrayList<>(), own = new ArrayList<>();
            for (Row r : rows) {
                if (!r.classId().equals(tc.id())) continue;
                RateView v = new RateView(r.id(), r.region(), percent(r.rate()),
                    r.minItemValue(), r.storeId() != null);
                (r.storeId() == null ? platform : own).add(v);
            }
            String source = !own.isEmpty() ? "STORE" : !platform.isEmpty() ? "PLATFORM" : "NONE";
            out.add(new ClassRates(tc.code(), tc.name(), source,
                own.isEmpty() ? platform : own, platform));
        }
        return out;
    }

    @Override
    @Transactional
    public UUID addRate(UUID storeId, String taxClassCode, String country, String region,
                        BigDecimal ratePercent, BigDecimal minItemValue) {
        String c = country(country);
        if (ratePercent == null || ratePercent.signum() < 0 || ratePercent.compareTo(HUNDRED) >= 0) {
            throw BusinessException.unprocessable("tax.rate_out_of_range",
                "A rate is a percentage from 0 up to (not including) 100 — enter 18 for 18%.");
        }
        if (minItemValue != null && minItemValue.signum() < 0) {
            throw BusinessException.unprocessable("tax.threshold_negative",
                "The per-item threshold cannot be negative.");
        }
        List<UUID> classIds = jdbc.queryForList(
            "SELECT id FROM tax_class WHERE code = ?", UUID.class, taxClassCode);
        if (classIds.isEmpty()) {
            throw BusinessException.notFound("tax.class_not_found", "No tax class " + taxClassCode);
        }
        // A code from the country's own list, never free text: checkout resolves
        // the delivery address to the same code, so a rate typed as "N.Y." or
        // "New York " would be stored and simply never apply.
        String r = regions.require(c, region, "tax.unknown_region")
            .map(RegionDirectory.Region::code).orElse(null);

        Integer clash = jdbc.queryForObject("""
            SELECT count(*) FROM tax_rate
             WHERE store_id = ? AND tax_class_id = ? AND country = ?
               AND region IS NOT DISTINCT FROM ?
               AND COALESCE(min_item_value, 0) = COALESCE(?, 0)
               AND (valid_to IS NULL OR valid_to > now())
            """, Integer.class, storeId, classIds.get(0), c, r, minItemValue);
        if (clash != null && clash > 0) {
            throw BusinessException.conflict("tax.rate_exists",
                "This store already has a rate for that class, country, region and threshold. "
                + "Remove it first.");
        }

        return jdbc.queryForObject("""
            INSERT INTO tax_rate (tax_class_id, country, region, rate, min_item_value,
                                  valid_from, store_id)
            VALUES (?, ?, ?, ?, ?, now(), ?) RETURNING id
            """, UUID.class, classIds.get(0), c, r, fraction(ratePercent), minItemValue, storeId);
    }

    @Override
    @Transactional
    public void removeRate(UUID storeId, UUID rateId) {
        // Scoped to the store, so this endpoint can never reach a platform rate
        // that every other store depends on.
        int removed = jdbc.update("DELETE FROM tax_rate WHERE id = ? AND store_id = ?",
            rateId, storeId);
        if (removed == 0) {
            throw BusinessException.notFound("tax.rate_not_found",
                "This store has no rate " + rateId + ". Platform rates cannot be removed here.");
        }
    }

    private static BigDecimal percent(BigDecimal fraction) {
        return fraction.multiply(HUNDRED).stripTrailingZeros();
    }

    private static BigDecimal fraction(BigDecimal percent) {
        return percent.divide(HUNDRED, 6, RoundingMode.HALF_UP);
    }

    private static String country(String country) {
        String c = country == null ? "" : country.trim().toUpperCase();
        if (!COUNTRY.matcher(c).matches()) {
            throw BusinessException.badRequest("tax.invalid_country",
                "'" + country + "' is not a two-letter country code.");
        }
        return c;
    }
}
