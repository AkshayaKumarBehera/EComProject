package com.fashion.commerce.it;

import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.CmsAdminService.ComponentInput;
import com.fashion.commerce.content.api.CmsAdminService.PageInput;
import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A live page is never edited in place.
 *
 * <p>{@code update()} used to set the serving row to DRAFT, so an editor fixing
 * a typo took the page off the storefront until somebody remembered to publish
 * it again — and nothing said so. An edit now becomes a staged version while the
 * online one keeps serving, and a content manager's approval swaps them.
 */
class CmsStagingIT extends AbstractIntegrationTest {

    @Autowired CmsAdminService cms;
    @Autowired ContentDirectory content;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;

    @DynamicPropertySource
    static void useLocalDelivery(DynamicPropertyRegistry registry) {
        registry.add("commerce.content.local-delivery-enabled", () -> "true");
        registry.add("commerce.content.external-pull-enabled", () -> "false");
    }

    @BeforeEach
    void world() {
        storeId = fixtures.store("CMS-STAGE");
    }

    /** Reads the version it was shown first, as a client does. */
    private PageInput pageWith(String headline) {
        var shown = cms.find("home", storeId);
        UUID expectedId = shown.map(CmsAdminService.PageDetail::versionId).orElse(null);
        long expected = shown.map(CmsAdminService.PageDetail::rowVersion).orElse(0L);
        return new PageInput(storeId, null, null, null, "Home", "en-IN", "CONTENT", null, null,
            List.of(new ComponentInput(null, "hero", "Hero", "main", 0,
                Map.of("headline", headline))),
            null, null, expectedId, expected);
    }

    private long currentVersion() {
        return cms.find("home", storeId).orElseThrow().rowVersion();
    }

    private UUID currentVersionId() {
        return cms.find("home", storeId).orElseThrow().versionId();
    }

    private String liveHeadline() {
        var page = content.page("home", ContentScope.ofStore("CMS-STAGE", "IN", "en-IN"));
        if (!page.published() || page.components().isEmpty()) return null;
        return String.valueOf(page.components().get(0).fields().get("headline"));
    }

    private void goLive() {
        cms.create("home", pageWith("Original headline"), false);
        cms.publish("home", storeId);
    }

    @Test
    @DisplayName("editing a live page leaves it serving, unchanged")
    void an_edit_does_not_disturb_the_live_page() {
        goLive();
        assertThat(liveHeadline()).isEqualTo("Original headline");

        cms.update("home", pageWith("Edited headline"), false);

        // The whole point. Before, this call took the page off the storefront.
        assertThat(liveHeadline())
            .as("the shopper keeps seeing the approved version while the edit waits")
            .isEqualTo("Original headline");
    }

    @Test
    @DisplayName("the edit waits in staged status")
    void an_edit_is_staged() {
        goLive();
        cms.update("home", pageWith("Edited headline"), false);

        assertThat(jdbc.queryForList(
            """
            SELECT v.status FROM cms_page_version v JOIN cms_page p ON p.id = v.page_id
             WHERE p.code = 'home' AND p.store_id = ? ORDER BY v.status
            """, String.class, storeId))
            .containsExactly("PENDING_APPROVAL", "PUBLISHED");
    }

    @Test
    @DisplayName("approval puts the edit online and retires the version it replaced")
    void approval_swaps_the_versions() {
        goLive();
        cms.update("home", pageWith("Edited headline"), false);

        cms.approve("home", storeId, currentVersionId(), currentVersion());

        assertThat(liveHeadline()).isEqualTo("Edited headline");
        // The superseded version is archived, not deleted: what was serving
        // yesterday is what an audit asks about.
        assertThat(jdbc.queryForList(
            """
            SELECT v.status FROM cms_page_version v JOIN cms_page p ON p.id = v.page_id
             WHERE p.code = 'home' AND p.store_id = ? ORDER BY v.status
            """, String.class, storeId))
            .containsExactly("ARCHIVED", "PUBLISHED");
    }

