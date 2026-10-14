package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressCommand;
import com.fashion.commerce.user.api.AddressView;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Express checkout: the signed-in customer's default shipping and billing
 * addresses stand in for the address step.
 *
 * <p>What is asserted is the rule, not the plumbing: it is offered exactly when
 * every condition holds, each failure says which one, and — the property that
 * makes it safe — the order goes to the address in the customer's own book, never
 * to one the browser names.
 */
@AutoConfigureMockMvc
class ExpressCheckoutIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PriceRowRepository prices;
    @Autowired AccountService accounts;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, variant;

    @BeforeEach
    void world() {
        storeId = fixtures.store("EXP-STORE");
        UUID product = fixtures.product("EXP-KURTA");
        variant = fixtures.variant(product, "EXP-KURTA-M");
        tx.executeWithoutResult(s ->
            prices.save(PriceRow.forVariant(variant, "INR", new BigDecimal("1500"))));

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name, pan) VALUES ('EXP-ENT','Exp Retail','AAACI1195H') RETURNING id",
            UUID.class);
        UUID registration = jdbc.queryForObject(
            "INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,"
            + " invoice_series_prefix) VALUES (?,'19','West Bengal','19AAACI1195H1ZS','WB') RETURNING id",
            UUID.class, entity);
        UUID warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('EXP-DC','EXP-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?,?)", storeId, warehouse);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand) VALUES (?,?,50)",
            variant, warehouse);
        UUID merchant = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', 'exp-api', true) RETURNING id
            """, UUID.class, entity);
        jdbc.update("INSERT INTO store_merchant_account(store_id, merchant_account_id, priority, active)"
            + " VALUES (?, ?, 0, true)", storeId, merchant);
        jdbc.update("""
            INSERT INTO product_store(product_id, store_id, visible)
            SELECT product_id, ?, true FROM product_variant WHERE id = ?
            """, storeId, variant);
        expressEnabled(true);
    }

    // ---------------------------------------------------------------- helpers

    private void expressEnabled(boolean on) {
        jdbc.update("UPDATE store SET express_checkout_enabled = ? WHERE id = ?", on, storeId);
    }

    private MockHttpServletRequestBuilder inStore(MockHttpServletRequestBuilder builder) {
        return builder.header("X-Store", "EXP-STORE").contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(String content) throws Exception { return json.readTree(content); }

    private String otpFor(String phone) {
        return jdbc.queryForObject("""
            SELECT payload ->> 'code' FROM outbox_event
             WHERE event_type = 'OtpRequested' AND payload ->> 'identifier' = ?
               AND payload ->> 'purpose' = 'REGISTRATION'
             ORDER BY created_at DESC LIMIT 1
            """, String.class, phone);
    }

    private String register(String phone) throws Exception {
        mvc.perform(inStore(post("/auth/register/otp")).content("{\"phone\":\"%s\"}".formatted(phone)))
            .andExpect(status().isAccepted());
        return body(mvc.perform(inStore(post("/auth/register")).content("""
                {"phone":"%s","otp":"%s","email":"%s@example.com","firstName":"Ananya","lastName":"Sen"}"""
                .formatted(phone, otpFor(phone), phone)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private UUID customerId(String phone) {
        return jdbc.queryForObject("SELECT id FROM customer WHERE phone = ?", UUID.class, phone);
    }

    private AddressView save(UUID customer, String line1, String city, String state, String pin,
                             String country, String phone) {
        return tx.execute(s -> accounts.addAddress(customer, new AddressCommand("Saved",
            "Ananya Sen", phone, line1, null, null, city, state, pin, country)));
    }

    /** A customer with two Indian addresses: Kolkata for delivery, Mumbai for billing. */
    private String customerWithDefaults(String phone) throws Exception {
        String token = register(phone);
        UUID customer = customerId(phone);
        AddressView home = save(customer, "12 Park Street", "Kolkata", "West Bengal", "700016", "IN", phone);
        AddressView office = save(customer, "88 Marine Drive", "Mumbai", "Maharashtra", "400020", "IN", phone);
        tx.executeWithoutResult(s -> {
            accounts.setDefaultShipping(customer, home.id());
            accounts.setDefaultBilling(customer, office.id());
        });
        return token;
    }

    private String cart(String token) throws Exception {
        var create = inStore(post("/storefront/v1/carts"));
        if (token != null) create.header("Authorization", "Bearer " + token);
        String cartId = body(mvc.perform(create).andReturn().getResponse().getContentAsString()).get("id").asText();
        var add = inStore(post("/storefront/v1/carts/" + cartId + "/entries"))
            .content("{\"variantId\":\"%s\",\"quantity\":1}".formatted(variant));
        if (token != null) add.header("Authorization", "Bearer " + token);
        mvc.perform(add).andExpect(status().isOk());
        return cartId;
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    private void expectOffer(String token, boolean available, String reason) throws Exception {
        var result = mvc.perform(withToken(inStore(get("/storefront/v1/checkout/express")), token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(available));
        if (reason != null) result.andExpect(jsonPath("$.reason").value(reason));
    }

    // ----------------------------------------------------------- availability

    @Test
    @DisplayName("with the store's flag off, express checkout is not offered, and placing one is refused")
    void flag_off() throws Exception {
        String token = customerWithDefaults("9800000021");
        expressEnabled(false);

        expectOffer(token, false, "NOT_ENABLED");
        mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(token))), token))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("express.unavailable"));
    }

    @Test
    @DisplayName("a guest is asked to sign in: there is no address book to take defaults from")
    void guest() throws Exception {
        expectOffer(null, false, "SIGN_IN_REQUIRED");
        mvc.perform(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(null))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("express.sign_in_required"));
    }

    @Test
    @DisplayName("a customer with no saved address is told a default shipping address is missing")
    void no_default_shipping() throws Exception {
        expectOffer(register("9800000022"), false, "NO_DEFAULT_SHIPPING");
    }

    @Test
    @DisplayName("a default shipping address without a default billing one is not enough")
    void no_default_billing() throws Exception {
        String token = customerWithDefaults("9800000023");
        jdbc.update("UPDATE customer SET default_billing_address_id = NULL WHERE phone = ?", "9800000023");

        mvc.perform(withToken(inStore(get("/storefront/v1/checkout/express")), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(false))
            .andExpect(jsonPath("$.reason").value("NO_DEFAULT_BILLING"))
            .andExpect(jsonPath("$.shipping.line1").value("12 Park Street"));
    }

    @Test
    @DisplayName("a default shipping address in another country than the cart is refused, not shipped abroad")
    void country_mismatch() throws Exception {
        String token = register("9800000024");
        UUID customer = customerId("9800000024");
        save(customer, "8 rue de Rivoli", "Paris", "", "75004", "FR", "+33 1 23 45 67 89");

        // The request's country is India (the store's own), the address France.
        expectOffer(token, false, "COUNTRY_MISMATCH");
    }

    @Test
    @DisplayName("with everything in place, it is offered, naming both addresses")
    void offered() throws Exception {
        String token = customerWithDefaults("9800000025");

        mvc.perform(withToken(inStore(get("/storefront/v1/checkout/express")), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(true))
            .andExpect(jsonPath("$.reason").doesNotExist())
            .andExpect(jsonPath("$.shipping.city").value("Kolkata"))
            .andExpect(jsonPath("$.billing.city").value("Mumbai"));
    }

    // ---------------------------------------------------------------- placing

    @Test
    @DisplayName("placing ships to the default shipping address and records the default billing one")
    void places_with_the_defaults() throws Exception {
        String token = customerWithDefaults("9800000026");

        String placed = mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(token))), token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.shipping.line1").value("12 Park Street"))
            .andExpect(jsonPath("$.shipping.city").value("Kolkata"))
            .andExpect(jsonPath("$.billing.line1").value("88 Marine Drive"))
            .andExpect(jsonPath("$.billing.city").value("Mumbai"))
            .andExpect(jsonPath("$.billing.state").value("Maharashtra"))
            .andReturn().getResponse().getContentAsString();

        var row = jdbc.queryForMap("""
            SELECT ship_state_code, ship_country, bill_line1, bill_postal_code, bill_country, customer_id
              FROM customer_order WHERE order_number = ?""", body(placed).get("orderNumber").asText());
        assertThat(row.get("ship_state_code")).as("India's tax position needs the GST state code").isEqualTo("19");
        assertThat(row.get("ship_country")).isEqualTo("IN");
        assertThat(row.get("bill_line1")).isEqualTo("88 Marine Drive");
        assertThat(row.get("bill_postal_code")).isEqualTo("400020");
        assertThat(row.get("bill_country")).isEqualTo("IN");
        assertThat(row.get("customer_id")).as("the order is the signed-in customer's")
            .isEqualTo(customerId("9800000026"));
    }

    @Test
    @DisplayName("an address in the request is ignored: only the customer's own defaults are used")
    void browser_cannot_choose_the_address() throws Exception {
        String token = customerWithDefaults("9800000027");

        mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders")).content("""
                {"cartId":"%s","line1":"1 Attacker Road","city":"Delhi","shipStateCode":"07",
                 "postalCode":"110001","recipientName":"Someone Else","billingAddressId":"%s"}"""
                .formatted(cart(token), UUID.randomUUID())), token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.shipping.line1").value("12 Park Street"))
            .andExpect(jsonPath("$.shipping.recipientName").value("Ananya Sen"))
            .andExpect(jsonPath("$.billing.line1").value("88 Marine Drive"));
    }

    @Test
    @DisplayName("a customer's express order never uses another customer's defaults")
    void other_customers_defaults_are_not_used() throws Exception {
        String ananya = customerWithDefaults("9800000028");
        String rahul = register("9800000029");
        UUID rahulId = customerId("9800000029");
        AddressView rahulHome = save(rahulId, "5 Lake Road", "Chennai", "Tamil Nadu", "600001", "IN", "9800000029");
        tx.executeWithoutResult(s -> {
            accounts.setDefaultShipping(rahulId, rahulHome.id());
            accounts.setDefaultBilling(rahulId, rahulHome.id());
        });

        mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(rahul))), rahul))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.shipping.city").value("Chennai"));
        assertThat(ananya).isNotEqualTo(rahul);
    }

    @Test
    @DisplayName("an Indian address whose state is not recognised asks for the address to be fixed")
    void unrecognised_state() throws Exception {
        String token = customerWithDefaults("9800000030");
        jdbc.update("UPDATE address SET state = 'Narnia' WHERE customer_id = (SELECT id FROM customer WHERE phone = ?)"
            + " AND city = 'Kolkata'", "9800000030");

        mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(token))), token))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("express.address_unrecognised"));
    }

    @Test
    @DisplayName("an express order is an ordinary order: it can be paid for the usual way")
    void payment_is_still_the_customers_step() throws Exception {
        String token = customerWithDefaults("9800000031");
        String placed = mvc.perform(withToken(inStore(post("/storefront/v1/checkout/express/orders"))
                .content("{\"cartId\":\"%s\"}".formatted(cart(token))), token))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String orderNumber = body(placed).get("orderNumber").asText();

        assertThat(body(placed).get("status").asText()).isEqualTo("PLACED");
        mvc.perform(withToken(inStore(post("/storefront/v1/orders/" + orderNumber + "/payment"))
                .content("{\"methodType\":\"CARD\"}"), token))
            .andExpect(status().isOk());
    }
}
