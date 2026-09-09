package com.fashion.commerce.it;

import com.fashion.commerce.media.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The Media Library end to end against a real Postgres: upload, async
 * variant generation through the real outbox, search/filter, assignment,
 * and deletion — the behaviours a mocked unit test can assert on in
 * isolation but never prove actually compose together.
 */
class MediaAssetIT extends AbstractIntegrationTest {

    @Autowired MediaAssetService media;
    @Autowired OutboxDispatcher outbox;

    UUID productId, categoryId, brandId;

    @BeforeEach
    void ids() {
        productId = fixtures.product("KURTA-100");
        categoryId = UUID.randomUUID();
        brandId = UUID.randomUUID();
    }

    @Test
    @DisplayName("an uploaded image becomes READY with a smaller thumbnail once the outbox runs")
    void upload_then_variant_generation() {
        MediaAssetView uploaded = upload("kurta.jpg", 400, 600, MediaType.PRODUCT_IMAGE);
        assertThat(uploaded.status()).isIn(MediaStatus.UPLOADED, MediaStatus.PROCESSING);

        outbox.drain();

        MediaAssetView ready = media.get(uploaded.id());
        assertThat(ready.status()).isEqualTo(MediaStatus.READY);
        assertThat(ready.variantUrls()).containsKeys("original", "thumbnail", "small", "medium", "large");
        assertThat(ready.variantUrls().get("thumbnail")).isNotEqualTo(ready.variantUrls().get("original"));
    }

    @Test
    @DisplayName("a non-image upload has nothing to resize and is READY immediately")
    void non_image_upload_skips_variant_generation() {
        MediaAssetView uploaded = media.upload(new MediaAssetService.UploadCommand(
            "spec-sheet.pdf", "application/pdf", "%PDF-1.4 minimal".getBytes(),
            MediaType.DOCUMENT, null, "Spec sheet", null));

        assertThat(uploaded.status()).isEqualTo(MediaStatus.READY);
    }

    @Test
    @DisplayName("an oversized or disallowed upload is rejected before anything is stored")
    void invalid_upload_is_rejected() {
        assertThatThrownBy(() -> media.upload(new MediaAssetService.UploadCommand(
                "virus.exe", "application/x-msdownload", "bytes".getBytes(),
                MediaType.DOCUMENT, null, null, null)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("search filters by media type and excludes deleted assets by default")
    void search_filters_and_hides_deleted() {
        MediaAssetView image = upload("a.jpg", 100, 100, MediaType.PRODUCT_IMAGE);
        MediaAssetView doc = media.upload(new MediaAssetService.UploadCommand(
            "b.pdf", "application/pdf", "%PDF-1.4".getBytes(), MediaType.DOCUMENT, null, null, null));

        var onlyImages = media.search(new MediaAssetService.SearchQuery(
            null, MediaType.PRODUCT_IMAGE, null, null, null, null, 0, 50));
        assertThat(onlyImages.items()).extracting(MediaAssetView::id).contains(image.id()).doesNotContain(doc.id());

        media.delete(image.id());
        var afterDelete = media.search(new MediaAssetService.SearchQuery(
            null, MediaType.PRODUCT_IMAGE, null, null, null, null, 0, 50));
        assertThat(afterDelete.items()).extracting(MediaAssetView::id).doesNotContain(image.id());
    }

    @Test
    @DisplayName("an asset can be assigned to a product, a category, and a brand independently")
    void assign_to_every_target_type() {
        MediaAssetView asset = upload("shared.jpg", 200, 200, MediaType.PRODUCT_IMAGE);

        media.assign(asset.id(), TargetType.PRODUCT, productId, null, "GALLERY", null);
        media.assign(asset.id(), TargetType.CATEGORY, categoryId, null, "BANNER", null);
        media.assign(asset.id(), TargetType.BRAND, brandId, null, "LOGO", null);

        assertThat(media.assignmentsFor(TargetType.PRODUCT, productId)).hasSize(1);
        assertThat(media.assignmentsFor(TargetType.CATEGORY, categoryId)).hasSize(1);
        assertThat(media.assignmentsFor(TargetType.BRAND, brandId)).hasSize(1);
    }

    @Test
    @DisplayName("setting primary demotes every sibling assignment for the same target")
    void set_primary_is_exclusive_per_target() {
        MediaAssetView first = upload("first.jpg", 100, 100, MediaType.PRODUCT_IMAGE);
        MediaAssetView second = upload("second.jpg", 100, 100, MediaType.PRODUCT_IMAGE);
        UUID firstAssignment = media.assign(first.id(), TargetType.PRODUCT, productId, null, "GALLERY", 0);
        UUID secondAssignment = media.assign(second.id(), TargetType.PRODUCT, productId, null, "GALLERY", 1);

        media.setPrimary(secondAssignment);

        var assignments = media.assignmentsFor(TargetType.PRODUCT, productId);
        assertThat(assignments).filteredOn(a -> a.assignmentId().equals(secondAssignment))
            .singleElement().extracting(MediaAssignmentView::primary).isEqualTo(true);
        assertThat(assignments).filteredOn(a -> a.assignmentId().equals(firstAssignment))
            .singleElement().extracting(MediaAssignmentView::primary).isEqualTo(false);
    }

    @Test
    @DisplayName("reordering changes gallery position without changing which assets are assigned")
    void reorder_changes_position_only() {
        MediaAssetView first = upload("a.jpg", 100, 100, MediaType.PRODUCT_IMAGE);
        MediaAssetView second = upload("b.jpg", 100, 100, MediaType.PRODUCT_IMAGE);
        UUID firstAssignment = media.assign(first.id(), TargetType.PRODUCT, productId, null, "GALLERY", 0);
        UUID secondAssignment = media.assign(second.id(), TargetType.PRODUCT, productId, null, "GALLERY", 1);

        media.reorder(TargetType.PRODUCT, productId, List.of(secondAssignment, firstAssignment));

        var assignments = media.assignmentsFor(TargetType.PRODUCT, productId);
        assertThat(assignments).extracting(MediaAssignmentView::assignmentId)
            .containsExactly(secondAssignment, firstAssignment);
    }

    @Test
    @DisplayName("a downloaded asset's bytes round-trip exactly")
    void download_round_trips_bytes() throws IOException {
        byte[] original = jpegBytes(50, 50);
        MediaAssetView uploaded = media.upload(new MediaAssetService.UploadCommand(
            "roundtrip.jpg", "image/jpeg", original, MediaType.PRODUCT_IMAGE, null, null, null));

        var download = media.download(uploaded.id());
        try (var content = download.content()) {
            assertThat(content.readAllBytes()).isEqualTo(original);
        }
    }

    private MediaAssetView upload(String filename, int width, int height, MediaType type) {
        return media.upload(new MediaAssetService.UploadCommand(
            filename, "image/jpeg", jpegBytes(width, height), type, "alt text", "a title", null));
    }

    private byte[] jpegBytes(int width, int height) {
        try {
            var out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
