package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxDispatcher;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/** Wave-1 parity: media renditions with fallback, and merchandiser-curated references. */
class MediaAndReferencesIT extends AbstractIntegrationTest {

    @Autowired MediaService media;
    @Autowired MediaUploadService mediaUpload;
    @Autowired OutboxDispatcher outbox;
    @Autowired ProductReferenceService references;

    UUID product, navy, red;

    @BeforeEach
    void style() {
        product = fixtures.product("KURTA-001");
        navy = fixtures.variant(product, "KURTA-001-NAVY-M");
        red  = fixtures.variant(product, "KURTA-001-RED-M");
    }

    @Test
    @DisplayName("a requested variant is served, smaller than the original, when it has been generated")
    void rendition_is_served() {
        var uploaded = upload("kurta.jpg", 400, 600);
        media.attachToProduct("KURTA-001", null, uploaded.mediaId(), "GALLERY", 0);
        outbox.drain(); // forces the async variant-generation handler to run now, not eventually

        MediaView view = media.galleryFor("KURTA-001", null, "thumbnail").getFirst();

        assertThat(view.url()).isNotEqualTo(uploaded.url());
        assertThat(view.width()).isLessThan(400);
        assertThat(view.fallback()).isFalse();
    }

    @Test
    @DisplayName("a missing rendition falls back to the master and says so")
    void missing_rendition_falls_back() {
        var uploaded = upload("kurta.jpg", 400, 600);
        media.attachToProduct("KURTA-001", null, uploaded.mediaId(), "GALLERY", 0);

        // No outbox.drain() — a just-uploaded image has no variant yet.
        MediaView view = media.galleryFor("KURTA-001", null, "thumbnail").getFirst();

        assertThat(view.url())
            .as("serving the master briefly beats serving a broken image")
            .isEqualTo(uploaded.url());
        assertThat(view.fallback()).isTrue();
    }

    @Test
    @DisplayName("variant photography wins over the style gallery")
    void variant_gallery_wins() {
        var styleShot = upload("style.jpg", 400, 600);
        var navyShot  = upload("navy.jpg", 400, 600);
        media.attachToProduct("KURTA-001", null, styleShot.mediaId(), "GALLERY", 0);
        media.attachToProduct("KURTA-001", navy, navyShot.mediaId(), "GALLERY", 0);

        assertThat(media.galleryFor("KURTA-001", navy, "original"))
            .singleElement()
            .extracting(MediaView::url)
            .as("showing the style shot next to the navy swatch is the classic PDP bug")
            .isEqualTo(navyShot.url());
    }

    @Test
    @DisplayName("a variant without its own photography falls back to the style gallery")
    void variant_without_photography_uses_style() {
        var styleShot = upload("style.jpg", 400, 600);
        media.attachToProduct("KURTA-001", null, styleShot.mediaId(), "GALLERY", 0);

        assertThat(media.galleryFor("KURTA-001", red, "original"))
            .singleElement()
            .extracting(MediaView::url)
            .isEqualTo(styleShot.url());
    }

    @Test
    @DisplayName("references are returned in merchandiser order")
    void references_keep_their_order() {
        fixtures.product("DUPATTA-001");
        fixtures.product("JUTTI-001");

        references.link("KURTA-001", "JUTTI-001",   "COMPLETE_THE_LOOK", 20);
        references.link("KURTA-001", "DUPATTA-001", "COMPLETE_THE_LOOK", 10);

        assertThat(references.referencesOf("KURTA-001", "COMPLETE_THE_LOOK"))
            .extracting(ProductSummary::code)
            .containsExactly("DUPATTA-001", "JUTTI-001");
    }

    @Test
    @DisplayName("reference types are independent of each other")
    void types_are_independent() {
        fixtures.product("DUPATTA-001");
        references.link("KURTA-001", "DUPATTA-001", "COMPLETE_THE_LOOK", 0);

        assertThat(references.referencesOf("KURTA-001", "COMPLETE_THE_LOOK")).hasSize(1);
        assertThat(references.referencesOf("KURTA-001", "SIMILAR")).isEmpty();
    }

    @Test
    @DisplayName("a product cannot reference itself")
    void self_reference_is_rejected() {
        // the schema's UNIQUE constraint does not prevent this — the domain must
        assertThatThrownBy(() ->
            references.link("KURTA-001", "KURTA-001", "SIMILAR", 0))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("cannot reference itself");
    }

    @Test
    @DisplayName("unlinking removes the reference from the storefront")
    void unlink_deactivates() {
        fixtures.product("DUPATTA-001");
        references.link("KURTA-001", "DUPATTA-001", "CROSS_SELL", 0);
        references.unlink("KURTA-001", "DUPATTA-001", "CROSS_SELL");

        assertThat(references.referencesOf("KURTA-001", "CROSS_SELL")).isEmpty();
    }

    @Test
    @DisplayName("an unknown reference type is rejected rather than stored")
    void unknown_type_is_rejected() {
        fixtures.product("DUPATTA-001");
        assertThatThrownBy(() ->
            references.link("KURTA-001", "DUPATTA-001", "FREQUENTLY_BOUGHT", 0))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Unknown reference type");
    }

    /** A real, decodable JPEG — variant generation needs actual image bytes, not a placeholder. */
    private MediaUploadService.UploadedMedia upload(String filename, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        try {
            var out = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", out);
            return mediaUpload.upload(filename, "image/jpeg", out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
