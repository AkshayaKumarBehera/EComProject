package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaAssetRef;
import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultMediaUrlResolverTest {

    private MediaConfigurationService configuration;
    private DefaultMediaUrlResolver resolver;

    @BeforeEach
    void setUp() {
        configuration = mock(MediaConfigurationService.class);
        resolver = new DefaultMediaUrlResolver(configuration);
    }

    private void setEffective(String publicBase) {
        when(configuration.effective()).thenReturn(new MediaConfigurationView(1, "local",
            "http://localhost:8080/media", "", publicBase,
            "original", "thumbnail", "small", "medium", "large",
            50_000_000, List.of("image/jpeg"), Map.of(),
            "./media-storage", null, null, null, List.of(), null, null));
    }

    @Test
    void the_original_url_is_built_from_the_configured_public_base_and_original_path() {
        setEffective("https://cdn.example.com/media");
        String url = resolver.resolveOriginalUrl(new MediaAssetRef("products/sku123/shirt.webp", "shirt.webp"));
        assertThat(url).isEqualTo("https://cdn.example.com/media/original/products/sku123/shirt.webp");
    }

    @Test
    void a_variant_url_uses_the_configured_path_for_that_variant() {
        setEffective("https://cdn.example.com/media");
        String url = resolver.resolveVariantUrl(new MediaAssetRef("products/sku123/shirt.webp", "shirt.webp"), "medium");
        assertThat(url).isEqualTo("https://cdn.example.com/media/medium/products/sku123/shirt.webp");
    }

    @Test
    void no_duplicate_slashes_appear_regardless_of_how_the_base_or_key_is_slashed() {
        setEffective("https://cdn.example.com/media/");
        String url = resolver.resolveOriginalUrl(new MediaAssetRef("/products/sku123/shirt.webp", "shirt.webp"));
        assertThat(url).isEqualTo("https://cdn.example.com/media/original/products/sku123/shirt.webp");
        assertThat(url).doesNotContain("//media").doesNotContain("original//");
    }

    @Test
    void an_unsupported_variant_name_is_rejected() {
        setEffective("https://cdn.example.com/media");
        assertThatThrownBy(() -> resolver.resolveVariantUrl(new MediaAssetRef("a.jpg", "a.jpg"), "giant"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resolving_every_variant_includes_original_plus_all_four_sizes() {
        setEffective("https://cdn.example.com/media");
        var urls = resolver.resolveAllVariantUrls(new MediaAssetRef("a.jpg", "a.jpg"));
        assertThat(urls).containsOnlyKeys("original", "thumbnail", "small", "medium", "large");
    }

    @Test
    void a_local_deployment_with_no_cdn_still_resolves_via_the_base_url() {
        setEffective("http://localhost:8080/media");
        String url = resolver.resolveOriginalUrl(new MediaAssetRef("a.jpg", "a.jpg"));
        assertThat(url).isEqualTo("http://localhost:8080/media/original/a.jpg");
    }
}
