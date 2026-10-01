package com.fashion.commerce.it;

import com.fashion.commerce.shared.money.Money;
import com.fashion.commerce.tax.api.TaxCalculator;
import com.fashion.commerce.tax.api.TaxCalculator.Destination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which rate applies to which destination, and what happens when nobody knows.
 *
 * <p>An unknown destination used to match <em>every</em> rate — every country,
 * every region — and the specificity comparator then picked the most specific of
 * them. A cart with no address was taxed at whichever state's rate happened to
 * be most specific in the table: deterministic-looking, arbitrary in fact, and
 * wrong in a way nobody notices until the filing.
 */
class TaxDestinationIT extends AbstractIntegrationTest {

    @Autowired TaxCalculator tax;
    @Autowired JdbcTemplate jdbc;

    UUID taxClass;

    @BeforeEach
    void world() {
        taxClass = jdbc.queryForObject("""
            INSERT INTO tax_class (code, name) VALUES ('DEST-TAX', 'Destination')
             ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
        jdbc.update("DELETE FROM tax_rate WHERE tax_class_id = ?", taxClass);

        rate("IN", null, "0.1200");        // India, country-wide
        rate("IN", "Maharashtra", "0.1800");   // one state, higher
        rate("AE", null, "0.0500");        // another country entirely
    }

    private void rate(String country, String region, String value) {
        jdbc.update("""
            INSERT INTO tax_rate (tax_class_id, country, region, rate, min_item_value, valid_from)
            VALUES (?, ?, ?, CAST(? AS numeric), 0, now() - interval '1 day')
            """, taxClass, country, region, value);
    }

    private String rateFor(Destination destination) {
        return tax.onGrossLine(taxClass, Money.of("1000.00", "INR"), destination, Instant.now())
            .rate().stripTrailingZeros().toPlainString();
    }

    @Test
    @DisplayName("country and region known: the region's own rate")
    void an_exact_region_wins() {
        assertThat(rateFor(new Destination("IN", "Maharashtra"))).isEqualTo("0.18");
    }

    @Test
    @DisplayName("country known, region has no rate of its own: the country-wide rate")
    void an_unlisted_region_falls_back_to_the_country() {
        assertThat(rateFor(new Destination("IN", "Kerala"))).isEqualTo("0.12");
    }

    @Test
    @DisplayName("country known, region unknown: country-wide only, never a state's rate")
    void a_missing_region_never_takes_a_state_rate() {
        // The address names India and no state. Applying Maharashtra's 18% here
        // would tax an address that has not said it is in Maharashtra.
        assertThat(rateFor(new Destination("IN", null))).isEqualTo("0.12");
    }

    @Test
    @DisplayName("another country's rate is never borrowed")
    void countries_do_not_borrow_from_each_other() {
        assertThat(rateFor(new Destination("AE", null))).isEqualTo("0.05");
        assertThat(rateFor(new Destination("AE", "Dubai"))).isEqualTo("0.05");
    }

    @Test
    @DisplayName("no country at all resolves to zero rather than to somebody else's rate")
    void an_unknown_destination_matches_nothing() {
        // Zero is visible and wrong in an obvious way; a rate borrowed from an
        // unrelated region is invisible and wrong in a way that survives to the
        // tax return. The caller has already fallen back to the market's own
        // country before reaching here, so this is a cart with neither.
        assertThat(rateFor(Destination.UNKNOWN)).isEqualTo("0");
    }

    @Test
    @DisplayName("a country with no rate configured resolves to zero, not to another country's")
    void an_unconfigured_country_matches_nothing() {
        assertThat(rateFor(new Destination("FR", null))).isEqualTo("0");
    }
}