    @Test
    @DisplayName("a second edit rewrites the staged version rather than stacking another")
    void edits_accumulate_in_one_staged_version() {
        goLive();
        cms.update("home", pageWith("First edit"), false);
        cms.update("home", pageWith("Second edit"), false);

        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM cms_page_version v JOIN cms_page p ON p.id = v.page_id
             WHERE p.code = 'home' AND p.store_id = ? AND v.status = 'PENDING_APPROVAL'
            """, Long.class, storeId)).isEqualTo(1);

        cms.approve("home", storeId, currentVersionId(), currentVersion());
        assertThat(liveHeadline()).isEqualTo("Second edit");
    }

    @Test
    @DisplayName("publishing cannot be used to skip approval")
    void publish_will_not_promote_a_staged_edit() {
        goLive();
        cms.update("home", pageWith("Edited headline"), false);

        // Otherwise the approval requirement is decoration: an author routes
        // their own change to a live page around it by calling publish.
        assertThatThrownBy(() -> cms.publish("home", storeId))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("needs approval");

        assertThat(liveHeadline()).isEqualTo("Original headline");
    }

    @Test
    @DisplayName("approving when nothing is staged is refused rather than silently doing nothing")
    void approving_nothing_is_an_error() {
        goLive();

        assertThatThrownBy(() -> cms.approve("home", storeId, currentVersionId(), currentVersion()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("no staged version");
    }

    @Test
    @DisplayName("the page keeps its id across an approval, so a reference to it survives")
    void the_page_identity_is_stable() {
        goLive();
        UUID before = jdbc.queryForObject(
            "SELECT id FROM cms_page WHERE code = 'home' AND store_id = ?", UUID.class, storeId);

        cms.update("home", pageWith("Edited headline"), false);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        UUID after = jdbc.queryForObject(
            "SELECT id FROM cms_page WHERE code = 'home' AND store_id = ?", UUID.class, storeId);

        // The whole reason for splitting page from version. When a staged row
        // *became* the live row, this id changed at every approval — and
        // navigation_node.page_id, or the ERD's CMS_MENU_ITEM.page_id, would
        // have dangled the first time an editor got a change approved.
        assertThat(after).isEqualTo(before);

        // And the history is on the page, not scattered across former pages.
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM cms_page_version WHERE page_id = ?", Long.class, after))
            .isEqualTo(2);
    }

    @Test
    @DisplayName("a menu node pointing at a page still resolves after approval")
    void a_reference_to_the_page_survives_approval() {
        goLive();
        UUID pageId = jdbc.queryForObject(
            "SELECT id FROM cms_page WHERE code = 'home' AND store_id = ?", UUID.class, storeId);
        jdbc.update("""
            INSERT INTO navigation_node (store_id, position, link_type, page_id)
            VALUES (?, 0, 'PAGE', ?)
            """, storeId, pageId);

        cms.update("home", pageWith("Edited headline"), false);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        // navigation_node.page_id is a real foreign key. Under the old model the
        // row it pointed at was archived and a new one took over, so the link
        // silently referred to history.
        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM navigation_node n JOIN cms_page p ON p.id = n.page_id
             WHERE n.store_id = ? AND p.code = 'home'
            """, Long.class, storeId)).isEqualTo(1);
    }

    @Test
    @DisplayName("a second author saving over a stale version is refused, not merged")
    void a_stale_save_conflicts() {
        goLive();
        UUID staleId = currentVersionId();      // both authors load the page
        long stale = currentVersion();
        cms.update("home", pageWith("First author"), false);

        // The second save still carries the version they were shown. Without the
        // check this deleted the first author's components and replaced them,
        // with nothing told to either of them.
        PageInput second = new PageInput(storeId, null, null, null, "Home", "en-IN", "CONTENT",
            null, null, List.of(new ComponentInput(null, "hero", "Hero", null, 0,
                Map.of("headline", "Second author"))), null, null, staleId, stale);

        assertThatThrownBy(() -> cms.update("home", second, false))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");

        cms.approve("home", storeId, currentVersionId(), currentVersion());
        assertThat(liveHeadline()).isEqualTo("First author");
    }

    @Test
    @DisplayName("approving a version that was rewritten after review is refused")
    void approving_a_moved_version_conflicts() {
        goLive();
        cms.update("home", pageWith("Reviewed"), false);
        UUID reviewedId = currentVersionId();
        long reviewed = currentVersion();

        // The author keeps working after the manager opened it.
        cms.update("home", pageWith("Changed after review"), false);

        // Approving the version they read would put live something nobody read —
        // the very failure the approval gate exists to prevent, arriving through
        // the gate itself.
        assertThatThrownBy(() -> cms.approve("home", storeId, reviewedId, reviewed))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");
    }

    @Test
    @DisplayName("a page that has never been online is edited directly")
    void a_draft_is_edited_in_place() {
        cms.create("home", pageWith("Draft headline"), false);
        cms.update("home", pageWith("Revised draft"), false);

        assertThat(jdbc.queryForList("""
            SELECT v.status FROM cms_page_version v JOIN cms_page p ON p.id = v.page_id
             WHERE p.code = 'home' AND p.store_id = ?
            """, String.class, storeId))
            .as("nothing is live, so there is nothing to protect")
            .containsExactly("DRAFT");

        cms.publish("home", storeId);
        assertThat(liveHeadline()).isEqualTo("Revised draft");
    }
}
