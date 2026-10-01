package com.fashion.commerce.it;

import com.fashion.commerce.billing.domain.GstRegistration;
import com.fashion.commerce.billing.domain.LegalEntity;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.LegalEntityRepository;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.tax.domain.TaxRate;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.tax.persistence.TaxRateRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.persistence.OutboxEventRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-2 parity: cart → order → consignment, with the GST position decided by
 * where the goods actually leave from.
 *
 * <p>The intra- versus inter-state determination is the behaviour that most
 * justifies having modelled consignments from the start: the same customer buying
 * the same item is taxed differently depending on which warehouse ships it.
 */
class OrderPlacementIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired PriceRowRepository prices;
    @Autowired TaxRateRepository taxRates;
    @Autowired StockLevelRepository stock;
    @Autowired InventoryService inventory;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired OutboxEventRepository outbox;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, product, variant, kolkataDc, taxClass;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        fixtures.paymentRoute(storeId);
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-NAVY-M");

        taxClass = fixtures.taxClass("GST-APPAREL");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        tx.executeWithoutResult(s -> {
            Instant from = Instant.now().minus(365, ChronoUnit.DAYS);
            taxRates.save(new TaxRate(taxClass, new BigDecimal("0.0500"), BigDecimal.ZERO, from));
            taxRates.save(new TaxRate(taxClass, new BigDecimal("0.1200"), new BigDecimal("1000"), from));
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500")));
        });

        LegalEntity brand = tx.execute(s ->
            entities.save(new LegalEntity("BRAND-A", "Brand A Retail Pvt Ltd").pan("AAACI1195H")));
        UUID wbRegistration = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(brand.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());

        kolkataDc = warehouseIn("KOL-DC", "19", wbRegistration, "DISTRIBUTION_CENTER");
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variant, kolkataDc, 50)));
    }

    private UUID warehouseIn(String code, String stateCode, UUID registration, String type) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code,
                                   gst_registration_id, ships_orders, sourcing_enabled, active)
            VALUES (?, ?, ?, ?, ?, true, true, true) RETURNING id
            """, UUID.class, code, code, type, stateCode, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, id, 100);
        return id;
    }

    private PlaceOrderCommand orderTo(UUID cartId, String stateCode) {
        return new PlaceOrderCommand(cartId, "Ananya Sen", "9800000000",
            "12 Park Street", null, "Kolkata", stateCode, "700016",
            "ananya@example.com", null);
    }

    // ------------------------------------------------------------------ cart

    @Test
    @DisplayName("cart totals are server-computed, and GST is extracted rather than added")
    void cart_totals_are_server_computed() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        cart = carts.addEntry(cart.id(), variant, 2);

        assertThat(cart.subtotal()).isEqualByComparingTo("3000.00");
        assertThat(cart.grandTotal())
            .as("prices are GST-inclusive in India — tax must not be added on top")
            .isEqualByComparingTo("3000.00");
        assertThat(cart.taxTotal())
            .as("12% of a ₹3000 gross line = 3000 - 3000/1.12")
            .isEqualByComparingTo("321.43");
        assertThat(cart.calculated()).isTrue();
    }

    @Test
    @DisplayName("adding the same SKU twice increases the line rather than duplicating it")
    void repeat_add_merges() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        cart = carts.addEntry(cart.id(), variant, 2);

        assertThat(cart.lines()).singleElement()
            .extracting(CartView.CartLine::quantity).isEqualTo(3);
    }

    @Test
    @DisplayName("setting quantity to zero removes the line")
    void zero_quantity_removes() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 2);
        cart = carts.updateQuantity(cart.id(), variant, 0);

        assertThat(cart.lines()).isEmpty();
        assertThat(cart.grandTotal()).isEqualByComparingTo("0");
    }

    // --------------------------------------------------------------- placement

    @Test
    @DisplayName("an intra-state shipment is CGST+SGST")
    void intra_state_is_cgst_sgst() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);

        // Kolkata DC (19) → Kolkata customer (19): the goods never leave the state
        OrderView order = placement.place(orderTo(cart.id(), "19"));

        assertThat(order.consignments()).singleElement().satisfies(c -> {
            assertThat(c.taxTreatment()).isEqualTo("INTRA_STATE");
            assertThat(c.originStateCode()).isEqualTo("19");
            assertThat(c.placeOfSupplyState()).isEqualTo("19");
            assertThat(c.invoiceNumber()).isEqualTo("WB/" + currentFy() + "/000001");
        });
    }

    @Test
    @DisplayName("an inter-state shipment is IGST, from the same warehouse")
    void inter_state_is_igst() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);

        // Kolkata DC (19) → Bhubaneswar customer (21): identical order, different tax
        OrderView order = placement.place(orderTo(cart.id(), "21"));

        assertThat(order.consignments()).singleElement().satisfies(c -> {
            assertThat(c.taxTreatment()).isEqualTo("INTER_STATE");
            assertThat(c.originStateCode()).isEqualTo("19");
            assertThat(c.placeOfSupplyState()).isEqualTo("21");
            assertThat(c.invoiceNumber())
                .as("the invoice still comes from the dispatching state's registration")
                .startsWith("WB/");
        });
    }

    @Test
    @DisplayName("placement reserves stock, and the reservation is real")
    void placement_reserves_stock() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 3);

        placement.place(orderTo(cart.id(), "19"));

        assertThat(inventory.available(variant, kolkataDc)).isEqualTo(47);
    }

    @Test
    @DisplayName("an order that cannot be stocked is refused whole, leaving nothing behind")
    void insufficient_stock_rolls_everything_back() {
        // Adjust in place: a delete-then-insert in one transaction lets Hibernate
        // order the insert first and collide with the (variant, warehouse) unique key.
        jdbc.update("UPDATE stock_level SET quantity_on_hand = 1 WHERE variant_id = ? AND warehouse_id = ?",
            variant, kolkataDc);

        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 5);

        assertThatThrownBy(() -> placement.place(orderTo(cart.id(), "19")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("no longer available");

        // No half-order, no orphan consignment, no burnt invoice number
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customer_order", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM consignment", Integer.class)).isZero();
        assertThat(inventory.available(variant, kolkataDc))
            .as("the failed reservation must be released")
            .isEqualTo(1);
    }

    @Test
    @DisplayName("placing an order emits exactly one OrderPlaced event")
    void emits_order_placed() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView order = placement.place(orderTo(cart.id(), "19"));

        assertThat(outbox.findByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", order.id()))
            .singleElement()
            .satisfies(e -> {
                assertThat(e.getEventType()).isEqualTo("OrderPlaced");
                assertThat(e.getPayload()).contains(order.orderNumber());
                assertThat(e.isProcessed()).isFalse();
            });
    }

    @Test
    @DisplayName("the order is a snapshot: deleting the product does not alter it")
    void order_is_an_immutable_snapshot() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView order = placement.place(orderTo(cart.id(), "19"));

        jdbc.update("DELETE FROM product WHERE id = ?", product);

        assertThat(jdbc.queryForObject(
            "SELECT sku FROM order_entry WHERE order_id = ?", String.class, order.id()))
            .as("the line keeps its own copy of the SKU")
            .isEqualTo("KURTA-001-NAVY-M");
        assertThat(jdbc.queryForObject(
            "SELECT base_unit_price FROM order_entry WHERE order_id = ?", BigDecimal.class, order.id()))
            .isEqualByComparingTo("1500.0000");
    }

    @Test
    @DisplayName("a cart cannot be ordered twice")
    void cart_is_single_use() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        placement.place(orderTo(cart.id(), "19"));

        assertThatThrownBy(() -> placement.place(orderTo(cart.id(), "19")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already ORDERED");
    }

    @Test
    @DisplayName("an empty cart cannot be placed")
    void empty_cart_is_refused() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        assertThatThrownBy(() -> placement.place(orderTo(cart.id(), "19")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("empty order");
    }

    @Test
    @DisplayName("an invalid GST state code is refused")
    void unknown_state_is_refused() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);

        // '28' is the superseded undivided Andhra Pradesh code, marked inactive
        assertThatThrownBy(() -> placement.place(orderTo(cart.id(), "28")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not an active GST state code");
    }

    @Test
    @DisplayName("a warehouse with no GST registration cannot dispatch")
    void unregistered_origin_is_refused() {
        tx.executeWithoutResult(s ->
            jdbc.update("UPDATE warehouse SET gst_registration_id = NULL WHERE id = ?", kolkataDc));

        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);

        assertThatThrownBy(() -> placement.place(orderTo(cart.id(), "19")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("no GST registration");
    }

    private String currentFy() {
        return com.fashion.commerce.billing.api.FinancialYear.of(java.time.LocalDate.now());
    }
}
