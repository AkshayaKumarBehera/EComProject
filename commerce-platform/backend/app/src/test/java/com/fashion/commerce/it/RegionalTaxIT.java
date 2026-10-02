package com.fashion.commerce.it;

import com.fashion.commerce.billing.domain.GstRegistration;
import com.fashion.commerce.billing.domain.LegalEntity;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.LegalEntityRepository;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.tax.api.StoreTaxAdminService;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressCommand;
import com.fashion.commerce.user.api.AddressView;
import com.fashion.commerce.user.api.RegistrationService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Tax by state or province, and addresses abroad in the address book.
 *
 * <p>Sales tax in the US and Canada is set per state and province, so a single
 * national rate is wrong almost everywhere. A regional rate used to be free
 * text that nothing at checkout ever matched; these pin down that a rate keyed
 * on a region from the country's list is what an order to that region is
 * taxed at — and only that region.
 */
class RegionalTaxIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired StoreTaxAdminService taxAdmin;
    @Autowired RegionDirectory regions;
    @Autowired AccountService account;
    @Autowired RegistrationService registration;
    @Autowired PriceRowRepository prices;
    @Autowired StockLevelRepository stock;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("RTX-STORE");
        fixtures.paymentRoute(storeId);
        jdbc.update("""
            UPDATE store SET country = 'IN', cod_enabled = true, cod_surcharge = 49,
                             cod_max_order_value = 5000 WHERE id = ?
            """, storeId);
        UUID product = fixtures.product("RTX-KURTA");
        UUID taxClass = fixtures.taxClass("rtx-apparel");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        variant = fixtures.variant(product, "RTX-KURTA-M");
        tx.executeWithoutResult(s -> {
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1299")));
            prices.save(PriceRow.forVariant(variant, "USD", new BigDecimal("15.99")));
            prices.save(PriceRow.forVariant(variant, "CAD", new BigDecimal("20.99")));
        });

        LegalEntity entity = tx.execute(s ->
            entities.save(new LegalEntity("RTX-ENT", "Intl Retail Pvt Ltd").pan("AAACI1195H")));
        UUID registration = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(entity.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());
        UUID dc = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code,
                                   gst_registration_id, ships_orders, sourcing_enabled, active)
            VALUES ('RTX-DC', 'RTX-DC', 'DISTRIBUTION_CENTER', '19', ?, true, true, true)
            RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,100)",
            storeId, dc);
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variant, dc, 50)));
    }

    private CartView cartIn(String country, String currency) {
        CartView cart = carts.create(storeId, currency, "en-IN",
            new CartContext(null, null, null, null, country));
        carts.addEntry(cart.id(), variant, 1);
        return carts.setPaymentMethod(cart.id(), "PREPAID");
    }

    private static PlaceOrderCommand american(UUID cartId, String region) {
        return new PlaceOrderCommand(cartId, "Sam Lee", "+1 212 555 0100", "1 Main St", null,
            "New York", null, "10001", "sam@example.com", null, "DELIVERY", null, "US", region);
    }

    private BigDecimal orderTax(OrderView order) {
        return jdbc.queryForObject("SELECT tax_total FROM customer_order WHERE id = ?",
            BigDecimal.class, order.id());
    }

    // ------------------------------------------------------------ regions

    @Test
    @DisplayName("the region list knows US states, Canadian provinces and India's GST states")
    void region_list() {
        assertThat(regions.regionsOf("US")).hasSize(51)
            .contains(new RegionDirectory.Region("NY", "New York"));
        assertThat(regions.regionsOf("CA")).hasSize(13);
        assertThat(regions.resolve("IN", "West Bengal")).map(RegionDirectory.Region::code)
            .contains("19");
        assertThat(regions.regionsOf("FR")).isEmpty();
    }

    // ------------------------------------------------------- admin: rates

    @Test
    @DisplayName("a regional rate is stored by its code, whether given as code or name")
    void rate_region_normalised() {
        taxAdmin.addRate(storeId, "rtx-apparel", "US", "ny", new BigDecimal("8.875"), null);
        taxAdmin.addRate(storeId, "rtx-apparel", "US", "California", new BigDecimal("7.25"), null);

        assertThat(jdbc.queryForList(
            "SELECT region FROM tax_rate WHERE store_id = ? ORDER BY region", String.class, storeId))
            .containsExactly("CA", "NY");
    }

    @Test
    @DisplayName("a region that is not one of the country's is refused, not stored to never apply")
    void unknown_region_refused() {
        assertThatThrownBy(() ->
                taxAdmin.addRate(storeId, "rtx-apparel", "US", "Atlantis", BigDecimal.TEN, null))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not a state or region of US");
        assertThatThrownBy(() ->
                taxAdmin.addRate(storeId, "rtx-apparel", "FR", "IDF", BigDecimal.TEN, null))
            .hasMessageContaining("FR has no states or regions");
    }

    // ------------------------------------------------------ checkout tax

    @Test
    @DisplayName("an order to New York is taxed at New York's rate")
    void new_york_rate_applies() {
        taxAdmin.addRate(storeId, "rtx-apparel", "US", "NY", new BigDecimal("8.875"), null);
        CartView cart = cartIn("US", "USD");
        assertThat(cart.taxTotal())
            .as("before the address, the state is unknown and no state rate may apply")
            .isEqualByComparingTo("0");

        OrderView order = placement.place(american(cart.id(), "NY"));

        // 15.99 gross at 8.875%: 15.99 - 15.99 / 1.08875
        assertThat(orderTax(order)).isEqualByComparingTo("1.30");
        assertThat(order.grandTotal()).as("prices are gross; tax is extracted, not added")
            .isEqualByComparingTo("15.99");
        assertThat(jdbc.queryForObject("SELECT ship_state FROM customer_order WHERE id = ?",
            String.class, order.id())).isEqualTo("New York");
    }

    @Test
    @DisplayName("the state may be given by name, as a saved address holds it")
    void state_by_name() {
        taxAdmin.addRate(storeId, "rtx-apparel", "US", "NY", new BigDecimal("8.875"), null);
        CartView cart = cartIn("US", "USD");

        assertThat(orderTax(placement.place(american(cart.id(), "new york"))))
            .isEqualByComparingTo("1.30");
    }

    @Test
    @DisplayName("another state's rate does not apply")
    void other_state_untaxed() {
        taxAdmin.addRate(storeId, "rtx-apparel", "US", "NY", new BigDecimal("8.875"), null);
        CartView cart = cartIn("US", "USD");

        assertThat(orderTax(placement.place(american(cart.id(), "OR")))).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("a province's combined rate applies in Canada")
    void ontario_hst() {
        taxAdmin.addRate(storeId, "rtx-apparel", "CA", "ON", new BigDecimal("13"), null);
        CartView cart = carts.create(storeId, "CAD", "en-IN",
            new CartContext(null, null, null, null, "CA"));
        carts.addEntry(cart.id(), variant, 1);
        carts.setPaymentMethod(cart.id(), "PREPAID");

        OrderView order = placement.place(new PlaceOrderCommand(cart.id(), "Alex Roy",
            "+1 416 555 0100", "1 Bay St", null, "Toronto", null, "M5J 2N8", "alex@example.com",
            null, "DELIVERY", null, "CA", "Ontario"));

        // 20.99 gross at 13%: 20.99 - 20.99 / 1.13
        assertThat(orderTax(order)).isEqualByComparingTo("2.41");
    }

    @Test
    @DisplayName("a state the country does not have is a 400")
    void unknown_state_at_checkout() {
        CartView cart = cartIn("US", "USD");

        assertThatThrownBy(() -> placement.place(american(cart.id(), "Atlantis")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not a state or region of US");
    }

    // ------------------------------------------------------ address book

    private UUID customer() {
        tx.executeWithoutResult(s -> registration.requestRegistrationOtp("9800000009"));
        String otp = jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested' AND payload ->> 'identifier' = '9800000009'
             ORDER BY created_at DESC LIMIT 1
            """, String.class);
        return tx.execute(s -> registration.register("9800000009", otp, "sam@example.com",
            "Sam", "Lee", storeId)).customerId();
    }

    @Test
    @DisplayName("a US address is saved, with its state stored by name")
    void us_address_saved() {
        UUID sam = customer();

        AddressView saved = tx.execute(s -> account.addAddress(sam, new AddressCommand("Home",
            "Sam Lee", "+1 212 555 0100", "1 Main St", null, null, "New York", "ny", "10001",
            "US")));

        assertThat(saved.country()).isEqualTo("US");
        assertThat(saved.state()).isEqualTo("New York");
        assertThat(saved.postalCode()).isEqualTo("10001");
    }

    @Test
    @DisplayName("a French address with no region is saved")
    void french_address_saved() {
        UUID sam = customer();

        AddressView saved = tx.execute(s -> account.addAddress(sam, new AddressCommand(null,
            "Claire Martin", "+33 1 23 45 67 89", "8 rue de Rivoli", null, null, "Paris", null,
            "75004", "FR")));

        assertThat(saved.country()).isEqualTo("FR");
        assertThat(saved.state()).isEmpty();
    }

    @Test
    @DisplayName("an address abroad is held to that country's format")
    void foreign_address_validated() {
        UUID sam = customer();

        assertThatThrownBy(() -> new AddressCommand(null, "Claire Martin", "+33 1 23 45 67 89",
                "8 rue de Rivoli", null, null, "Paris", null, "700016", "FR"))
            .hasMessageContaining("not a valid FR postcode");
        assertThatThrownBy(() -> new AddressCommand(null, "Sam Lee", "+1 212 555 0100",
                "1 Main St", null, null, "New York", null, "10001", "US"))
            .hasMessageContaining("region (state or province) is required for US");
        assertThatThrownBy(() -> tx.execute(s -> account.addAddress(sam, new AddressCommand(null,
                "Sam Lee", "+1 212 555 0100", "1 Main St", null, null, "New York", "Atlantis",
                "10001", "US"))))
            .hasMessageContaining("not a state or region of US");
    }

    @Test
    @DisplayName("an Indian address is still saved as before, as India by default")
    void indian_address_unchanged() {
        UUID sam = customer();

        AddressView saved = tx.execute(s -> account.addAddress(sam, new AddressCommand("Home",
            "Sam Lee", "9800000009", "12 Park Street", null, null, "Kolkata", "West Bengal",
            "700016")));

        assertThat(saved.country()).isEqualTo("IN");
        assertThat(saved.state()).isEqualTo("West Bengal");
    }
}
