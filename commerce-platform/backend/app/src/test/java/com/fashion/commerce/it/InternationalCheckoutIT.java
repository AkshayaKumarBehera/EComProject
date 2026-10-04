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
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Orders outside India: cash on delivery, and the address the parcel goes to.
 *
 * <p>Two defects this pins down. A €13.99 French order was charged the ₹49 COD
 * surcharge as €49, because the surcharge is one number with no currency; and
 * the same French cart became an order with a Kolkata address, because the
 * address was only ever checked against the Indian format, never against the
 * country the cart was priced for.
 */
class InternationalCheckoutIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired CheckoutOptionsService checkoutOptions;
    @Autowired OrderPlacementService placement;
    @Autowired PriceRowRepository prices;
    @Autowired StockLevelRepository stock;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("INTL-STORE");
        fixtures.paymentRoute(storeId);
        jdbc.update("""
            UPDATE store SET country = 'IN', cod_enabled = true, cod_surcharge = 49,
                             cod_max_order_value = 5000 WHERE id = ?
            """, storeId);
        UUID product = fixtures.product("INTL-KURTA");
        variant = fixtures.variant(product, "INTL-KURTA-M");
        tx.executeWithoutResult(s -> {
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1299")));
            prices.save(PriceRow.forVariant(variant, "EUR", new BigDecimal("13.99")));
        });

        LegalEntity entity = tx.execute(s ->
            entities.save(new LegalEntity("INTL-ENT", "Intl Retail Pvt Ltd").pan("AAACI1195H")));
        UUID registration = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(entity.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());
        UUID dc = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code,
                                   gst_registration_id, ships_orders, sourcing_enabled, active)
            VALUES ('INTL-DC', 'INTL-DC', 'DISTRIBUTION_CENTER', '19', ?, true, true, true)
            RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,100)",
            storeId, dc);
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variant, dc, 50)));
    }

    private CartView cartIn(String country, String currency) {
        CartView cart = carts.create(storeId, currency, "en-IN",
            new CartContext(null, null, null, null, country));
        return carts.addEntry(cart.id(), variant, 1);
    }

    private static PlaceOrderCommand french(UUID cartId) {
        return new PlaceOrderCommand(cartId, "Claire Martin", "+33 1 23 45 67 89",
            "8 rue de Rivoli", null, "Paris", null, "75004", "claire@example.com", null,
            "DELIVERY", null, "FR", null);
    }

    private static PlaceOrderCommand kolkata(UUID cartId) {
        return new PlaceOrderCommand(cartId, "Ananya Sen", "9800000000",
            "12 Park Street", null, "Kolkata", "19", "700016", "ananya@example.com", null);
    }

    private static int statusOf(Throwable t) {
        return ((BusinessException) t).getStatus().value();
    }

    // ------------------------------------------------------------------ COD

    @Test
    @DisplayName("India still pays the ₹49 COD surcharge")
    void india_cod_unchanged() {
        CartView cart = cartIn("IN", "INR");
        cart = carts.setPaymentMethod(cart.id(), "COD");

        assertThat(cart.codSurcharge()).isEqualByComparingTo("49");
        assertThat(checkoutOptions.paymentOptions(cart.id()))
            .filteredOn(o -> o.method().equals("COD"))
            .singleElement()
            .satisfies(o -> assertThat(o.available()).isTrue());
    }

    @Test
    @DisplayName("COD is refused for a French cart, in the reason the customer sees")
    void cod_refused_abroad() {
        CartView cart = cartIn("FR", "EUR");

        assertThatThrownBy(() -> carts.setPaymentMethod(cart.id(), "COD"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("only available for delivery within India");
    }

    @Test
    @DisplayName("checkout lists COD abroad as unavailable, with no rupee figure shown as euros")
    void cod_listed_unavailable_abroad() {
        CartView cart = cartIn("FR", "EUR");

        assertThat(checkoutOptions.paymentOptions(cart.id()))
            .filteredOn(o -> o.method().equals("COD"))
            .singleElement()
            .satisfies(o -> {
                assertThat(o.available()).isFalse();
                assertThat(o.surcharge()).isEqualByComparingTo("0");
                assertThat(o.unavailableReason()).contains("within India");
            });
    }

    @Test
    @DisplayName("COD is refused in a foreign currency even inside India")
    void cod_refused_in_foreign_currency() {
        CartView cart = cartIn("IN", "EUR");

        assertThatThrownBy(() -> carts.setPaymentMethod(cart.id(), "COD"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("only available when paying in INR");
    }

    @Test
    @DisplayName("a COD cart moved abroad loses the surcharge and cannot be placed on COD")
    void cod_cart_moved_abroad() {
        CartView cart = cartIn("IN", "INR");
        carts.setPaymentMethod(cart.id(), "COD");
        // What a market switch leaves behind: the cart's currency and country
        // change under a payment method chosen for the old ones.
        jdbc.update("UPDATE cart SET currency = 'EUR', country = 'FR' WHERE id = ?", cart.id());

        CartView moved = carts.touch(cart.id());
        assertThat(moved.codSurcharge())
            .as("₹49 must never be added to a euro total")
            .isEqualByComparingTo("0");
        assertThat(moved.grandTotal()).isEqualByComparingTo("13.99");

        assertThatThrownBy(() -> placement.place(french(cart.id())))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Cash on delivery");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customer_order WHERE source_cart_id = ?",
            Integer.class, cart.id())).isZero();
    }

    // -------------------------------------------------------------- address

    @Test
    @DisplayName("a French cart cannot be placed with an Indian address")
    void french_cart_kolkata_address_refused() {
        CartView cart = cartIn("FR", "EUR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(kolkata(cart.id())))
            .isInstanceOf(BusinessException.class)
            .satisfies(t -> assertThat(statusOf(t)).isEqualTo(422))
            .hasMessageContaining("for delivery in FR; the address is in IN");
    }

    @Test
    @DisplayName("an Indian cart cannot be placed with a French address")
    void indian_cart_french_address_refused() {
        CartView cart = cartIn("IN", "INR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(french(cart.id())))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("for delivery in IN; the address is in FR");
    }

    @Test
    @DisplayName("a cart with no country is the store's home country")
    void legacy_cart_uses_store_country() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(french(cart.id())))
            .hasMessageContaining("for delivery in IN");
        assertThat(placement.place(kolkata(cart.id())).orderNumber()).startsWith("ORD-");
    }

    @Test
    @DisplayName("a French address with a malformed postcode is a 400")
    void french_postcode_checked() {
        CartView cart = cartIn("FR", "EUR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(new PlaceOrderCommand(cart.id(), "Claire Martin",
                "+33 1 23 45 67 89", "8 rue de Rivoli", null, "Paris", null, "700016",
                "claire@example.com", null, "DELIVERY", null, "FR", null)))
            .isInstanceOf(BusinessException.class)
            .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST.value()))
            .hasMessageContaining("not a valid FR postcode");
    }

    @Test
    @DisplayName("a GST state code on a French address is refused, not silently kept")
    void gst_state_abroad_refused() {
        CartView cart = cartIn("FR", "EUR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(new PlaceOrderCommand(cart.id(), "Claire Martin",
                "+33 1 23 45 67 89", "8 rue de Rivoli", null, "Paris", "19", "75004",
                "claire@example.com", null, "DELIVERY", null, "FR", null)))
            .hasMessageContaining("applies only to Indian addresses");
    }

    @Test
    @DisplayName("a US address needs its state")
    void us_needs_region() {
        CartView cart = cartIn("US", "EUR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(new PlaceOrderCommand(cart.id(), "Sam Lee",
                "+1 212 555 0100", "1 Main St", null, "New York", null, "10001",
                "sam@example.com", null, "DELIVERY", null, "US", null)))
            .hasMessageContaining("region (state or province) is required for US");
    }

    @Test
    @DisplayName("a French order is recorded in France, as a zero-rated export")
    void french_order_is_an_export() {
        CartView cart = cartIn("FR", "EUR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        OrderView order = placement.place(french(cart.id()));

        var row = jdbc.queryForMap("""
            SELECT ship_country, ship_state_code, ship_postal_code, ship_city
              FROM customer_order WHERE id = ?
            """, order.id());
        assertThat(row).containsEntry("ship_country", "FR")
            .containsEntry("ship_postal_code", "75004")
            .containsEntry("ship_city", "Paris");
        assertThat(row.get("ship_state_code")).isNull();

        assertThat(order.consignments()).singleElement().satisfies(c -> {
            assertThat(c.taxTreatment()).isEqualTo("EXPORT");
            assertThat(c.placeOfSupplyState()).isNull();
            assertThat(c.invoiceNumber()).isNotBlank();
        });
    }

    @Test
    @DisplayName("an Indian order keeps its GST position")
    void indian_order_unchanged() {
        CartView cart = cartIn("IN", "INR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        OrderView order = placement.place(kolkata(cart.id()));

        assertThat(jdbc.queryForObject("SELECT ship_country FROM customer_order WHERE id = ?",
            String.class, order.id())).isEqualTo("IN");
        assertThat(order.consignments()).singleElement()
            .satisfies(c -> assertThat(c.taxTreatment()).isEqualTo("INTRA_STATE"));
    }

    @Test
    @DisplayName("an Indian address is still held to the Indian format")
    void indian_format_still_checked() {
        CartView cart = cartIn("IN", "INR");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        assertThatThrownBy(() -> placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen",
                "12345", "12 Park Street", null, "Kolkata", "19", "700016",
                "ananya@example.com", null)))
            .hasMessageContaining("10-digit Indian mobile");
    }
}
