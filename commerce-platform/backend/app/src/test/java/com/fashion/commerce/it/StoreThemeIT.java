package com.fashion.commerce.it;

import com.fashion.commerce.user.api.AuthTokens;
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

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * One storefront serving several verticals, each with its own visual identity.
 *
 * <p>The path that matters end to end: an operator sets a theme in the
 * back-office, and the storefront's pre-render read returns it. Everything
 * between those two points is configuration rather than code, which is the
 * property worth protecting — a second brand must never require a second build.
 */
@AutoConfigureMockMvc
class StoreThemeIT extends AbstractIntegrationTest {

    private static final String STORE = "IN-THEME";
    /** Sorts before STORE, so it is the default whether or not the flag is set. */
    private static final String DEFAULT_STORE = "IN-DEFAULT";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;

    static final String PASSWORD = "correct-horse-battery";

    @BeforeEach
    void world() {
        fixtures.store(STORE);
        fixtures.store(DEFAULT_STORE);
        jdbc.update("UPDATE store SET is_default = true, url_path = 'main' WHERE code = ?",
            DEFAULT_STORE);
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

    private long version() {
        return jdbc.queryForObject(
            "SELECT row_version FROM store WHERE code = ?", Long.class, STORE);
    }

    private String theme() {
        return jdbc.queryForObject(
            "SELECT theme_code FROM store WHERE code = ?", String.class, STORE);
    }

    /** A full edit that varies only the theme, so each test changes one thing. */
    private Map<String, Object> edit(String themeCode) {
        return Map.of("name", "Theme Store", "country", "IN", "timezone", "Asia/Kolkata",
            "returnWindowDays", 7, "themeCode", themeCode, "expectedVersion", version());
    }

    private Map<String, Object> editUrl(String themeCode, String urlPath) {
        return Map.of("name", "Theme Store", "country", "IN", "timezone", "Asia/Kolkata",
            "returnWindowDays", 7, "themeCode", themeCode, "urlPath", urlPath,
            "expectedVersion", version());
    }

    @Test
    @DisplayName("a store serves its configured theme to the storefront, and defaults to kala")
    void theme_travels_from_admin_to_storefront() throws Exception {
        assertThat(theme())
            .as("a store created without a theme keeps rendering what it renders today")
            .isEqualTo("kala");

        mvc.perform(get("/storefront/v1/store-context").header("X-Store", STORE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value(STORE))
            .andExpect(jsonPath("$.themeCode").value("kala"));

        String admin = token("theme-admin@example.com", StaffRoles.ADMIN);
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, edit("electronics")))
            .andExpect(status().isOk());

        mvc.perform(get("/storefront/v1/store-context").header("X-Store", STORE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.themeCode").value("electronics"));
    }

    @Test
    @DisplayName("an omitted theme leaves the store's current one rather than blanking it")
    void omitting_the_theme_changes_nothing() throws Exception {
        String admin = token("theme-keeper@example.com", StaffRoles.ADMIN);
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, edit("electronics")))
            .andExpect(status().isOk());

        // A client written before themes existed sends no themeCode at all. It
        // must not be rejected, and must not silently unstyle the storefront.
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, Map.of(
                "name", "Theme Store", "country", "IN", "timezone", "Asia/Kolkata",
                "returnWindowDays", 9, "expectedVersion", version())))
            .andExpect(status().isOk());

        assertThat(theme()).isEqualTo("electronics");
    }

    @Test
    @DisplayName("a theme code that could name a path is refused")
    void theme_code_shape_is_constrained() throws Exception {
        String admin = token("theme-probe@example.com", StaffRoles.ADMIN);

        // 422 rather than 400: GlobalExceptionHandler maps every bean-validation
        // failure to UNPROCESSABLE_ENTITY, so this is the house shape, not a
        // special case for themes.
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, edit("../../etc/passwd")))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.title").value("VALIDATION_FAILED"));

        assertThat(theme()).isEqualTo("kala");
    }

    @Test
    @DisplayName("a URL path selects the store, and an unknown one falls back to the default")
    void url_path_selects_the_store() throws Exception {
        String admin = token("url-admin@example.com", StaffRoles.ADMIN);
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, editUrl("electronics", "gadgets")))
            .andExpect(status().isOk());

        // The whole point: no X-Store header, the URL decides.
        mvc.perform(get("/storefront/v1/store-context").param("path", "gadgets"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value(STORE))
            .andExpect(jsonPath("$.urlPath").value("gadgets"))
            .andExpect(jsonPath("$.themeCode").value("electronics"));

        // An unrecognised segment is far more often a page on the default store
        // (/cart, /search) than a wrong site, so it resolves rather than 404s.
        mvc.perform(get("/storefront/v1/store-context").param("path", "not-a-store"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value(DEFAULT_STORE));

        mvc.perform(get("/storefront/v1/store-context/sites"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.urlPath == 'gadgets')].storeCode").value(STORE));
    }

    @Test
    @DisplayName("two stores cannot answer to the same URL")
    void url_paths_are_unique() throws Exception {
        String admin = token("url-clash@example.com", StaffRoles.ADMIN);
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, editUrl("kala", "main")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("store.url_path_taken"));
    }

    @Test
    @DisplayName("an omitted url path does not silently unpublish a storefront")
    void omitting_the_url_path_keeps_it() throws Exception {
        String admin = token("url-keeper@example.com", StaffRoles.ADMIN);
        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, editUrl("kala", "keepme")))
            .andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/stores/" + STORE), admin, edit("kala")))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT url_path FROM store WHERE code = ?", String.class, STORE))
            .isEqualTo("keepme");
    }

    @Test
    @DisplayName("the store context is public — a shopper has no token yet")
    void store_context_needs_no_authentication() throws Exception {
        mvc.perform(get("/storefront/v1/store-context")
                .header("X-Store", STORE).contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.defaultCurrency").value("INR"))
            .andExpect(jsonPath("$.locales").isArray());
    }
}
