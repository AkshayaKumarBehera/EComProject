package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Dispatch over HTTP, and the partner callbacks that are the only way an order
 * reaches DELIVERED.
 *
 * <p>The owned-DC path is the one exercised end to end here because it is the
 * one with no external call: a 3PL or vendor dispatch needs a listening
 * endpoint, and asserting what those adapters do with a partner's answer —
 * including the answers a healthy partner never gives — belongs in
 * {@code FulfilmentDispatcherTest}, where the transport is mocked. What this
 * covers instead is everything around the adapters: the state guard, the
 * consignment stamping, idempotency, role enforcement, and the callback path.
 */
@AutoConfigureMockMvc
class FulfilmentDispatchIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired FulfilmentProcessService processes;
    @Autowired PriceRowRepository prices;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId, orderId;
    String orderNumber, consignmentCode;

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    @BeforeEach
    void placedAndPaidOrder() {
        storeId = fixtures.store("IN-WEB");
        fixtures.paymentRoute(storeId);
        UUID product = fixtures.product("KURTA-001");
        UUID variant = fixtures.variant(product, "KURTA-001-NAVY-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))));

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('BRAND-A','Brand A') RETURNING id",
            UUID.class);
        UUID registration = jdbc.queryForObject(
            "INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,"
            + " invoice_series_prefix) VALUES (?,'19','West Bengal','19AAACI1195H1ZS','WB')"
            + " RETURNING id", UUID.class, entity);
        UUID warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)",
            storeId, warehouse);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)"
            + " VALUES (?,?,50)", variant, warehouse);

        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView order = placement.place(new PlaceOrderCommand(cart.id(), "Ananya Sen", "9800000001",
            "12 Park Street", null, "Kolkata", "19", "700016", "guest@example.com", null));
        orderId = order.id();
        orderNumber = order.orderNumber();
        consignmentCode = order.consignments().getFirst().code();

        // Dispatch is only offered once the money is secured — the guard under
        // test below depends on the order actually being CONFIRMED.
        processes.signal(processes.startFor(orderId),
            FulfilmentSignal.of("PAYMENT_AUTHORIZED", "pay-" + orderNumber));
    }

    private String dispatchUrl() {
        return "/admin/v1/orders/" + orderNumber + "/consignments/" + consignmentCode + "/dispatch";
    }

    // ------------------------------------------------------------ owned DC

    @Test
    @DisplayName("an owned-DC dispatch records the operator's carrier and ships the order")
    void owned_dc_dispatch_ships_the_order() throws Exception {
        String operator = token("wh-op@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(post(dispatchUrl()), operator, Map.of("carrier", "BlueDart", "trackingId", "BD777")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fulfilmentMode").value("OWNED_DC"))
            .andExpect(jsonPath("$.carrier").value("BlueDart"))
            .andExpect(jsonPath("$.trackingId").value("BD777"))
            // An owned site has no counterparty, so no partner is named.
            .andExpect(jsonPath("$.partnerCode").doesNotExist());

        Map<String, Object> row = jdbc.queryForMap(
            "SELECT fulfilment_mode, carrier, tracking_id, dispatched_at, partner_reference"
            + " FROM consignment WHERE code = ?", consignmentCode);
        assertThat(row.get("fulfilment_mode")).isEqualTo("OWNED_DC");
        assertThat(row.get("carrier")).isEqualTo("BlueDart");
        assertThat(row.get("dispatched_at")).isNotNull();
        assertThat(row.get("partner_reference")).isEqualTo("PL-" + consignmentCode);

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.SHIPPED);
    }

    @Test
    @DisplayName("dispatching without a carrier is refused — an untrackable parcel is not dispatched")
    void owned_dc_without_carrier_is_refused() throws Exception {
        String operator = token("wh-nocarrier@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(post(dispatchUrl()), operator, Map.of()))
            .andExpect(status().isUnprocessableEntity());

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.CONFIRMED);
    }

    @Test
    @DisplayName("a second dispatch of the same parcel is a conflict, not a second shipment")
    void dispatching_twice_is_refused() throws Exception {
        String operator = token("wh-twice@example.com", StaffRoles.INVENTORY);
        Map<String, Object> body = Map.of("carrier", "BlueDart", "trackingId", "BD1");

        mvc.perform(as(post(dispatchUrl()), operator, body)).andExpect(status().isOk());
        mvc.perform(as(post(dispatchUrl()), operator, body)).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("an unpaid order cannot be dispatched — no goods leave before the money is secured")
    void unpaid_order_cannot_be_dispatched() throws Exception {
        String operator = token("wh-unpaid@example.com", StaffRoles.INVENTORY);

        // A fresh order that never received PAYMENT_AUTHORIZED.
        UUID product = fixtures.product("KURTA-002");
        UUID variant = fixtures.variant(product, "KURTA-002-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("900"))));
        UUID warehouse = jdbc.queryForObject("SELECT id FROM warehouse WHERE code = 'KOL-DC'", UUID.class);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand)"
            + " VALUES (?,?,10)", variant, warehouse);
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView unpaid = placement.place(new PlaceOrderCommand(cart.id(), "Ravi K", "9800000002",
            "5 Camac Street", null, "Kolkata", "19", "700017", "guest2@example.com", null));

        mvc.perform(as(post("/admin/v1/orders/" + unpaid.orderNumber() + "/consignments/"
                + unpaid.consignments().getFirst().code() + "/dispatch"), operator,
                Map.of("carrier", "BlueDart")))
            .andExpect(status().isUnprocessableEntity());
    }

    // --------------------------------------------------------------- roles

    @Test
    @DisplayName("customer service can read orders but cannot ship one")
    void customer_service_cannot_dispatch() throws Exception {
        String support = token("cs-dispatch@example.com", StaffRoles.CUSTOMER_SERVICE);

        mvc.perform(as(post(dispatchUrl()), support, Map.of("carrier", "BlueDart")))
            .andExpect(status().isForbidden());
    }

    // ----------------------------------------------------------- callbacks

    @Test
    @DisplayName("a partner's delivered callback is what finally closes the loop — no token needed")
    void delivered_callback_advances_the_order() throws Exception {
        String operator = token("wh-callback@example.com", StaffRoles.INVENTORY);
        mvc.perform(as(post(dispatchUrl()), operator, Map.of("carrier", "BlueDart", "trackingId", "BD2")))
            .andExpect(status().isOk());

        mvc.perform(post("/webhooks/fulfilment/delivered")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("consignmentCode", consignmentCode))))
            .andExpect(status().isOk());

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.DELIVERED);
        assertThat(jdbc.queryForObject(
            "SELECT delivered_at FROM consignment WHERE code = ?", java.sql.Timestamp.class,
            consignmentCode)).isNotNull();
    }

    @Test
    @DisplayName("a repeated delivered callback is a no-op, not an error — every partner resends")
    void duplicate_callback_is_harmless() throws Exception {
        String operator = token("wh-dupe@example.com", StaffRoles.INVENTORY);
        mvc.perform(as(post(dispatchUrl()), operator, Map.of("carrier", "BlueDart", "trackingId", "BD3")))
            .andExpect(status().isOk());

        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/webhooks/fulfilment/delivered")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("consignmentCode", consignmentCode))))
                .andExpect(status().isOk());
        }
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.DELIVERED);
    }

    @Test
    @DisplayName("a callback for a parcel we never dispatched is surfaced, not silently accepted")
    void callback_for_undispatched_parcel_is_refused() throws Exception {
        mvc.perform(post("/webhooks/fulfilment/shipped")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                    Map.of("consignmentCode", consignmentCode, "carrier", "Ghost"))))
            .andExpect(status().isUnprocessableEntity());
    }

    // --------------------------------- SAP-parity: PARTIAL / CANCEL / WAITING

    private String processStatus() {
        return jdbc.queryForObject(
            "SELECT status FROM fulfilment_process WHERE order_id = ?", String.class, orderId);
    }

    private String backOrderCode() {
        return jdbc.queryForObject(
            "SELECT code FROM consignment WHERE order_id = ? AND code <> ?",
            String.class, orderId, consignmentCode);
    }

    private void dispatchOriginal(String operator, String tracking) throws Exception {
        mvc.perform(as(post(dispatchUrl()), operator, Map.of("carrier", "BlueDart", "trackingId", tracking)))
            .andExpect(status().isOk());
    }

    /**
     * Reproduces the window a PARTIAL or CANCEL actually arrives in: the source
     * has the parcel but has not reported it out. An owned-DC dispatch reaches
     * SHIPPED immediately (it is one act), so the window has to be re-created
     * rather than waited for — a 3PL or vendor sits here on its own.
     */
    private void rewindToInFlight() {
        jdbc.update("UPDATE consignment SET status = 'SENT_TO_WAREHOUSE', shipped_at = NULL"
            + " WHERE code = ?", consignmentCode);
        jdbc.update("UPDATE fulfilment_process SET current_state = 'CONFIRMED', status = 'RUNNING'"
            + " WHERE order_id = ?", orderId);
    }

    private void reportPartial(int shortfall) throws Exception {
        mvc.perform(post("/webhooks/fulfilment/partial")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "consignmentCode", consignmentCode,
                    "carrier", "BlueDart",
                    "shortfalls", List.of(Map.of("sku", "KURTA-001-NAVY-M", "shortfall", shortfall))))))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a partial fulfilment back-orders the shortfall and does not ship the order")
    void partial_creates_a_back_order() throws Exception {
        dispatchOriginal(token("wh-partial@example.com", StaffRoles.INVENTORY), "BD9");
        rewindToInFlight();
        reportPartial(1);

        Map<String, Object> backOrder = jdbc.queryForMap(
            "SELECT warehouse_id, status FROM consignment WHERE order_id = ? AND code <> ?",
            orderId, consignmentCode);
        assertThat(backOrder.get("warehouse_id")).isNull();
        assertThat(backOrder.get("status")).isEqualTo("PENDING");

        // Part of this order is still owed, so it has not shipped — and the
        // process is parked rather than looking like nobody has touched it.
        assertThat(processes.currentState(orderId)).contains(FulfilmentState.CONFIRMED);
        assertThat(processStatus()).isEqualTo("WAITING");
    }

    @Test
    @DisplayName("a back order must be re-sourced before it can be dispatched, then the order ships")
    void back_order_must_be_sourced_first() throws Exception {
        String operator = token("wh-backorder@example.com", StaffRoles.INVENTORY);
        dispatchOriginal(operator, "BD10");
        rewindToInFlight();
        reportPartial(1);

        String url = "/admin/v1/orders/" + orderNumber + "/consignments/" + backOrderCode();

        mvc.perform(as(post(url + "/dispatch"), operator, Map.of("carrier", "BlueDart")))
            .andExpect(status().isUnprocessableEntity());

        mvc.perform(as(put(url + "/source"), operator, Map.of("warehouseCode", "KOL-DC")))
            .andExpect(status().isOk());

        mvc.perform(as(post(url + "/dispatch"), operator,
                Map.of("carrier", "BlueDart", "trackingId", "BD11")))
            .andExpect(status().isOk());

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.SHIPPED);
        assertThat(processStatus()).isNotEqualTo("WAITING");
    }

    @Test
    @DisplayName("a shortfall naming a SKU the parcel never carried is refused")
    void unknown_shortfall_sku_is_refused() throws Exception {
        dispatchOriginal(token("wh-badsku@example.com", StaffRoles.INVENTORY), "BD12");

        mvc.perform(post("/webhooks/fulfilment/partial")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("consignmentCode", consignmentCode,
                    "shortfalls", List.of(Map.of("sku", "NOT-ON-THIS-PARCEL", "shortfall", 1))))))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("a warehouse cancelling its only parcel cancels the order")
    void cancel_callback_cancels_the_order() throws Exception {
        dispatchOriginal(token("wh-cancel@example.com", StaffRoles.INVENTORY), "BD13");
        rewindToInFlight();

        mvc.perform(post("/webhooks/fulfilment/cancelled")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "consignmentCode", consignmentCode, "reason", "Stock damaged in the aisle"))))
            .andExpect(status().isOk());

        assertThat(processes.currentState(orderId)).contains(FulfilmentState.CANCELLED);
        Map<String, Object> row = jdbc.queryForMap(
            "SELECT status, decline_reason FROM consignment WHERE code = ?", consignmentCode);
        assertThat(row.get("status")).isEqualTo("CANCELLED");
        assertThat(row.get("decline_reason")).isEqualTo("Stock damaged in the aisle");
    }

    @Test
    @DisplayName("a warehouse cannot cancel a parcel that has already shipped — that is a return")
    void cancelling_a_shipped_parcel_is_refused() throws Exception {
        dispatchOriginal(token("wh-latecancel@example.com", StaffRoles.INVENTORY), "BD14");

        mvc.perform(post("/webhooks/fulfilment/cancelled")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("consignmentCode", consignmentCode))))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("an owned DC has nothing to prepare separately — it is a single-step source")
    void owned_dc_rejects_two_phase_dispatch() throws Exception {
        String operator = token("wh-prepare@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(post("/admin/v1/orders/" + orderNumber + "/consignments/"
                + consignmentCode + "/prepare"), operator, Map.of()))
            .andExpect(status().isUnprocessableEntity());
    }

    // ------------------------------------------------------------ partners

    @Test
    @DisplayName("a warehouse cannot be pointed at a partner whose own mode disagrees")
    void partner_mode_must_match_the_site() throws Exception {
        String operator = token("wh-partner@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(post("/admin/v1/fulfilment-partners"), operator, Map.of(
                "code", "ACME-3PL", "name", "Acme Logistics", "mode", "THIRD_PARTY_3PL",
                "endpointUrl", "http://localhost:8080/simulator/v1/3pl", "leadTimeDays", 2)))
            .andExpect(status().isOk());

        // The site is being declared drop-ship, but ACME is a 3PL — dispatching
        // would go out over the wrong contract and fail at their end, not ours.
        mvc.perform(as(put("/admin/v1/fulfilment-partners/assignments/KOL-DC"), operator,
                Map.of("fulfilmentMode", "DROP_SHIP_VENDOR", "partnerCode", "ACME-3PL")))
            .andExpect(status().isUnprocessableEntity());

        mvc.perform(as(put("/admin/v1/fulfilment-partners/assignments/KOL-DC"), operator,
                Map.of("fulfilmentMode", "THIRD_PARTY_3PL", "partnerCode", "ACME-3PL")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fulfilmentMode").value("THIRD_PARTY_3PL"))
            .andExpect(jsonPath("$.fulfilmentPartnerCode").value("ACME-3PL"));
    }

    @Test
    @DisplayName("an owned site cannot name a partner, and a partner site must name one")
    void mode_and_partner_must_agree() throws Exception {
        String operator = token("wh-pairing@example.com", StaffRoles.INVENTORY);

        mvc.perform(as(put("/admin/v1/fulfilment-partners/assignments/KOL-DC"), operator,
                Map.of("fulfilmentMode", "THIRD_PARTY_3PL")))
            .andExpect(status().isUnprocessableEntity());

        mvc.perform(as(post("/admin/v1/fulfilment-partners"), operator, Map.of(
                "code", "VND-1", "name", "Vendor One", "mode", "DROP_SHIP_VENDOR",
                "endpointUrl", "http://localhost:8080/simulator/v1/vendor", "leadTimeDays", 4)))
            .andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/fulfilment-partners/assignments/KOL-DC"), operator,
                Map.of("fulfilmentMode", "OWNED_DC", "partnerCode", "VND-1")))
            .andExpect(status().isUnprocessableEntity());
    }
}
