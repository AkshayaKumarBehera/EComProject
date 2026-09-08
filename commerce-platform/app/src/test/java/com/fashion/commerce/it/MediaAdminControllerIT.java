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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP-level proof of the media endpoints' permission boundaries — the
 * service-level tests (MediaAssetIT, MediaConfigurationIT) already cover
 * behavior; this covers the filter chain actually enforcing the roles
 * SecurityConfig declares, the same split MerchandisingApiIT keeps for
 * catalog writes.
 */
@AutoConfigureMockMvc
class MediaAdminControllerIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    /**
     * The reset version comes from a raw JDBC read, not the GET response: a
     * different IT class using its own distinct Spring context (this one has
     * {@code @AutoConfigureMockMvc}; MediaConfigurationIT does not) caches
     * this same physical row independently, and that cache has no way to
     * learn about a write made through a different context. Only a literal
     * query sees the row's actual current version.
     */
    @BeforeEach
    void resetConfiguration() throws Exception {
        String mediaManager = token("reset-admin@example.com", StaffRoles.MEDIA_MANAGER);
        long version = jdbc.queryForObject("SELECT row_version FROM media_configuration LIMIT 1", Long.class);
        var clearAll = Map.of("expectedVersion", version, "clearedFields",
            Set.of("storageProvider", "baseUrl", "cdnUrl", "publicBaseUrl", "originalPath", "thumbnailPath",
                "smallPath", "mediumPath", "largePath", "maxFileSizeBytes", "allowedMimeTypes", "variantSettings"),
            "reason", "test reset");
        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, clearAll)).andExpect(status().isOk());
    }

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private byte[] jpegBytes() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    @Test
    @DisplayName("an unauthenticated request to the media library is refused")
    void unauthenticated_is_refused() throws Exception {
        mvc.perform(get("/admin/v1/media")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a merchandiser can upload, fetch, assign and delete a media asset")
    void merchandiser_full_asset_lifecycle() throws Exception {
        String merch = token("merch-media@example.com", StaffRoles.MERCHANDISER);
        MockMultipartFile file = new MockMultipartFile("file", "banner.jpg", "image/jpeg", jpegBytes());

        String response = mvc.perform(multipart("/admin/v1/media")
                .file(file)
                .param("mediaType", "PRODUCT_IMAGE")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID mediaId = UUID.fromString(json.readTree(response).get("id").asText());

        mvc.perform(get("/admin/v1/media/" + mediaId).header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mimeType").value("image/jpeg"));

        UUID targetId = UUID.randomUUID();
        String assignResponse = mvc.perform(as(post("/admin/v1/media/" + mediaId + "/assign"), merch,
                Map.of("targetType", "PRODUCT", "targetId", targetId.toString(), "usage", "GALLERY")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID assignmentId = UUID.fromString(json.readTree(assignResponse).get("assignmentId").asText());

        mvc.perform(get("/admin/v1/media/assignments")
                .param("targetType", "PRODUCT").param("targetId", targetId.toString())
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].assignmentId").value(assignmentId.toString()));

        mvc.perform(delete("/admin/v1/media/" + mediaId).header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a merchandiser cannot touch media storage/URL configuration, only a media manager can")
    void configuration_is_media_manager_only() throws Exception {
        String merch = token("merch-config@example.com", StaffRoles.MERCHANDISER);
        String mediaManager = token("manager-config@example.com", StaffRoles.MEDIA_MANAGER);

        mvc.perform(get("/admin/v1/media/configuration").header("Authorization", "Bearer " + merch))
            .andExpect(status().isForbidden());

        mvc.perform(get("/admin/v1/media/configuration").header("Authorization", "Bearer " + mediaManager))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a configuration update is reflected immediately and recorded in the audit trail")
    void configuration_update_is_applied_and_audited() throws Exception {
        String mediaManager = token("manager-audit@example.com", StaffRoles.MEDIA_MANAGER);

        String before = mvc.perform(get("/admin/v1/media/configuration").header("Authorization", "Bearer " + mediaManager))
            .andReturn().getResponse().getContentAsString();
        long version = json.readTree(before).get("version").asLong();

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, Map.of(
                "expectedVersion", version, "baseUrl", "https://cdn.example.com/media",
                "reason", "switching to CDN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.baseUrl").value("https://cdn.example.com/media"));

        Long auditCount = jdbc.queryForObject(
            "SELECT count(*) FROM staff_audit WHERE action = 'MEDIA_CONFIGURATION_UPDATED'", Long.class);
        org.assertj.core.api.Assertions.assertThat(auditCount).isPositive();
    }

    @Test
    @DisplayName("a stale expected version is rejected with a conflict, not silently overwritten")
    void stale_configuration_update_conflicts() throws Exception {
        String mediaManager = token("manager-conflict@example.com", StaffRoles.MEDIA_MANAGER);

        String before = mvc.perform(get("/admin/v1/media/configuration").header("Authorization", "Bearer " + mediaManager))
            .andReturn().getResponse().getContentAsString();
        long version = json.readTree(before).get("version").asLong();

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager,
                Map.of("expectedVersion", version, "baseUrl", "https://first.example.com/media", "reason", "first")))
            .andExpect(status().isOk());

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager,
                Map.of("expectedVersion", version, "baseUrl", "https://second.example.com/media", "reason", "stale")))
            .andExpect(status().isConflict());
    }
}
