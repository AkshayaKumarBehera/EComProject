package com.fashion.commerce.it;

import com.fashion.commerce.billing.domain.GstRegistration;
import com.fashion.commerce.billing.domain.LegalEntity;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.LegalEntityRepository;
import com.fashion.commerce.inventory.domain.StockLevel;
import com.fashion.commerce.inventory.persistence.StockLevelRepository;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.domain.TaxRate;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.pricing.persistence.TaxRateRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The order detail screen behind the admin list, and the one direct-refund
 * escape hatch outside the Returns flow.
 */
@AutoConfigureMockMvc
class OrderAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService fulfilment;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired com.fashion.commerce.payment.api.PaymentService payments;
    @Autowired PriceRowRepository prices;
    @Autowired TaxRateRepository taxRates;
    @Autowired StockLevelRepository stock;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId, product, variant, warehouse;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");

        UUID taxClass = fixtures.taxClass("GST-APPAREL");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        tx.executeWithoutResult(s -> {
            Instant from = Instant.now().minus(365, ChronoUnit.DAYS);
            taxRates.save(new TaxRate(taxClass, new BigDecimal("0.0500"), BigDecimal.ZERO, from));
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500")));
        });

        LegalEntity brand = tx.execute(s ->
            entities.save(new LegalEntity("BRAND-A", "Brand A Retail Pvt Ltd").pan("AAACI1195H")));
        UUID registration = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(brand.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());

        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);
        tx.executeWithoutResult(s -> stock.save(new StockLevel(variant, warehouse, 50)));

        jdbc.update("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id)
            VALUES (?, 'stub', 'acct_test') ON CONFLICT DO NOTHING
            """, brand.getId());
        jdbc.update("""
            INSERT INTO store_merchant_account (store_id, merchant_account_id, priority)
            VALUES (?, (SELECT id FROM merchant_account WHERE merchant_id = 'acct_test'), 0)
            ON CONFLICT (store_id, merchant_account_id) DO NOTHING
            """, storeId);

        jdbc.update("INSERT INTO delivery_mode (code, active) VALUES ('standard', true) "
                  + "ON CONFLICT (code) DO NOTHING");
        jdbc.update("""
            INSERT INTO delivery_cost (store_id, delivery_mode_id, currency, min_order_value, cost)
            SELECT ?, id, 'INR', 0, 99 FROM delivery_mode WHERE code = 'standard'
            ON CONFLICT DO NOTHING
            """, storeId);
    }

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, PASSWORD));
        return tokens.accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    /** A paid, captured order — money actually moved, so a refund has something to reverse. */
    private OrderView paidOrder() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        carts.setDeliveryMode(cart.id(), "standard");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        OrderView order = tx.execute(s -> placement.place(new PlaceOrderCommand(
            cart.id(), "Ananya Sen", "9800000000", "12 Park Street", null,
            "Kolkata", "19", "700016", "ananya@example.com", null)));

        var authorised = tx.execute(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));
        tx.executeWithoutResult(s -> payments.capture(authorised.transactionId()));
        return order;
    }

    /** Authorised but never captured — the only state a cancellable order's payment can be in. */
    private OrderView authorizedOrder() {
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        carts.setDeliveryMode(cart.id(), "standard");
        carts.setPaymentMethod(cart.id(), "PREPAID");

        OrderView order = tx.execute(s -> placement.place(new PlaceOrderCommand(
            cart.id(), "Ananya Sen", "9800000000", "12 Park Street", null,
            "Kolkata", "19", "700016", "ananya@example.com", null)));

        tx.executeWithoutResult(s -> payments.authorize(order.id(), storeId, "CARD",
            order.grandTotal(), "INR"));
        return order;
    }

    @Test
    @DisplayName("the detail screen shows lines, consignments and the payment ledger together")
    void order_detail_composes_lines_consignments_and_payment() throws Exception {
        OrderView order = paidOrder();
        String cs = token("cs@example.com", StaffRoles.CUSTOMER_SERVICE);

        mvc.perform(get("/admin/v1/orders/" + order.orderNumber())
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.order.orderNumber").value(order.orderNumber()))
            .andExpect(jsonPath("$.order.lines[0].sku").value("KURTA-001-M"))
            .andExpect(jsonPath("$.order.consignments[0].status").exists())
            .andExpect(jsonPath("$.payment.status").value("CAPTURED"))
            .andExpect(jsonPath("$.payment.capturedAmount").value(order.grandTotal().doubleValue()));
    }

    @Test
    @DisplayName("an unknown order number is a 404")
    void unknown_order_number_is_not_found() throws Exception {
        mvc.perform(get("/admin/v1/orders/NO-SUCH-ORDER")
                .header("Authorization", "Bearer " + token("cs2@example.com", StaffRoles.CUSTOMER_SERVICE)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an admin issues a direct refund and it reaches the ledger")
    void admin_issues_a_direct_refund() throws Exception {
        OrderView order = paidOrder();
        String admin = token("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(as(post("/admin/v1/orders/" + order.orderNumber() + "/refund"), admin,
                Map.of("amount", "100")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refundedAmount").value(100.0));

        assertThat(jdbc.queryForList(
            "SELECT staff_email FROM staff_audit WHERE action = 'ORDER_REFUNDED'"))
            .singleElement()
            .satisfies(row -> assertThat(row).containsEntry("staff_email", "admin@example.com"));
    }

    @Test
    @DisplayName("customer service cannot issue a direct refund")
    void customer_service_cannot_refund_directly() throws Exception {
        OrderView order = paidOrder();
        mvc.perform(as(post("/admin/v1/orders/" + order.orderNumber() + "/refund"),
                token("cs3@example.com", StaffRoles.CUSTOMER_SERVICE), Map.of("amount", "100")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an admin cancels an order before pickup, releasing stock and voiding the authorization")
    void admin_cancels_a_placed_order() throws Exception {
        OrderView order = authorizedOrder();
        dispatcher.drain();
        String admin = token("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(post("/admin/v1/orders/" + order.orderNumber() + "/cancel")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/orders/" + order.orderNumber())
                .header("Authorization", "Bearer " + admin))
            .andExpect(jsonPath("$.order.status").value("CANCELLED"))
            .andExpect(jsonPath("$.payment.status").value("VOIDED"));

        // The reservation is genuinely released now. This used to be
        // unassertable: placement reserved stock before the order was
        // persisted, so every ReservationRef carried a random id nothing could
        // look up, and cancelling released nothing until the TTL sweeper ran.
        assertThat(jdbc.queryForList(
                "SELECT status FROM stock_reservation WHERE reference_type = 'ORDER'"
                + " AND reference_id = ?", order.id()))
            .isNotEmpty()
            .allSatisfy(row -> assertThat(row).containsEntry("status", "RELEASED"));

        assertThat(jdbc.queryForList(
                "SELECT staff_email FROM staff_audit WHERE action = 'ORDER_CANCELLED'"))
            .singleElement()
            .satisfies(row -> assertThat(row).containsEntry("staff_email", "admin@example.com"));
    }

    @Test
    @DisplayName("cancelling after pickup is refused, same as the fulfilment process's own rule")
    void cancelling_after_pickup_is_refused() throws Exception {
        OrderView order = authorizedOrder();
        // The dispatcher drain already carries the process from PLACED to
        // CONFIRMED — authorizing the payment above published its own event,
        // and something already listens for it — so picking up from ALLOCATED
        // here, not PAYMENT_AUTHORIZED again.
        dispatcher.drain();
        UUID processId = fulfilment.startFor(order.id());
        fulfilment.signal(processId, FulfilmentSignal.of("ALLOCATED", "a1"));
        fulfilment.signal(processId, FulfilmentSignal.of("PICKED", "k1"));

        mvc.perform(post("/admin/v1/orders/" + order.orderNumber() + "/cancel")
                .header("Authorization", "Bearer " + token("admin2@example.com", StaffRoles.ADMIN)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("an unauthenticated request is challenged")
    void anonymous_is_challenged() throws Exception {
        mvc.perform(get("/admin/v1/orders"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"));
    }
}
