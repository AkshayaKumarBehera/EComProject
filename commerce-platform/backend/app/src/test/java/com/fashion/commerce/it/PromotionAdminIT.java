package com.fashion.commerce.it;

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

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Promotion authoring, scoped to the four mechanic shapes {@code
 * PromotionRules} evaluates. Publish/deactivate/archive are gated apart from
 * create/edit — the person who authors a discount should not also be the one
 * who decides it is fit to run.
 */
@AutoConfigureMockMvc
class PromotionAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, "correct-horse-battery", "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, "correct-horse-battery"));
        return tokens.accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private Map<String, Object> percentOffDetails(String name) {
        return Map.of("name", name, "priority", 500, "excludeFromDisplay", false, "storeIds", java.util.List.of(),
            "mechanic", Map.of("percentOff", 10, "percentOffCap", 500));
    }

    private Map<String, Object> createBody(String code, Map<String, Object> details) {
        return Map.of("code", code, "details", details);
    }

    @Test
    @DisplayName("a merchandiser authors a promotion, a marketing manager publishes it")
    void merchandiser_authors_marketing_manager_publishes() throws Exception {
        String merch = token("merch1@example.com", StaffRoles.MERCHANDISER);
        String marketing = token("mkt1@example.com", StaffRoles.MARKETING_MANAGER);

        mvc.perform(as(post("/admin/v1/promotions"), merch, createBody("SUMMER25", percentOffDetails("Summer sale"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("SUMMER25"))
            .andExpect(jsonPath("$.status").value("UNPUBLISHED"));

        mvc.perform(post("/admin/v1/promotions/SUMMER25/publish").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/promotions/SUMMER25").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"))
            .andExpect(jsonPath("$.mechanic.percentOff").value(10));

        Integer versions = jdbc.queryForObject(
            "SELECT count(*) FROM promotion_version pv JOIN promotion p ON p.id = pv.promotion_id WHERE p.code = ?",
            Integer.class, "SUMMER25");
        assertThat(versions).isEqualTo(1);
    }

    @Test
    @DisplayName("a merchandiser cannot publish their own promotion")
    void merchandiser_cannot_publish() throws Exception {
        String merch = token("merch2@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/promotions"), merch, createBody("MERCH-ONLY", percentOffDetails("x"))))
            .andExpect(status().isOk());

        mvc.perform(post("/admin/v1/promotions/MERCH-ONLY/publish").header("Authorization", "Bearer " + merch))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("editing a published promotion moves it to MODIFIED until republished")
    void editing_published_promotion_requires_republish() throws Exception {
        String marketing = token("mkt2@example.com", StaffRoles.MARKETING_MANAGER);
        mvc.perform(as(post("/admin/v1/promotions"), marketing, createBody("MOD-1", percentOffDetails("x"))))
            .andExpect(status().isOk());
        mvc.perform(post("/admin/v1/promotions/MOD-1/publish").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/promotions/MOD-1"), marketing, percentOffDetails("x renamed")))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/promotions/MOD-1").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("MODIFIED"));

        mvc.perform(post("/admin/v1/promotions/MOD-1/publish").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/promotions/MOD-1").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        Integer versions = jdbc.queryForObject(
            "SELECT count(*) FROM promotion_version pv JOIN promotion p ON p.id = pv.promotion_id WHERE p.code = ?",
            Integer.class, "MOD-1");
        assertThat(versions).isEqualTo(2);
    }

    @Test
    @DisplayName("a duplicate promotion code is refused")
    void duplicate_code_is_refused() throws Exception {
        String marketing = token("mkt3@example.com", StaffRoles.MARKETING_MANAGER);
        mvc.perform(as(post("/admin/v1/promotions"), marketing, createBody("DUP-1", percentOffDetails("x"))))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/promotions"), marketing, createBody("DUP-1", percentOffDetails("x"))))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a promotion with no actions is rejected")
    void no_actions_is_rejected() throws Exception {
        String marketing = token("mkt4@example.com", StaffRoles.MARKETING_MANAGER);
        Map<String, Object> empty = Map.of("name", "Nothing", "priority", 500, "excludeFromDisplay", false,
            "storeIds", java.util.List.of(), "mechanic", Map.of());
        mvc.perform(as(post("/admin/v1/promotions"), marketing, createBody("EMPTY-1", empty)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("an archived promotion is terminal")
    void archived_is_terminal() throws Exception {
        String marketing = token("mkt5@example.com", StaffRoles.MARKETING_MANAGER);
        mvc.perform(as(post("/admin/v1/promotions"), marketing, createBody("ARCH-1", percentOffDetails("x"))))
            .andExpect(status().isOk());

        mvc.perform(post("/admin/v1/promotions/ARCH-1/archive").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/promotions/ARCH-1"), marketing, percentOffDetails("still x")))
            .andExpect(status().isConflict());
        mvc.perform(post("/admin/v1/promotions/ARCH-1/archive").header("Authorization", "Bearer " + marketing))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("customer service has no access to promotions")
    void customer_service_is_excluded() throws Exception {
        String support = token("support1@example.com", StaffRoles.CUSTOMER_SERVICE);
        mvc.perform(as(post("/admin/v1/promotions"), support, createBody("CS-1", percentOffDetails("x"))))
            .andExpect(status().isForbidden());
    }
}
