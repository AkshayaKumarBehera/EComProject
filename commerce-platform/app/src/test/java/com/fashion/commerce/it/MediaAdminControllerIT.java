package com.fashion.commerce.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import org.junit.jupiter.api.AfterEach;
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
import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
    @Autowired OutboxDispatcher outbox;

    static final String PASSWORD = "correct-horse-battery";

    /**
     * The reset version comes from a raw JDBC read, not the GET response: a
     * different IT class using its own distinct Spring context (this one has
     * {@code @AutoConfigureMockMvc}; MediaConfigurationIT does not) caches
     * this same physical row independently, and that cache has no way to
     * learn about a write made through a different context. Only a literal
     * query sees the row's actual current version.
     *
     * <p>Also runs {@code @AfterEach}, not just before: {@code media_configuration}
     * is deliberately excluded from {@code TestFixtures}'s per-test truncation
     * (see its own comment on why) because it is real application state, not
     * scratch data — which means this class is solely responsible for leaving
     * it back at defaults once it's done. Resetting only beforehand left
     * whatever this class's *last* test set — say, switching the provider to
     * S3 — in place for every other IT class sharing this JVM's Spring
     * context afterward, with JUnit's class ordering deciding, silently,
     * whether {@code MediaAssetIT} ran next against local disk or started
     * making real AWS calls.
     */
    @BeforeEach
    @AfterEach
    void resetConfiguration() throws Exception {
        // A fresh email every call, not the same literal each time: staff_user
        // is truncated at the *start* of the next test (AbstractIntegrationTest's
        // own @BeforeEach), not between this method's before- and after-test
        // runs on the same test — reusing one address would collide with
        // itself on the after-test call.
        String mediaManager = token("reset-admin-" + UUID.randomUUID() + "@example.com", StaffRoles.MEDIA_MANAGER);
        long version = jdbc.queryForObject("SELECT row_version FROM media_configuration LIMIT 1", Long.class);
        var clearAll = Map.of("expectedVersion", version, "clearedFields",
            Set.of("storageProvider", "baseUrl", "cdnUrl", "publicBaseUrl", "originalPath", "thumbnailPath",
                "smallPath", "mediumPath", "largePath", "maxFileSizeBytes", "allowedMimeTypes", "variantSettings",
                "localRootDirectory", "s3Bucket", "s3Region", "s3EndpointOverride"),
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

    /**
     * Regression: the original and every variant must physically live at
     * exactly the path {@code MediaAssetView.variantUrls()} advertises — a
     * prior bug stored the original at the bare storage key while its URL
     * always included the {@code originalPath} segment, so the URL the API
     * handed out 404'd. Fetching each URL for real through
     * {@code LocalMediaServingController}, not just comparing URL strings,
     * is what would have caught it.
     */
    @Test
    @DisplayName("every URL a media asset advertises is actually servable, original included")
    void every_advertised_url_is_actually_servable() throws Exception {
        String mediaManager = token("manager-serve@example.com", StaffRoles.MEDIA_MANAGER);
        byte[] bytes = jpegBytes();
        MockMultipartFile file = new MockMultipartFile("file", "serve.jpg", "image/jpeg", bytes);

        String uploadResponse = mvc.perform(multipart("/admin/v1/media")
                .file(file)
                .param("mediaType", "PRODUCT_IMAGE")
                .header("Authorization", "Bearer " + mediaManager))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID mediaId = UUID.fromString(json.readTree(uploadResponse).get("id").asText());

        outbox.drain();

        String assetResponse = mvc.perform(get("/admin/v1/media/" + mediaId).header("Authorization", "Bearer " + mediaManager))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        var variantUrls = json.readTree(assetResponse).get("variantUrls");

        String originalPath = URI.create(variantUrls.get("original").asText()).getPath();
        byte[] servedOriginal = mvc.perform(get(originalPath)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(servedOriginal).isEqualTo(bytes);

        String thumbnailPath = URI.create(variantUrls.get("thumbnail").asText()).getPath();
        mvc.perform(get(thumbnailPath)).andExpect(status().isOk());
    }

    /**
     * Regression: seeded demo catalog photography under
     * {@code classpath:/static/media/catalog/} was authored flat, before
     * this session's {@code originalPath} segment existed — its
     * {@code media_asset} rows' {@code storage_key} has no prefix, but
     * {@code MediaUrlResolver.resolveOriginalUrl} always adds one. Without
     * the classpath-fallback's second attempt (prefix stripped),
     * {@code /media/original/catalog/...} 404s for every one of these
     * pre-existing rows — exactly what broke the storefront's product
     * listing images. The same flat path, unprefixed, must keep working too:
     * the storefront's home page (home.data.ts) references some of these
     * same files directly by that literal path, bypassing the resolver
     * entirely.
     */
    @Test
    @DisplayName("legacy flat-path seed photography resolves both with and without the originalPath prefix")
    void legacy_classpath_photography_resolves_with_and_without_prefix() throws Exception {
        mvc.perform(get("/media/catalog/saree-zari-063-red-grid.jpg")).andExpect(status().isOk());
        mvc.perform(get("/media/original/catalog/saree-zari-063-red-grid.jpg")).andExpect(status().isOk());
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

    @Test
    @DisplayName("an admin can repoint local storage to a different directory")
    void admin_can_repoint_local_storage_directory() throws Exception {
        String mediaManager = token("manager-local@example.com", StaffRoles.MEDIA_MANAGER);
        long version = currentVersion(mediaManager);

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, Map.of(
                "expectedVersion", version, "localRootDirectory", "/var/data/kala-media",
                "reason", "moving local storage")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.localRootDirectory").value("/var/data/kala-media"));
    }

    @Test
    @DisplayName("a relative local directory is rejected rather than silently accepted")
    void admin_cannot_repoint_local_storage_to_a_relative_path() throws Exception {
        String mediaManager = token("manager-local-bad@example.com", StaffRoles.MEDIA_MANAGER);
        long version = currentVersion(mediaManager);

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, Map.of(
                "expectedVersion", version, "localRootDirectory", "relative/path", "reason", "trying something")))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("an admin can switch storage to S3 with a bucket and region")
    void admin_can_switch_to_s3() throws Exception {
        String mediaManager = token("manager-s3@example.com", StaffRoles.MEDIA_MANAGER);
        long version = currentVersion(mediaManager);

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, Map.of(
                "expectedVersion", version, "storageProvider", "s3",
                "s3Bucket", "kala-product-media", "s3Region", "ap-south-1",
                "reason", "moving to S3")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storageProvider").value("s3"))
            .andExpect(jsonPath("$.s3Bucket").value("kala-product-media"))
            .andExpect(jsonPath("$.s3Region").value("ap-south-1"));
    }

    @Test
    @DisplayName("an invalid S3 bucket name is rejected rather than silently accepted")
    void admin_cannot_switch_to_s3_with_an_invalid_bucket_name() throws Exception {
        String mediaManager = token("manager-s3-bad@example.com", StaffRoles.MEDIA_MANAGER);
        long version = currentVersion(mediaManager);

        mvc.perform(as(put("/admin/v1/media/configuration"), mediaManager, Map.of(
                "expectedVersion", version, "storageProvider", "s3",
                "s3Bucket", "Not_Valid!", "s3Region", "ap-south-1", "reason", "trying something")))
            .andExpect(status().isUnprocessableEntity());
    }

    private long currentVersion(String token) throws Exception {
        String body = mvc.perform(get("/admin/v1/media/configuration").header("Authorization", "Bearer " + token))
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("version").asLong();
    }
}
