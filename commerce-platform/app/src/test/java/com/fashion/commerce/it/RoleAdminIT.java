package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Role and permission administration, and who may touch it.
 *
 * <p>The trust boundary mirrors operator management exactly — {@code ADMIN}
 * only — because the two are the same risk: an operator who can grant
 * themself a permission, or invent a role that happens to satisfy some
 * future check, has escalated their own access regardless of what their
 * assigned role says.
 */
@AutoConfigureMockMvc
class RoleAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;

    static final String PASSWORD = "correct-horse-battery";

    private String tokenFor(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Operator", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, PASSWORD));
        return tokens.accessToken();
    }

    @Test
    @DisplayName("the seeded permissions and roles are visible to an admin")
    void seeded_data_is_visible() throws Exception {
        String admin = tokenFor("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(get("/staff/permissions").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code == 'PRODUCT_PUBLISH')]").exists());

        mvc.perform(get("/staff/roles").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code == 'SUPER_ADMIN')]").exists())
            .andExpect(jsonPath("$[?(@.code == 'MERCHANDISER')]").exists());
    }

    @Test
    @DisplayName("SUPER_ADMIN holds every permission that exists")
    void super_admin_holds_everything() throws Exception {
        String admin = tokenFor("admin2@example.com", StaffRoles.ADMIN);

        String permissions = mvc.perform(get("/staff/permissions")
                .header("Authorization", "Bearer " + admin))
            .andReturn().getResponse().getContentAsString();
        String superAdmin = mvc.perform(get("/staff/roles/SUPER_ADMIN")
                .header("Authorization", "Bearer " + admin))
            .andReturn().getResponse().getContentAsString();

        int permissionCount = json.readTree(permissions).size();
        int superAdminCount = json.readTree(superAdmin).path("permissionCodes").size();
        assertThat(superAdminCount).isEqualTo(permissionCount);
    }

    @Test
    @DisplayName("an admin can create a role, then grant and revoke a permission")
    void admin_manages_a_role() throws Exception {
        String admin = tokenFor("admin3@example.com", StaffRoles.ADMIN);

        mvc.perform(post("/staff/roles").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Regional Manager", "description": "Runs one region"}
                    """))
            .andExpect(status().isOk())
            // Derived from the name, not supplied — the point is an admin never
            // has to know the upper-snake convention every existing role uses.
            .andExpect(jsonPath("$.code").value("REGIONAL_MANAGER"))
            .andExpect(jsonPath("$.permissionCodes").isEmpty());

        mvc.perform(post("/staff/roles/REGIONAL_MANAGER/permissions/REPORT_VIEW")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.permissionCodes[0]").value("REPORT_VIEW"));

        mvc.perform(delete("/staff/roles/REGIONAL_MANAGER/permissions/REPORT_VIEW")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.permissionCodes").isEmpty());
    }

    @Test
    @DisplayName("creating a role with a name that collides on its derived code is refused")
    void duplicate_role_code_is_refused() throws Exception {
        String admin = tokenFor("admin4@example.com", StaffRoles.ADMIN);

        // "Report Viewer" derives to the REPORT_VIEWER code the seed data
        // already uses — a second role must not silently shadow it.
        mvc.perform(post("/staff/roles").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Report Viewer"}
                    """))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("granting an unknown permission code is a 404, not a silent no-op")
    void unknown_permission_is_rejected() throws Exception {
        String admin = tokenFor("admin5@example.com", StaffRoles.ADMIN);

        mvc.perform(post("/staff/roles/MERCHANDISER/permissions/NOT_A_REAL_PERMISSION")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a non-admin operator cannot read or write role data")
    void non_admin_is_forbidden() throws Exception {
        String merchandiser = tokenFor("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(get("/staff/roles").header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isForbidden());
        mvc.perform(post("/staff/roles/MERCHANDISER/permissions/REPORT_VIEW")
                .header("Authorization", "Bearer " + merchandiser))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an unauthenticated request is rejected outright")
    void unauthenticated_is_rejected() throws Exception {
        mvc.perform(get("/staff/roles")).andExpect(status().isUnauthorized());
    }
}
