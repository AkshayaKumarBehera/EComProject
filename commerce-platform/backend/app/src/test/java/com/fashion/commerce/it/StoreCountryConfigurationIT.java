package com.fashion.commerce.it;

import com.fashion.commerce.delivery.api.DeliveryDirectory;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService;
import com.fashion.commerce.delivery.api.StoreDeliveryAdminService.Rung;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.money.Money;
import com.fashion.commerce.tax.api.StoreTaxAdminService;
import com.fashion.commerce.tax.api.TaxCalculator;
import com.fashion.commerce.tax.api.TaxCalculator.Destination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Shipping and tax configured per country inside a Base Store, checked against
 * what checkout actually resolves — not just what the admin endpoints store.
 */
class StoreCountryConfigurationIT extends AbstractIntegrationTest {

    @Autowired DeliveryDirectory delivery;
    @Autowired StoreDeliveryAdminService deliveryAdmin;
    @Autowired TaxCalculator taxCalculator;
    @Autowired StoreTaxAdminService taxAdmin;
    @Autowired JdbcTemplate jdbc;

    UUID store, otherStore, standard, taxClass;

    @BeforeEach
    void world() {
        store = fixtures.store("SCC-STORE");
        otherStore = fixtures.store("SCC-OTHER");
        standard = jdbc.queryForObject("""
            INSERT INTO delivery_mode (code, active, lead_time_days) VALUES ('scc-standard', true, 4)
            ON CONFLICT (code) DO UPDATE SET active = true RETURNING id
            """, UUID.class);
        taxClass = jdbc.queryForObject("""
            INSERT INTO tax_class (code, name) VALUES ('scc-goods', 'Goods')
            ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
        // Store-wide EUR ladder: 5.00 under 50, free from 50.
        rung(store, null, "EUR", "0", "5.00");
        rung(store, null, "EUR", "50", "0");
    }

    private void rung(UUID storeId, String country, String currency, String from, String cost) {
        jdbc.update("""
            INSERT INTO delivery_cost (delivery_mode_id, store_id, currency, country,
                                       min_order_value, cost) VALUES (?,?,?,?,?,?)
            """, standard, storeId, currency, country, new BigDecimal(from), new BigDecimal(cost));
    }

    private BigDecimal shipping(String country, String subtotal) {
        return delivery.applicableRungs(store, "EUR", new BigDecimal(subtotal), null, country)
            .stream().filter(r -> r.modeCode().equals("scc-standard"))
            .map(DeliveryDirectory.Rung::cost).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- shipping

    @Test
    @DisplayName("two countries sharing a currency can be priced differently")
    void same_currency_different_countries() {
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
            List.of(new Rung(BigDecimal.ZERO, new BigDecimal("9.00"))));

        // The gap this closes: delivery_cost was keyed on currency, so Germany
        // and France could not differ.
        assertThat(shipping("FR", "20")).isEqualByComparingTo("9.00");
        assertThat(shipping("DE", "20")).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("a country's own tiers replace the store-wide ladder whole")
    void country_ladder_is_not_mixed_with_the_store_ladder() {
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
            List.of(new Rung(BigDecimal.ZERO, new BigDecimal("9.00"))));

        // Store-wide has "free from 50"; France's own ladder does not. Mixing
        // them would make France free from 50 — a threshold nobody set for it.
        assertThat(shipping("FR", "80")).isEqualByComparingTo("9.00");
    }

    @Test
    @DisplayName("a cart with no country sees exactly what it saw before countries existed")
    void no_country_is_backwards_compatible() {
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
            List.of(new Rung(BigDecimal.ZERO, new BigDecimal("9.00"))));

        assertThat(shipping(null, "20")).isEqualByComparingTo("5.00");
        assertThat(shipping(null, "80")).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("a method switched off for a country is not offered there, however priced")
    void not_offered_excludes_the_method() {
        deliveryAdmin.setAvailability(store, "scc-standard", "DE", false, "test");

        assertThat(shipping("DE", "20")).isNull();
        assertThat(delivery.storeOffers(store, "EUR", "scc-standard", null, "DE")).isFalse();
        assertThat(delivery.storeOffers(store, "EUR", "scc-standard", null, "FR")).isTrue();
    }

    @Test
    @DisplayName("returning a country to inherit restores the store-wide setting")
    void inherit_removes_the_override() {
        deliveryAdmin.setAvailability(store, "scc-standard", "DE", false, "test");
        deliveryAdmin.setAvailability(store, "scc-standard", "DE", null, "test");

        assertThat(shipping("DE", "20")).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("removing a country's tiers falls back to the store-wide ladder")
    void empty_tiers_fall_back() {
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
            List.of(new Rung(BigDecimal.ZERO, new BigDecimal("9.00"))));
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR", List.of());

        assertThat(shipping("FR", "20")).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("a tier list that does not start at 0 is refused")
    void ladder_must_start_at_zero() {
        // Otherwise a basket below the lowest threshold has no price at all and
        // the method silently disappears for small orders.
        assertThatThrownBy(() -> deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
                List.of(new Rung(new BigDecimal("10"), new BigDecimal("4")))))
            .isInstanceOf(BusinessException.class).hasMessageContaining("must start at 0");
    }

    @Test
    @DisplayName("the admin view reports where each country's price comes from")
    void admin_view_reports_the_source() {
        deliveryAdmin.replaceRates(store, "scc-standard", "FR", "EUR",
            List.of(new Rung(BigDecimal.ZERO, new BigDecimal("9.00"))));

        var fr = deliveryAdmin.methodsFor(store, "FR", "EUR").stream()
            .filter(m -> m.modeCode().equals("scc-standard")).findFirst().orElseThrow();
        var de = deliveryAdmin.methodsFor(store, "DE", "EUR").stream()
            .filter(m -> m.modeCode().equals("scc-standard")).findFirst().orElseThrow();
        var usd = deliveryAdmin.methodsFor(store, "US", "USD").stream()
            .filter(m -> m.modeCode().equals("scc-standard")).findFirst().orElseThrow();

        assertThat(fr.ratesSource()).isEqualTo("COUNTRY");
        assertThat(de.ratesSource()).isEqualTo("STORE");
        // No USD tiers anywhere: it cannot be priced, so it is not offered — and
        // the view says so rather than claiming it is.
        assertThat(usd.ratesSource()).isEqualTo("NONE");
        assertThat(usd.offered()).isFalse();
    }

    // --------------------------------------------------------------------- tax

    private BigDecimal taxOn(String gross, String country, UUID storeId) {
        return taxCalculator.onGrossLine(taxClass,
            new Money(new BigDecimal(gross), Currency.getInstance("EUR")),
            new Destination(country, null), Instant.now(), storeId).tax().amount();
    }

    @Test
    @DisplayName("a rate entered as 18 is 18%, not 1800%")
    void percent_in_fraction_stored() {
        taxAdmin.addRate(store, "scc-goods", "DE", null, new BigDecimal("18"), null);

        // 118 gross at 18% is 100 net and 18 tax. At 1800% it would be ~111.79.
        assertThat(taxOn("118", "DE", store)).isEqualByComparingTo("18.00");
    }

    @Test
    @DisplayName("a store's own rate replaces the platform's, for that store only")
    void store_rate_overrides_platform() {
        jdbc.update("INSERT INTO tax_rate (tax_class_id, country, rate, valid_from) "
            + "VALUES (?, 'DE', 0.19, now() - interval '1 day')", taxClass);
        taxAdmin.addRate(store, "scc-goods", "DE", null, new BigDecimal("7"), null);

        assertThat(taxOn("107", "DE", store)).isEqualByComparingTo("7.00");
        // Another store still pays the platform rate.
        assertThat(taxOn("119", "DE", otherStore)).isEqualByComparingTo("19.00");
    }

    @Test
    @DisplayName("a store override is never mixed with the platform's threshold bands")
    void store_schedule_replaces_platform_schedule_whole() {
        // Platform: 5% below 1000, 12% above.
        jdbc.update("INSERT INTO tax_rate (tax_class_id, country, rate, min_item_value, valid_from) "
            + "VALUES (?, 'DE', 0.05, 0, now() - interval '1 day'), "
            + "       (?, 'DE', 0.12, 1000, now() - interval '1 day')", taxClass, taxClass);
        taxAdmin.addRate(store, "scc-goods", "DE", null, new BigDecimal("7"), null);

        // A 2140 item: under the store's own schedule it is 7% — 140 of tax. If
        // the platform's 12% band above 1000 leaked in, it would be 229.29.
        assertThat(taxOn("2140", "DE", store)).isEqualByComparingTo("140.00");
    }

    @Test
    @DisplayName("a platform rate cannot be removed through a store")
    void platform_rates_are_out_of_reach() {
        UUID platform = jdbc.queryForObject("INSERT INTO tax_rate (tax_class_id, country, rate, "
            + "valid_from) VALUES (?, 'DE', 0.19, now()) RETURNING id", UUID.class, taxClass);

        assertThatThrownBy(() -> taxAdmin.removeRate(store, platform))
            .isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tax_rate WHERE id = ?",
            Integer.class, platform)).isEqualTo(1);
    }

    @Test
    @DisplayName("a rate of 100% or more is refused before it reaches the database")
    void out_of_range_rates_are_refused() {
        assertThatThrownBy(() ->
                taxAdmin.addRate(store, "scc-goods", "DE", null, new BigDecimal("100"), null))
            .isInstanceOf(BusinessException.class).hasMessageContaining("enter 18 for 18%");
    }

    @Test
    @DisplayName("the database itself refuses a percentage stored as a fraction")
    void constraint_backstops_the_service() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO tax_rate (tax_class_id, country, rate, "
                + "valid_from) VALUES (?, 'DE', 18.00, now())", taxClass))
            .hasMessageContaining("ck_tax_rate_is_fraction");
    }

    @Test
    @DisplayName("an exact rate like 8.875% survives storage")
    void fractional_percentages_are_exact() {
        taxAdmin.addRate(store, "scc-goods", "US", null, new BigDecimal("8.875"), null);

        var view = taxAdmin.ratesFor(store, "US").stream()
            .filter(c -> c.taxClassCode().equals("scc-goods")).findFirst().orElseThrow();
        assertThat(view.source()).isEqualTo("STORE");
        assertThat(view.effective().get(0).ratePercent()).isEqualByComparingTo("8.875");
    }
}
