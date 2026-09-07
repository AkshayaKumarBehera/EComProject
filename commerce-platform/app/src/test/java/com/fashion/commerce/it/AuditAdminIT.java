package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The read side of {@code StaffAudit} — every write this platform has ever
 * recorded, from every module and every prior phase, made visible for the
 * first time. ADMIN-only: seeing what a colleague did is a different thing
 * from doing your own job.
 */
@AutoConfigureMockMvc
class AuditAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;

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

    @Test
    @DisplayName("an admin sees STAFF_CREATED entries for every account made in this test")
    void admin_searches_by_entity_type() throws Exception {
        String admin = token("admin-audit1@example.com", StaffRoles.ADMIN);
        token("bystander-audit1@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(get("/admin/v1/audit").param("entityType", "STAFF").param("size", "100")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.action == 'STAFF_CREATED')]").isNotEmpty());
    }

    @Test
    @DisplayName("a real admin action is attributed to the operator who performed it, not to 'system'")
    void action_through_the_api_is_attributed_to_the_actor() throws Exception {
        String marketing = token("mkt-audit1@example.com", StaffRoles.MARKETING_MANAGER);

        Map<String, Object> details = Map.of("name", "Audit trail promo", "priority", 500,
            "excludeFromDisplay", false, "storeIds", List.of(), "mechanic", Map.of("amountOff", 100));
        mvc.perform(as(post("/admin/v1/promotions"), marketing, Map.of("code", "AUDIT-PROMO-1", "details", details)))
            .andExpect(status().isOk());

        String admin = token("admin-audit2@example.com", StaffRoles.ADMIN);
        mvc.perform(get("/admin/v1/audit")
                .param("action", "PROMOTION_CREATED").param("staffEmail", "mkt-audit1@example.com")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].entityType").value("PROMOTION"))
            .andExpect(jsonPath("$.items[0].entityId").value("AUDIT-PROMO-1"))
            .andExpect(jsonPath("$.items[0].staffEmail").value("mkt-audit1@example.com"));
    }

    @Test
    @DisplayName("a merchandiser has no access to the audit trail")
    void merchandiser_is_excluded() throws Exception {
        String merch = token("merch-audit1@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(get("/admin/v1/audit").header("Authorization", "Bearer " + merch))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("entity types and actions reflect what has actually been recorded")
    void distinct_lookups_include_known_values() throws Exception {
        String admin = token("admin-audit3@example.com", StaffRoles.ADMIN);

        mvc.perform(get("/admin/v1/audit/entity-types").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", org.hamcrest.Matchers.hasItem("STAFF")));

        mvc.perform(get("/admin/v1/audit/actions").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", org.hamcrest.Matchers.hasItem("STAFF_CREATED")));
    }
}
