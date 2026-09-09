package com.fashion.commerce.it;

import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * With no profile active — the shared test context's own state, and this
 * codebase's default zero-config local run — DynamicConfigService has no
 * {@code commerce.environment.name} to read, and reports the fallback rather
 * than throwing or returning null. The profile-file case itself (does
 * application-dev.yml actually get loaded and its key actually read back)
 * is proven separately in EnvironmentProfileIT, in its own context — a plain
 * property lookup, unlike Logback's JVM-wide state, is safe to verify this
 * way without the shared context ever seeing it.
 */
@AutoConfigureMockMvc
class EnvironmentAdminIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, "correct-horse-battery", "Test", "Op", Set.of(roles)));
        AuthTokens tokens = tx.execute(s -> staff.login(email, "correct-horse-battery"));
        return tokens.accessToken();
    }

    @Test
    void reports_local_when_no_profile_is_active() throws Exception {
        String token = token("env-check@example.com", StaffRoles.INVENTORY);
        mvc.perform(get("/admin/v1/environment").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("local"));
    }

    @Test
    void requires_authentication_but_no_specific_role() throws Exception {
        mvc.perform(get("/admin/v1/environment")).andExpect(status().isUnauthorized());
    }
}
