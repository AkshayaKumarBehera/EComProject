package com.fashion.commerce.it;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Countries and catalogs. Sections 3.13.1–3.13.2 and 3.11.1–3.11.4. */
@AutoConfigureMockMvc
class OccCatalogAndCountryIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired com.fashion.commerce.user.domain.AccessTokenIssuer accessTokens;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    String token;

    @Autowired com.fashion.commerce.catalog.api.CategoryService categories;

    @Autowired com.fashion.commerce.catalog.api.ProductPublishingService publishing;

    @Autowired org.springframework.transaction.support.TransactionTemplate tx;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        UUID customer = jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES ('a@example.com','9800000001','Test','ACTIVE',true) RETURNING id
            """, UUID.class);
        token = accessTokens.issueForCustomer(customer, Set.of("basic"));

        UUID women = category("women", "Women", null);
        category("kurtas", "Kurtas", women);

        // OCC reads the same store-scoped navigation the storefront does, so
        // this catalogue needs something in it. Unpriced deliberately: the
        // category tests here are about shape, and a public price would put the
        // product into the listing assertions elsewhere in this class.
        UUID product = fixtures.product("OCC-KURTA");
        categories.assignProduct("OCC-KURTA", "kurtas");
        tx.executeWithoutResult(s -> publishing.publish("OCC-KURTA", "IN-WEB"));
    }

    private UUID category(String code, String name, UUID parent) {
        UUID id = jdbc.queryForObject(
            "INSERT INTO category (code, status) VALUES (?, 'ACTIVE') RETURNING id", UUID.class, code);
        jdbc.update("INSERT INTO category_translation (category_id, locale, name) "
                  + "VALUES (?, 'en-IN', ?)", id, name);
        if (parent != null) {
            jdbc.update("INSERT INTO category_parent (category_id, parent_id) VALUES (?,?)",
                id, parent);
        }
        return id;
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder r) {
        return r.header("Authorization", "Bearer " + token);
    }

    // ------------------------------------------------------------- countries

    @Test
    @DisplayName("the store's one trading country is listed")
    void countries() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.countries.length()").value(1))
            .andExpect(jsonPath("$.countries[0].isocode").value("IN"))
            .andExpect(jsonPath("$.countries[0].name").value("India"));
    }

    @Test
    @DisplayName("SHIPPING and BILLING both resolve; anything else is a 400")
    void country_type() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries?type=SHIPPING")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.countries[0].isocode").value("IN"));
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries?type=BILLING")))
            .andExpect(status().isOk());
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries?type=LUNAR")))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("all 36 states and union territories are listed, sorted by name")
    void regions() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries/IN/regions")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.regions.length()").value(36))
            // A dropdown wants them alphabetical, not in table order.
            .andExpect(jsonPath("$.regions[0].name").value("Andaman and Nicobar Islands"))
            .andExpect(jsonPath("$.regions[35].name").value("West Bengal"))
            .andExpect(jsonPath("$.regions[?(@.isocode=='IN-WB')].name")
                .value(org.hamcrest.Matchers.hasItem("West Bengal")));
    }

    @Test
    @DisplayName("a country we hold no regions for is a 404, not an empty list")
    void regions_elsewhere() throws Exception {
        // An empty list would read as "this country has no states".
        mvc.perform(auth(get("/occ/v2/IN-WEB/countries/US/regions")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("countries need a token")
    void countries_are_secured() throws Exception {
        mvc.perform(get("/occ/v2/IN-WEB/countries")).andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------- catalogs

    @Test
    @DisplayName("one catalog with one version, carrying the category tree")
    void catalogs() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/catalogs")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.catalogs.length()").value(1))
            .andExpect(jsonPath("$.catalogs[0].id").value("IN-WEBProductCatalog"))
            .andExpect(jsonPath("$.catalogs[0].catalogVersions.length()").value(1))
            .andExpect(jsonPath("$.catalogs[0].catalogVersions[0].id").value("Online"));
    }

    @Test
    @DisplayName("a catalog is fetched by its id")
    void one_catalog() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/catalogs/IN-WEBProductCatalog")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("IN-WEBProductCatalog"));
        mvc.perform(auth(get("/occ/v2/IN-WEB/catalogs/SomeOtherCatalog")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("only the Online version exists")
    void catalog_version() throws Exception {
        mvc.perform(auth(get("/occ/v2/IN-WEB/catalogs/IN-WEBProductCatalog/Online")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("Online"));

        // Staged is what an OOTB client would try next. There is no staging
        // here, and saying so beats mirroring Online under a second name.
        mvc.perform(auth(get("/occ/v2/IN-WEB/catalogs/IN-WEBProductCatalog/Staged")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a category is returned with its subcategories")
    void category_hierarchy() throws Exception {
        mvc.perform(auth(get(
                "/occ/v2/IN-WEB/catalogs/IN-WEBProductCatalog/Online/categories/women")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("women"))
            .andExpect(jsonPath("$.name").value("Women"))
            .andExpect(jsonPath("$.subcategories[0].id").value("kurtas"));
    }

    @Test
    @DisplayName("an unknown category is a 404")
    void unknown_category() throws Exception {
        mvc.perform(auth(get(
                "/occ/v2/IN-WEB/catalogs/IN-WEBProductCatalog/Online/categories/nope")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an unknown base site is a 404 everywhere")
    void unknown_base_site() throws Exception {
        mvc.perform(auth(get("/occ/v2/NOPE/catalogs"))).andExpect(status().isNotFound());
        mvc.perform(auth(get("/occ/v2/NOPE/countries"))).andExpect(status().isNotFound());
    }
}
