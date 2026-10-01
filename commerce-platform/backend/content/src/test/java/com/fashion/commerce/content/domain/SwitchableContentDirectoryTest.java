package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SwitchableContentDirectoryTest {
    private static final ContentDirectory.ContentScope SCOPE =
        ContentDirectory.ContentScope.ofStore("store", "IN", "en-IN");

    @Test void localFirstUsesPublishedLocalPageWithoutCallingExternal() {
        ContentDirectory local = (slug, scope) -> published(slug, "local");
        ContentDirectory external = (slug, scope) -> { throw new AssertionError("external called"); };

        var directory = new SwitchableContentDirectory(local, external, "local-first");

        assertThat(directory.page("home", SCOPE).title()).isEqualTo("local");
    }

    @Test void missingPrimaryFallsThroughToSecondary() {
        ContentDirectory local = (slug, scope) -> ContentDirectory.ContentPage.notPublished(slug);
        ContentDirectory external = (slug, scope) -> published(slug, "external");

        var directory = new SwitchableContentDirectory(local, external, "local-first");

        assertThat(directory.page("home", SCOPE).title()).isEqualTo("external");
    }

    @Test void unavailableExternalFallsBackOnlyWhenLocalHasPublishedContent() {
        ContentDirectory external = (slug, scope) -> { throw unavailable(slug); };
        var withCopy = new SwitchableContentDirectory(
            (slug, scope) -> published(slug, "cached local"), external, "external-first");
        var withoutCopy = new SwitchableContentDirectory(
            (slug, scope) -> ContentDirectory.ContentPage.notPublished(slug), external, "external-first");

        assertThat(withCopy.page("home", SCOPE).title()).isEqualTo("cached local");
        assertThatThrownBy(() -> withoutCopy.page("home", SCOPE))
            .isInstanceOf(ContentUnavailableException.class);
    }

    @Test void rejectsDisablingEveryDeliverySource() {
        assertThatThrownBy(() -> new SwitchableContentDirectory(null, null, "local-first"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static ContentDirectory.ContentPage published(String slug, String title) {
        return new ContentDirectory.ContentPage(slug, title, true, List.of());
    }

    private static ContentUnavailableException unavailable(String slug) {
        return new ContentUnavailableException(slug, "down", new RuntimeException("down"));
    }
}
