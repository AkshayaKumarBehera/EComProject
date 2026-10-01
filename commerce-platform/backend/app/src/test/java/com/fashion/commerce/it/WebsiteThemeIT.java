package com.fashion.commerce.it;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * One store, two websites, two looks.
 *
 * <p>V33 put the theme on the store, which was right while a store had one
 * storefront. It no longer does — and the usual reason to run a second website
 * off one catalogue is precisely that it should not look like the first.
 *
 * <p>Null inherits rather than blanking, so every website that has not been
 * given a theme keeps rendering its store's. That is what makes the column
 * safe to add: nothing changes until somebody chooses something.
 */
@AutoConfigureMockMvc
class WebsiteThemeIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID inheritingWebsite;
    UUID themedWebsite;

    @BeforeEach
    void world() {
        storeId = fixtures.store("THEME-STORE");
        jdbc.update("UPDATE store SET theme_code = 'kala' WHERE id = ?", storeId);

        inheritingWebsite = website("THEME-INHERIT", "inherit.example.com", null);
        themedWebsite = website("THEME-OWN", "own.example.com", "electronics");
    }

    private UUID website(String code, String domain, String themeCode) {
        return jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status, theme_code)
            VALUES (?, ?, ?, ?, ?, 'IN', 'ACTIVE', ?) RETURNING id
            """, UUID.class, storeId, code, code, domain, "https://" + domain, themeCode);
    }

    @Test
    @DisplayName("a website with no theme of its own renders the store's")
    void absent_theme_inherits_the_store() throws Exception {
        mvc.perform(get("/storefront/v1/store-context").header("Host", "inherit.example.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.themeCode").value("kala"));
    }

    @Test
    @DisplayName("a website with its own theme overrides the store's")
    void own_theme_wins() throws Exception {
        mvc.perform(get("/storefront/v1/store-context").header("Host", "own.example.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.themeCode").value("electronics"));
    }

    @Test
    @DisplayName("rethemeing the store moves the inheriting site and leaves the themed one")
    void store_retheme_follows_only_the_inheritors() throws Exception {
        jdbc.update("UPDATE store SET theme_code = 'electronics' WHERE id = ?", storeId);

        // The inheriting site follows, because it holds no copy of the old value.
        mvc.perform(get("/storefront/v1/store-context").header("Host", "inherit.example.com"))
            .andExpect(jsonPath("$.themeCode").value("electronics"));

        jdbc.update("UPDATE website SET theme_code = 'kala' WHERE id = ?", themedWebsite);
        mvc.perform(get("/storefront/v1/store-context").header("Host", "own.example.com"))
            .andExpect(jsonPath("$.themeCode").value("kala"));
    }

    @Test
    @DisplayName("a blank theme is treated as absent, not as a theme named empty")
    void blank_is_inherit() throws Exception {
        jdbc.update("UPDATE website SET theme_code = '' WHERE id = ?", themedWebsite);

        mvc.perform(get("/storefront/v1/store-context").header("Host", "own.example.com"))
            .andExpect(jsonPath("$.themeCode").value("kala"));
    }

    @Test
    @DisplayName("a site on its own hostname answers as itself, not as the default store")
    void host_selects_the_store_too() throws Exception {
        // The theme is only half of it. A second storefront addressed by its own
        // domain used to come back wearing the default store's name and URL
        // prefix as well, because nothing had put a store code in scope and the
        // path fallback had no path to read.
        UUID otherStore = fixtures.store("THEME-OTHER");
        jdbc.update("UPDATE store SET theme_code = 'electronics', url_path = 'other' WHERE id = ?",
            otherStore);
        jdbc.update("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'THEME-OTHER-WEB', 'Other', 'other.example.com',
                    'https://other.example.com', 'IN', 'ACTIVE')
            """, otherStore);

        mvc.perform(get("/storefront/v1/store-context").header("Host", "other.example.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value("THEME-OTHER"))
            .andExpect(jsonPath("$.themeCode").value("electronics"));
    }

    @Test
    @DisplayName("an explicit path outranks the host it arrived on")
    void path_beats_host() throws Exception {
        // On a single-domain deployment the path is the selector:
        // /us/electronics and /us/apparel arrive on the same host and differ
        // only there. Resolving the host first made the second store
        // unreachable — every path answered as the default site.
        UUID second = fixtures.store("THEME-SECOND");
        jdbc.update("UPDATE store SET theme_code = 'electronics', url_path = 'second', active = true "
                  + "WHERE id = ?", second);

        mvc.perform(get("/storefront/v1/store-context")
                .param("path", "second")
                .header("Host", "inherit.example.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeCode").value("THEME-SECOND"))
            .andExpect(jsonPath("$.themeCode").value("electronics"));
    }

    @Test
    @DisplayName("a path naming no store falls through to the host rather than the default")
    void unknown_path_still_honours_the_host() throws Exception {
        // The strict lookup returns nothing here, so resolution carries on to
        // the host instead of stopping at a silent default.
        mvc.perform(get("/storefront/v1/store-context")
                .param("path", "no-such-storefront")
                .header("Host", "own.example.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.themeCode").value("electronics"));
    }
}
