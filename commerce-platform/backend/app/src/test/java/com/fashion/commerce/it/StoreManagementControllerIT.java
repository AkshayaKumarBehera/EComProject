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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP-level proof of the Store Management Phase-1 slice: Website and
 * StoreLocation CRUD nested under a Store, the STORE_MANAGER role's access,
 * optimistic-locking conflicts, and activation validation — the same split
 * MediaAdminControllerIT keeps between service-level and HTTP-level tests.
 */
@AutoConfigureMockMvc
class StoreManagementControllerIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;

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
