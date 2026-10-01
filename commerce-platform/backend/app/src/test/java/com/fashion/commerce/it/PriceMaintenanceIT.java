package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Putting a price on something.
 *
 * <p>Prices used to be written straight through the repository, so nothing
 * checked them and nothing announced them. These tests pin the checks that
 * cannot be expressed as a database constraint — a selling price above MRP is
 * illegal, and two rows that disagree make the price unanswerable — and the
 * announcement that keeps a projection honest.
 */
class PriceMaintenanceIT extends AbstractIntegrationTest {

    /** The row's current version — what a screen that had just loaded it would send. */
    private long versionOf(java.util.UUID priceRowId) {
        return jdbc.queryForObject("SELECT row_version FROM price_row WHERE id = ?",
            Long.class, priceRowId);
    }


    @Autowired PriceMaintenanceService prices;
    @Autowired PriceResolver resolver;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, product, small, large;

    @BeforeEach
    void style() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        small = fixtures.variant(product, "KURTA-001-S");
        large = fixtures.variant(product, "KURTA-001-XXL");
    }

    private PriceCommand rupees(String amount, String mrp) {
        return PriceCommand.of("INR", new BigDecimal(amount),
            mrp == null ? null : new BigDecimal(mrp));
    }

    private BigDecimal resolved(UUID variantId) {
        return resolver.resolve(new PriceQuery(variantId, product, null, Set.of(),
                storeId, "INR", 1, Instant.now()))
            .map(r -> r.amount().amount()).orElse(null);
    }

    private List<Map<String, Object>> priceEvents() {
        return jdbc.queryForList("""
            SELECT payload ->> 'productCode' AS product_code,
                   payload ->> 'reasons' AS reasons
              FROM outbox_event WHERE event_type = 'PriceChanged' ORDER BY created_at
            """);
    }

    // ------------------------------------------------------------- the basics

    @Test
    @DisplayName("a variant price resolves for that SKU")
    void variant_price_applies() {
        tx.executeWithoutResult(s -> prices.priceVariant(large, rupees("1499", "2199")));

        assertThat(resolved(large)).isEqualByComparingTo("1499");
    }

    @Test
    @DisplayName("a style price covers every SKU without one of its own")
    void style_price_applies() {
        tx.executeWithoutResult(s -> {
            prices.priceProduct(product, rupees("1299", "1799"));
            prices.priceVariant(large, rupees("1499", "2199"));
        });

        assertThat(resolved(small)).isEqualByComparingTo("1299");
        assertThat(resolved(large))
            .as("the SKU price must beat the style price for that SKU")
            .isEqualByComparingTo("1499");
    }

    @Test
    @DisplayName("pricing something that does not exist is refused")
    void unknown_target_is_refused() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(UUID.randomUUID(), rupees("999", null))))
            .isInstanceOf(BusinessException.class);
    }

    // ---------------------------------------------------------------- the law

    @Test
    @DisplayName("a selling price above MRP is refused")
    void price_above_mrp_is_refused() {
        // MRP is the *maximum* retail price; selling above it is an offence under
        // the Legal Metrology (Packaged Commodities) Rules. A bulk import that
        // swaps two columns produces exactly this.
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("2199", "1499"))))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("exceeds the MRP");
    }

    @Test
    @DisplayName("a price equal to MRP is fine")
    void price_at_mrp_is_allowed() {
        // Selling at MRP is normal — it is only exceeding it that is unlawful,
        // so the boundary has to be inclusive.
        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1499", "1499"))));
    }

    @Test
    @DisplayName("a zero or negative price is refused")
    void non_positive_price_is_refused() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("0", null))))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("greater than zero");
    }

    @Test
    @DisplayName("repricing is checked against MRP too")
    void reprice_is_checked() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.reprice(row, versionOf(row), new BigDecimal("2999"), new BigDecimal("2199"),
                "test@example.com")))
            .isInstanceOf(BusinessException.class);
        assertThat(resolved(large)).isEqualByComparingTo("1499");
    }

    // ------------------------------------------------------------- ambiguity

    @Test
    @DisplayName("a second open-ended price for the same target is refused")
    void overlapping_price_is_refused() {
        tx.executeWithoutResult(s -> prices.priceVariant(large, rupees("1499", "2199")));

        // The resolver settles this in the shopper's favour, which is the right
        // read-time behaviour and the wrong thing to depend on: the cheaper row
        // wins silently, including when the cheaper row was the typo.
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1399", "2199"))))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already applies");
    }

    @Test
    @DisplayName("consecutive windows are allowed — one ends where the next begins")
    void adjacent_windows_are_allowed() {
        Instant changeover = Instant.now().plus(Duration.ofDays(7));

        tx.executeWithoutResult(s -> prices.priceVariant(large,
            rupees("1499", "2199").between(null, changeover)));

        // Half-open intervals: valid up to but not including the end instant, so
        // these two touch without overlapping and there is no gap between them.
        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1299", "2199").between(changeover, null))));
    }

    @Test
    @DisplayName("a sale overlapping the base price is refused")
    void overlapping_windows_are_refused() {
        Instant now = Instant.now();
        tx.executeWithoutResult(s -> prices.priceVariant(large,
            rupees("1499", "2199").between(now, now.plus(Duration.ofDays(30)))));

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> prices.priceVariant(large,
            rupees("999", "2199").between(now.plus(Duration.ofDays(10)),
                                          now.plus(Duration.ofDays(20))))))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a store-specific price sits alongside the national one")
    void different_targeting_is_not_an_overlap() {
        tx.executeWithoutResult(s -> prices.priceVariant(large, rupees("1499", "2199")));

        // Different dimension, so no ambiguity: the resolver ranks a
        // store-targeted row above an untargeted one deterministically.
        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1399", "2199").inStore(storeId))));
        assertThat(resolved(large)).isEqualByComparingTo("1399");
    }

    @Test
    @DisplayName("a quantity break is not an overlap")
    void quantity_breaks_are_not_overlaps() {
        tx.executeWithoutResult(s -> prices.priceVariant(large, rupees("1499", "2199")));

        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1299", "2199").fromQuantity(5))));
    }

    @Test
    @DisplayName("a window that ends before it starts is refused")
    void backwards_window_is_refused() {
        Instant now = Instant.now();

        // Valid at no instant, so the price silently never applies — the worst
        // kind of pricing bug, because everything looks configured.
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> prices.priceVariant(large,
            rupees("999", null).between(now.plus(Duration.ofDays(2)), now))))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("end before it starts");
    }

    // ------------------------------------------------------------ withdrawal

    @Test
    @DisplayName("withdrawing ends the price without destroying what it was")
    void withdraw_closes_the_window() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));

        tx.executeWithoutResult(s -> prices.withdraw(row, versionOf(row), "test@example.com"));

        assertThat(resolved(large)).as("no longer sellable at that price").isNull();
        assertThat(jdbc.queryForObject(
            "SELECT amount FROM price_row WHERE id = ?", BigDecimal.class, row))
            .as("what it cost last Tuesday answers a chargeback; a delete destroys that")
            .isEqualByComparingTo("1499");
    }

    @Test
    @DisplayName("withdrawing frees the slot for a new price")
    void withdrawn_price_stops_blocking() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        tx.executeWithoutResult(s -> prices.withdraw(row, versionOf(row), "test@example.com"));

        assertThatNoException().isThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("1299", "2199"))));
    }

    @Test
    @DisplayName("withdrawing twice does not move the end date backwards")
    void withdraw_is_idempotent() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        tx.executeWithoutResult(s -> prices.withdraw(row, versionOf(row), "test@example.com"));
        Instant first = jdbc.queryForObject(
            "SELECT valid_to FROM price_row WHERE id = ?", Instant.class, row);

        tx.executeWithoutResult(s -> prices.withdraw(row, versionOf(row), "test@example.com"));

        // Otherwise a repeated call rewrites history for a window already closed.
        assertThat(jdbc.queryForObject(
            "SELECT valid_to FROM price_row WHERE id = ?", Instant.class, row)).isEqualTo(first);
    }

    // --------------------------------------------------------- announcements

    @Test
    @DisplayName("a price change announces the product, not the price row")
    void price_change_announces_the_product() {
        tx.executeWithoutResult(s -> prices.priceVariant(large, rupees("1499", "2199")));

        // A search index holds one document per product. Told "row 7f3a changed"
        // it would need its own row-to-product map — a second index that can
        // itself go stale.
        assertThat(priceEvents()).singleElement().satisfies(e -> {
            assertThat(e).containsEntry("product_code", "KURTA-001");
            assertThat(e).containsEntry("reasons", "priced");
        });
        assertThat(jdbc.queryForObject("""
            SELECT aggregate_id FROM outbox_event WHERE event_type = 'PriceChanged'
            """, UUID.class)).isEqualTo(product);
    }

    @Test
    @DisplayName("repricing a whole style announces it once, not once per SKU")
    void style_reprice_announces_once() {
        tx.executeWithoutResult(s -> {
            prices.priceVariant(small, rupees("1299", "1799"));
            prices.priceVariant(large, rupees("1499", "2199"));
        });

        // Fifteen sizes would otherwise announce the same product fifteen times
        // for one act of repricing.
        assertThat(priceEvents()).hasSize(1);
    }

    @Test
    @DisplayName("withdrawal and repricing announce too")
    void withdraw_and_reprice_announce() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        tx.executeWithoutResult(s -> prices.reprice(row, versionOf(row), new BigDecimal("1399"),
            new BigDecimal("2199"), "test@example.com"));
        tx.executeWithoutResult(s -> prices.withdraw(row, versionOf(row), "test@example.com"));

        assertThat(priceEvents()).extracting(e -> e.get("reasons"))
            .containsExactly("priced", "repriced", "withdrawn");
    }

    @Test
    @DisplayName("a rejected price announces nothing and writes nothing")
    void rejected_price_leaves_no_trace() {
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.priceVariant(large, rupees("2999", "1499"))))
            .isInstanceOf(BusinessException.class);

        assertThat(priceEvents()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM price_row", Integer.class)).isZero();
    }

    @Test
    @DisplayName("a stale reprice is refused rather than silently winning")
    void reprice_refuses_a_stale_version() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        long stale = versionOf(row);

        // Somebody else corrects the price first.
        tx.executeWithoutResult(s -> prices.reprice(row, stale, new BigDecimal("1399"),
            new BigDecimal("2199"), "first@example.com"));

        // The second merchandiser is still holding the screen they loaded before that.
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.reprice(row, stale, new BigDecimal("999"), new BigDecimal("2199"),
                "second@example.com")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");

        assertThat(resolved(large))
            .as("the first correction stands; the stale save did not quietly overwrite it")
            .isEqualByComparingTo("1399");
    }

    @Test
    @DisplayName("a stale withdrawal is refused too")
    void withdraw_refuses_a_stale_version() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        long stale = versionOf(row);
        tx.executeWithoutResult(s -> prices.reprice(row, stale, new BigDecimal("1399"),
            new BigDecimal("2199"), "first@example.com"));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            prices.withdraw(row, stale, "second@example.com")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");

        assertThat(resolved(large))
            .as("the price is still on sale; a stale withdrawal ended nothing")
            .isEqualByComparingTo("1399");
    }

    @Test
    @DisplayName("repricing records who did it")
    void reprice_stamps_the_actor() {
        UUID row = tx.execute(s -> prices.priceVariant(large, rupees("1499", "2199")));
        tx.executeWithoutResult(s -> prices.reprice(row, versionOf(row), new BigDecimal("1399"),
            new BigDecimal("2199"), "merchant@example.com"));

        assertThat(jdbc.queryForObject("SELECT updated_by FROM price_row WHERE id = ?",
                String.class, row))
            .isEqualTo("merchant@example.com");
    }
}
