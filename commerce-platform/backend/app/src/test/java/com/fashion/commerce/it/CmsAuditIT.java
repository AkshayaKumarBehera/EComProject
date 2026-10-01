package com.fashion.commerce.it;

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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who staged an edit, and who put it online.
 *
 * <p>CMS writes were the one admin surface in this platform that recorded
 * nothing. The approval gate exists for accountability — a live page may only
 * change when a content manager says so — and without a trail it proves a change
 * was *allowed*, never who allowed it, which is the question actually asked
 * afterwards.
 */
@AutoConfigureMockMvc
class CmsAuditIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    UUID storeId;
    String authorEmail, approverEmail;
    String author, approver;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CMS-AUDIT");
        authorEmail = "cms-author-" + UUID.randomUUID() + "@example.com";
        approverEmail = "cms-approver-" + UUID.randomUUID() + "@example.com";
        author = token(authorEmail);
        approver = token(approverEmail);
    }

    private String token(String email) {
        tx.executeWithoutResult(s ->
            staff.create(email, PASSWORD, "Test", "Op", Set.of(StaffRoles.ADMIN)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private Map<String, Object> page(String headline) {
        return Map.of("storeId", storeId.toString(), "title", "Home", "locale", "en-IN",
            "pageType", "CONTENT",
            "components", List.of(Map.of("type", "hero", "name", "Hero", "slot", "main",
                "position", 0, "fields", Map.of("headline", headline))));
    }

    @Test
    @DisplayName("the trail names the author who staged and the manager who approved")
    void staging_and_approval_are_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/cms/pages"), author,
                Map.of("code", "home", "page", page("Original")))).andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/publish"), author,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/cms/pages/home"), author, page("Edited")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/approve"), approver,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());

        List<Map<String, Object>> trail = jdbc.queryForList("""
            SELECT action, staff_email FROM staff_audit
             WHERE entity_type = 'CMS_PAGE' AND entity_id = 'home' ORDER BY created_at
            """);

        assertThat(trail).extracting(row -> row.get("action"))
            .containsExactly("CMS_PAGE_CREATED", "CMS_PAGE_PUBLISHED",
                             "CMS_PAGE_STAGED", "CMS_PAGE_APPROVED");
        // The two people are different, and the trail says which did which.
        assertThat(trail.get(2).get("staff_email")).isEqualTo(authorEmail);
        assertThat(trail.get(3).get("staff_email")).isEqualTo(approverEmail);
    }

    @Test
    @DisplayName("the approval line records the transition, not just that something happened")
    void the_transition_is_recorded() throws Exception {
        mvc.perform(as(post("/admin/v1/cms/pages"), author,
                Map.of("code", "home", "page", page("Original")))).andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/publish"), author,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());
        mvc.perform(as(put("/admin/v1/cms/pages/home"), author, page("Edited")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/approve"), approver,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());

        String detail = jdbc.queryForObject("""
            SELECT detail::text FROM staff_audit
             WHERE entity_type = 'CMS_PAGE' AND action = 'CMS_PAGE_APPROVED' AND entity_id = 'home'
            """, String.class);

        // Recorded rather than inferred: a reader should not have to reconstruct
        // the workflow from surrounding timestamps.
        assertThat(detail).contains("PENDING_APPROVAL").contains("PUBLISHED");
    }

    @Test
    @DisplayName("the trail survives approval, which changes the page's row id")
    void history_is_contiguous_across_approval() throws Exception {
        mvc.perform(as(post("/admin/v1/cms/pages"), author,
                Map.of("code", "home", "page", page("Original")))).andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/publish"), author,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());
        mvc.perform(as(put("/admin/v1/cms/pages/home"), author, page("Edited")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/cms/pages/home/approve"), approver,
                Map.of("storeId", storeId.toString()))).andExpect(status().isOk());

        // Promotion makes the staged row the live one, so the page's id changes.
        // Keying the trail on the id would split one page's history at exactly
        // the moments worth reading; the code is stable, so it is the key.
        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM staff_audit
             WHERE entity_type = 'CMS_PAGE' AND entity_id = 'home'
            """, Long.class)).isEqualTo(4);
    }
}
