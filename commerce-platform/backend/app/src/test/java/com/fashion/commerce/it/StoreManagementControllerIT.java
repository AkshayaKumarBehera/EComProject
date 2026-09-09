package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP-level proof of the Store Management Phase-1 and Phase-2 slices:
 * Website and StoreLocation CRUD nested under a Store, the STORE_MANAGER
 * role's access, optimistic-locking conflicts, and activation validation
 * (Phase 1), plus multi-domain management, language/currency assignment,
 * and per-website catalog visibility (Phase 2) — the same split
 * MediaAdminControllerIT keeps between service-level and HTTP-level tests.
 */
@AutoConfigureMockMvc
class StoreManagementControllerIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token, Object body)
            throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    UUID storeId;

    @BeforeEach
    void aStore() {
        storeId = fixtures.store("IN-WEB-MGMT");
    }

    @Test
    @DisplayName("a merchandiser cannot manage a website, only a STORE_MANAGER or ADMIN can")
    void merchandiser_is_refused() throws Exception {
        String merch = token("merch-store@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), merch,
                websiteRequest("in-web-mgmt-site", "kala-mgmt.example.com")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a STORE_MANAGER can create, fetch, and update a website end to end")
    void store_manager_full_website_lifecycle() throws Exception {
        String manager = token("store-manager@example.com", StaffRoles.STORE_MANAGER);

        String createResponse = mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), manager,
                websiteRequest("in-web-mgmt-site", "kala-mgmt.example.com")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andReturn().getResponse().getContentAsString();
        UUID websiteId = UUID.fromString(json.readTree(createResponse).get("id").asText());
        long version = json.readTree(createResponse).get("rowVersion").asLong();

        mvc.perform(get("/admin/v1/websites/" + websiteId).header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.domain").value("kala-mgmt.example.com"));

        mvc.perform(as(put("/admin/v1/websites/" + websiteId), manager,
                updateRequest(version, "Renamed Storefront", "kala-mgmt.example.com")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Renamed Storefront"));

        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/status"), manager,
                Map.of("status", "ACTIVE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("a stale expected version on a website update is rejected with a conflict")
    void stale_version_is_rejected() throws Exception {
        String manager = token("store-manager-conflict@example.com", StaffRoles.STORE_MANAGER);

        String createResponse = mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), manager,
                websiteRequest("in-web-conflict-site", "kala-conflict.example.com")))
            .andReturn().getResponse().getContentAsString();
        UUID websiteId = UUID.fromString(json.readTree(createResponse).get("id").asText());

        mvc.perform(as(put("/admin/v1/websites/" + websiteId), manager,
                updateRequest(999, "Renamed Storefront", "kala-conflict.example.com")))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a duplicate website domain is refused, not silently accepted")
    void duplicate_domain_is_refused() throws Exception {
        String manager = token("store-manager-dup@example.com", StaffRoles.STORE_MANAGER);

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), manager,
                websiteRequest("in-web-dup-1", "kala-dup.example.com")))
            .andExpect(status().isOk());

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), manager,
                websiteRequest("in-web-dup-2", "kala-dup.example.com")))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a store's first location becomes primary automatically, and locations round-trip over HTTP")
    void store_location_lifecycle() throws Exception {
        String manager = token("store-manager-loc@example.com", StaffRoles.STORE_MANAGER);

        String createResponse = mvc.perform(as(post("/admin/v1/stores/" + storeId + "/locations"), manager,
                Map.of("code", "BLR-01", "name", "Flagship", "addressLine1", "12 MG Road",
                       "city", "Bengaluru", "country", "IN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.primary").value(true))
            .andReturn().getResponse().getContentAsString();
        UUID locationId = UUID.fromString(json.readTree(createResponse).get("id").asText());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/locations").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(locationId.toString()));
    }

    // ------------------------------------------------------- Phase 2: domains

    @Test
    @DisplayName("a website's second domain is added non-primary, then can be promoted, demoting the first")
    void domain_lifecycle() throws Exception {
        String manager = token("store-manager-domain@example.com", StaffRoles.STORE_MANAGER);
        UUID websiteId = createWebsite(manager, "in-web-domain-site", "kala-domain.example.com");

        String addResponse = mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/domains"), manager,
                Map.of("domain", "kala-domain-alt.example.com")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.primary").value(false))
            .andReturn().getResponse().getContentAsString();
        UUID altDomainId = UUID.fromString(json.readTree(addResponse).get("id").asText());

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/domains").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/domains/" + altDomainId + "/primary"),
                manager, Map.of()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.primary").value(true));

        mvc.perform(get("/admin/v1/websites/" + websiteId).header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.domain").value("kala-domain-alt.example.com"));

        mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/domains/" + altDomainId + "/verify"),
                manager, Map.of()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verified").value(true));
    }

    @Test
    @DisplayName("a website's only domain cannot be removed")
    void cannot_remove_only_domain() throws Exception {
        String manager = token("store-manager-domain-only@example.com", StaffRoles.STORE_MANAGER);
        UUID websiteId = createWebsite(manager, "in-web-domain-only", "kala-domain-only.example.com");

        String listResponse = mvc.perform(get("/admin/v1/websites/" + websiteId + "/domains")
                .header("Authorization", "Bearer " + manager))
            .andReturn().getResponse().getContentAsString();
        UUID domainId = UUID.fromString(json.readTree(listResponse).get(0).get("id").asText());

        mvc.perform(delete("/admin/v1/websites/" + websiteId + "/domains/" + domainId)
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isUnprocessableEntity());
    }

    // ------------------------------------------------ Phase 2: languages/currencies

    @Test
    @DisplayName("a website's languages and currencies round-trip, with the default protected from removal")
    void language_and_currency_lifecycle() throws Exception {
        String manager = token("store-manager-locale@example.com", StaffRoles.STORE_MANAGER);
        UUID websiteId = createWebsite(manager, "in-web-locale-site", "kala-locale.example.com");

        mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/languages"), manager, Map.of("locale", "en-IN")))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/websites/" + websiteId + "/languages").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.locale == 'en-IN')]").exists());

        mvc.perform(patch("/admin/v1/websites/" + websiteId + "/languages/en-IN/default")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());

        mvc.perform(delete("/admin/v1/websites/" + websiteId + "/languages/en-IN")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isUnprocessableEntity());

        mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/currencies"), manager, Map.of("currency", "INR")))
            .andExpect(status().isOk());
        mvc.perform(patch("/admin/v1/websites/" + websiteId + "/currencies/INR/default")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());
        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/currencies/INR/enabled"), manager,
                Map.of("enabled", false)))
            .andExpect(status().isUnprocessableEntity());
    }

    // --------------------------------------------------------- Phase 2: catalog

    @Test
    @DisplayName("a product can be published to and unpublished from a website's own catalog")
    void website_catalog_publish_lifecycle() throws Exception {
        String manager = token("store-manager-catalog@example.com", StaffRoles.STORE_MANAGER);
        UUID websiteId = createWebsite(manager, "in-web-catalog-site", "kala-catalog.example.com");
        fixtures.product("WEB-CATALOG-001");

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/products").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.code == 'WEB-CATALOG-001')].visible").value(false));

        mvc.perform(post("/admin/v1/websites/" + websiteId + "/products/WEB-CATALOG-001/publish")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/products").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.code == 'WEB-CATALOG-001')].visible").value(true));

        mvc.perform(post("/admin/v1/websites/" + websiteId + "/products/WEB-CATALOG-001/unpublish")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/products").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.code == 'WEB-CATALOG-001')].visible").value(false));
    }

    // -------------------------------------------------------------- Phase 3

    @Test
    @DisplayName("a store's first channel becomes primary automatically, and channels round-trip over HTTP")
    void channel_lifecycle() throws Exception {
        String manager = token("store-manager-channel@example.com", StaffRoles.STORE_MANAGER);

        String createResponse = mvc.perform(as(post("/admin/v1/stores/" + storeId + "/channels"), manager,
                Map.of("code", "MARKETPLACE-1", "name", "Flipkart", "channelType", "MARKETPLACE",
                       "customerFacing", true)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.primary").value(true))
            .andReturn().getResponse().getContentAsString();
        UUID channelId = UUID.fromString(json.readTree(createResponse).get("id").asText());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/channels").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(channelId.toString()));

        mvc.perform(as(patch("/admin/v1/stores/" + storeId + "/channels/" + channelId + "/status"), manager,
                Map.of("status", "INACTIVE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    @DisplayName("a duplicate channel code within the same store is refused")
    void duplicate_channel_code_is_refused() throws Exception {
        String manager = token("store-manager-channel-dup@example.com", StaffRoles.STORE_MANAGER);
        Map<String, Object> request = Map.of("code", "DUP-1", "name", "Kiosk", "channelType", "KIOSK",
            "customerFacing", true);

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/channels"), manager, request))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/channels"), manager, request))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a warehouse can be assigned to a store, reprioritized, and unassigned")
    void warehouse_assignment_lifecycle() throws Exception {
        String manager = token("store-manager-warehouse@example.com", StaffRoles.STORE_MANAGER);
        UUID warehouseId = fixtures.warehouse("WH-STORE-MGMT");

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/warehouses"), manager,
                Map.of("warehouseId", warehouseId.toString())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.warehouseCode").value("WH-STORE-MGMT"));

        mvc.perform(as(post("/admin/v1/stores/" + storeId + "/warehouses"), manager,
                Map.of("warehouseId", warehouseId.toString())))
            .andExpect(status().isConflict());

        mvc.perform(as(patch("/admin/v1/stores/" + storeId + "/warehouses/" + warehouseId + "/priority"), manager,
                Map.of("priority", 10)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priority").value(10));

        mvc.perform(delete("/admin/v1/stores/" + storeId + "/warehouses/" + warehouseId)
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/warehouses").header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("a website's first payment and delivery method become default automatically")
    void payment_and_delivery_method_lifecycle() throws Exception {
        String manager = token("store-manager-commerce@example.com", StaffRoles.STORE_MANAGER);
        UUID websiteId = createWebsite(manager, "in-web-commerce-site", "kala-commerce.example.com");

        UUID legalEntityId = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name) VALUES ('KALA-COMMERCE','Kala Commerce') RETURNING id",
            UUID.class);
        UUID merchantAccountId = jdbc.queryForObject("""
            INSERT INTO merchant_account (legal_entity_id, gateway, merchant_id) VALUES (?, 'RAZORPAY', 'MID-1')
            RETURNING id
            """, UUID.class, legalEntityId);
        UUID deliveryModeId = jdbc.queryForObject(
            "INSERT INTO delivery_mode (code) VALUES ('standard-commerce') RETURNING id", UUID.class);

        String paymentResponse = mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/payment-methods"),
                manager, Map.of("merchantAccountId", merchantAccountId.toString())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isDefault").value(true))
            .andReturn().getResponse().getContentAsString();
        UUID paymentMethodId = UUID.fromString(json.readTree(paymentResponse).get("id").asText());

        mvc.perform(as(patch("/admin/v1/websites/" + websiteId + "/payment-methods/" + paymentMethodId + "/enabled"),
                manager, Map.of("enabled", false)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false));

        String deliveryResponse = mvc.perform(as(post("/admin/v1/websites/" + websiteId + "/delivery-methods"),
                manager, Map.of("deliveryModeId", deliveryModeId.toString())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isDefault").value(true))
            .andReturn().getResponse().getContentAsString();
        UUID deliveryMethodId = UUID.fromString(json.readTree(deliveryResponse).get("id").asText());

        mvc.perform(delete("/admin/v1/websites/" + websiteId + "/delivery-methods/" + deliveryMethodId)
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/websites/" + websiteId + "/delivery-methods")
                .header("Authorization", "Bearer " + manager))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    // -------------------------------------------------------------- Phase 4

    @Test
    @DisplayName("a promotion can be assigned to and unassigned from a store, from the store's own side")
    void promotion_assignment_lifecycle() throws Exception {
        String admin = token("store-manager-promo@example.com", StaffRoles.ADMIN);

        Map<String, Object> details = new java.util.HashMap<>();
        details.put("name", "Store Assignment Promo");
        details.put("priority", 100);
        details.put("excludeFromDisplay", false);
        details.put("storeIds", List.of());
        details.put("mechanic", Map.of("amountOff", 100, "freeDelivery", false));
        mvc.perform(as(post("/admin/v1/promotions"), admin,
                Map.of("code", "STORE-ASSIGN-PROMO", "details", details)))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/promotions/available")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code == 'STORE-ASSIGN-PROMO')]").exists());

        mvc.perform(post("/admin/v1/stores/" + storeId + "/promotions/STORE-ASSIGN-PROMO")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/promotions").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code == 'STORE-ASSIGN-PROMO')]").exists());

        mvc.perform(get("/admin/v1/promotions/STORE-ASSIGN-PROMO").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeIds[0]").value(storeId.toString()));

        mvc.perform(delete("/admin/v1/stores/" + storeId + "/promotions/STORE-ASSIGN-PROMO")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/stores/" + storeId + "/promotions").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    // -------------------------------------------------------------- Phase 5

    @Test
    @DisplayName("a store's tax configuration round-trips, and a stale version is rejected")
    void tax_configuration_lifecycle() throws Exception {
        String admin = token("store-tax@example.com", StaffRoles.ADMIN);
        String storeResponse = mvc.perform(get("/admin/v1/stores/IN-WEB-MGMT")
                .header("Authorization", "Bearer " + admin))
            .andReturn().getResponse().getContentAsString();
        long version = json.readTree(storeResponse).get("rowVersion").asLong();

        mvc.perform(as(put("/admin/v1/stores/IN-WEB-MGMT/tax"), admin,
                Map.of("netPricing", true, "externalTaxEnabled", false, "taxEstimationEnabled", true,
                       "expectedVersion", version)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.taxConfiguration.netPricing").value(true))
            .andExpect(jsonPath("$.taxConfiguration.taxEstimationEnabled").value(true));

        mvc.perform(as(put("/admin/v1/stores/IN-WEB-MGMT/tax"), admin,
                Map.of("netPricing", false, "externalTaxEnabled", false, "taxEstimationEnabled", false,
                       "expectedVersion", version)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a store's checkout/fulfilment configuration round-trips")
    void store_configuration_lifecycle() throws Exception {
        String admin = token("store-config@example.com", StaffRoles.ADMIN);
        String storeResponse = mvc.perform(get("/admin/v1/stores/IN-WEB-MGMT")
                .header("Authorization", "Bearer " + admin))
            .andReturn().getResponse().getContentAsString();
        long version = json.readTree(storeResponse).get("rowVersion").asLong();

        Map<String, Object> request = new java.util.HashMap<>();
        request.put("orderProcessCode", "default-order-process");
        request.put("returnProcessCode", "default-return-process");
        request.put("codEnabled", false);
        request.put("codSurcharge", 25);
        request.put("codMaxOrderValue", 5000);
        request.put("customerAllowedToIgnoreSuggestions", true);
        request.put("captchaCheckEnabled", true);
        request.put("expressCheckoutEnabled", true);
        request.put("checkoutFlowGroup", null);
        request.put("pickupInStoreMode", "ENABLED");
        request.put("requestedRetrievalDateEnabled", true);
        request.put("expectedVersion", version);

        mvc.perform(as(put("/admin/v1/stores/IN-WEB-MGMT/configuration"), admin, request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configuration.codEnabled").value(false))
            .andExpect(jsonPath("$.configuration.pickupInStoreMode").value("ENABLED"))
            .andExpect(jsonPath("$.configuration.requestedRetrievalDateEnabled").value(true));
    }

    private UUID createWebsite(String manager, String code, String domain) throws Exception {
        String createResponse = mvc.perform(as(post("/admin/v1/stores/" + storeId + "/websites"), manager,
                websiteRequest(code, domain)))
            .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(createResponse).get("id").asText());
    }

    private Map<String, Object> websiteRequest(String code, String domain) {
        Map<String, Object> request = new java.util.HashMap<>();
        request.put("code", code);
        request.put("name", "Kalā Storefront");
        request.put("domain", domain);
        request.put("baseUrl", "https://" + domain);
        request.put("defaultLocale", "en-IN");
        request.put("defaultCurrency", "INR");
        request.put("country", "IN");
        request.put("checkoutEnabled", true);
        request.put("guestCheckoutEnabled", true);
        request.put("customerRegistrationEnabled", true);
        return request;
    }

    private Map<String, Object> updateRequest(long expectedVersion, String name, String domain) {
        Map<String, Object> request = new java.util.HashMap<>();
        request.put("expectedVersion", expectedVersion);
        request.put("name", name);
        request.put("domain", domain);
        request.put("baseUrl", "https://" + domain);
        request.put("defaultLocale", "en-IN");
        request.put("defaultCurrency", "INR");
        request.put("country", "IN");
        request.put("checkoutEnabled", true);
        request.put("guestCheckoutEnabled", true);
        request.put("customerRegistrationEnabled", true);
        return request;
    }
}
