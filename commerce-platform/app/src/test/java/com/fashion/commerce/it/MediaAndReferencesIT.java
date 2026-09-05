package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/** Wave-1 parity: media renditions with fallback, and merchandiser-curated references. */
class MediaAndReferencesIT extends AbstractIntegrationTest {

    @Autowired MediaService media;
    @Autowired ProductReferenceService references;

    UUID product, navy, red;

    @BeforeEach
    void style() {
        product = fixtures.product("KURTA-001");
        navy = fixtures.variant(product, "KURTA-001-NAVY-M");
        red  = fixtures.variant(product, "KURTA-001-RED-M");
    }

    @Test
    @DisplayName("a requested rendition is served when it exists")
    void rendition_is_served() {
        UUID asset = media.register("master/kurta.jpg", "image/jpeg", 2000, 3000);
        media.addRendition(asset, "thumbnail", "thumbs/kurta.webp", 200, 300);
        media.attachToProduct("KURTA-001", null, asset, "GALLERY", 0);

        MediaView view = media.galleryFor("KURTA-001", null, "thumbnail").getFirst();

        assertThat(view.storageKey()).isEqualTo("thumbs/kurta.webp");
        assertThat(view.width()).isEqualTo(200);
        assertThat(view.fallback()).isFalse();
    }

    @Test
    @DisplayName("a missing rendition falls back to the master and says so")
    void missing_rendition_falls_back() {
        UUID asset = media.register("master/kurta.jpg", "image/jpeg", 2000, 3000);
        media.attachToProduct("KURTA-001", null, asset, "GALLERY", 0);

        // rendition generation is asynchronous — a just-uploaded image has none yet
        MediaView view = media.galleryFor("KURTA-001", null, "thumbnail").getFirst();

        assertThat(view.storageKey())
            .as("serving the master briefly beats serving a broken image")
            .isEqualTo("master/kurta.jpg");
        assertThat(view.fallback()).isTrue();
    }

    @Test
    @DisplayName("variant photography wins over the style gallery")
    void variant_gallery_wins() {
        UUID styleShot = media.register("master/style.jpg", "image/jpeg", 2000, 3000);
        UUID navyShot  = media.register("master/navy.jpg",  "image/jpeg", 2000, 3000);
        media.attachToProduct("KURTA-001", null, styleShot, "GALLERY", 0);
        media.attachToProduct("KURTA-001", navy, navyShot,  "GALLERY", 0);

        assertThat(media.galleryFor("KURTA-001", navy, "zoom"))
            .singleElement()
            .extracting(MediaView::storageKey)
            .as("showing the style shot next to the navy swatch is the classic PDP bug")
            .isEqualTo("master/navy.jpg");
    }

    @Test
    @DisplayName("a variant without its own photography falls back to the style gallery")
    void variant_without_photography_uses_style() {
        UUID styleShot = media.register("master/style.jpg", "image/jpeg", 2000, 3000);
        media.attachToProduct("KURTA-001", null, styleShot, "GALLERY", 0);

        assertThat(media.galleryFor("KURTA-001", red, "zoom"))
            .singleElement()
            .extracting(MediaView::storageKey)
            .isEqualTo("master/style.jpg");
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
}
