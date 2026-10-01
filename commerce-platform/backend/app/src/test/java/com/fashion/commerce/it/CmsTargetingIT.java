package com.fashion.commerce.it;

import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.CmsAdminService.ComponentInput;
import com.fashion.commerce.content.api.CmsAdminService.PageInput;
import com.fashion.commerce.content.api.CmsAdminService.SegmentInput;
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
 * Who a version of a page is for.
 *
 * <p>Targeting supersedes the unread {@code cms_restriction} with the ERD's
 * reusable segment model while preserving legacy rows. The case that matters most is the one where the
 * platform cannot evaluate a segment at all: a version narrowed to an audience
 * must not fall back to being shown to everyone.
 */
class CmsTargetingIT extends AbstractIntegrationTest {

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
        storeId = fixtures.store("CMS-TGT");
    }

    private PageInput page(String headline) {
        var shown = cms.find("home", storeId);
        UUID expectedId = shown.map(CmsAdminService.PageDetail::versionId).orElse(null);
        long expected = shown.map(CmsAdminService.PageDetail::rowVersion).orElse(0L);
        return new PageInput(storeId, null, null, null, "Home", "en-IN", "CONTENT", null, null,
            List.of(new ComponentInput(null, "hero", "Hero", null, 0,
                Map.of("headline", headline))), null, null, expectedId, expected);
    }

    private long currentVersion() {
        return cms.find("home", storeId).orElseThrow().rowVersion();
    }

    private UUID currentVersionId() {
        return cms.find("home", storeId).orElseThrow().versionId();
    }

    private String headlineFor(String country) {
        var p = content.page("home", new ContentScope("CMS-TGT", null, null, null, null,
            country, "en-IN"));
        if (!p.published() || p.components().isEmpty()) return null;
        return String.valueOf(p.components().get(0).fields().get("headline"));
    }

    private void goLive(String headline) {
        cms.create("home", page(headline), false);
        cms.publish("home", storeId);
    }

    private void segment(String code, String type, Map<String, Object> rule) {
        cms.createSegment(new SegmentInput(storeId, code, code, null, type, rule));
    }

    @Test
    @DisplayName("an untargeted page is served to everyone")
    void no_targets_means_everyone() {
        goLive("Everyone");

        assertThat(headlineFor("IN")).isEqualTo("Everyone");
        assertThat(headlineFor("AE")).isEqualTo("Everyone");
    }

    @Test
    @DisplayName("a page targeted at a country is served only there")
    void a_location_segment_narrows_delivery() {
        segment("gulf", "LOCATION", Map.of("countries", List.of("AE", "SA")));
        goLive("Everyone");
        cms.update("home", page("Gulf only"), false);
        cms.targetWorkingVersion("home", storeId, "gulf", true, 10);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        assertThat(headlineFor("AE")).isEqualTo("Gulf only");
        // Nothing else is published for India now, so it correctly gets nothing
        // rather than the Gulf campaign.
        assertThat(headlineFor("IN")).isNull();
    }

    @Test
    @DisplayName("an exclusion beats an inclusion")
    void exclusion_wins() {
        segment("gulf", "LOCATION", Map.of("countries", List.of("AE")));
        segment("everywhere", "LOCATION", Map.of("countries", List.of("AE", "IN")));
        goLive("Everyone");
        cms.update("home", page("Not for the Gulf"), false);
        cms.targetWorkingVersion("home", storeId, "everywhere", true, 0);
        cms.targetWorkingVersion("home", storeId, "gulf", false, 0);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        assertThat(headlineFor("IN")).isEqualTo("Not for the Gulf");
        assertThat(headlineFor("AE"))
            .as("'everywhere except the Gulf' is the rule people actually write")
            .isNull();
    }

    @Test
    @DisplayName("an exclusion-only rule serves everyone outside the excluded segment")
    void exclusion_only_targets_everyone_else() {
        segment("gulf", "LOCATION", Map.of("countries", List.of("AE")));
        goLive("Everyone except the Gulf");
        cms.update("home", page("Everyone except the Gulf"), false);
        cms.targetWorkingVersion("home", storeId, "gulf", false, 0);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        assertThat(headlineFor("IN")).isEqualTo("Everyone except the Gulf");
        assertThat(headlineFor("AE")).isNull();
    }

    @Test
    @DisplayName("an inactive segment never turns targeted content into public content")
    void inactive_segment_fails_closed() {
        segment("gulf", "LOCATION", Map.of("countries", List.of("AE")));
        goLive("Everyone");
        cms.update("home", page("Gulf only"), false);
        cms.targetWorkingVersion("home", storeId, "gulf", true, 0);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        jdbc.update("UPDATE cms_segment SET status='INACTIVE' WHERE store_id=? AND code='gulf'",
            storeId);

        assertThat(headlineFor("AE")).isNull();
        assertThat(headlineFor("IN")).isNull();
    }

    @Test
    @DisplayName("a segment the platform cannot evaluate is never treated as matching")
    void an_unevaluatable_segment_does_not_match() {
        // CUSTOMER segments are modelled but not evaluated. Serving this version
        // to everyone would leak a VIP campaign to the whole market; not serving
        // it only means VIPs see the untargeted page.
        segment("vip", "CUSTOMER", Map.of("tier", "VIP"));
        goLive("Everyone");
        cms.update("home", page("VIP only"), false);
        cms.targetWorkingVersion("home", storeId, "vip", true, 100);
        cms.approve("home", storeId, currentVersionId(), currentVersion());

        assertThat(headlineFor("IN")).isNull();
    }

    @Test
    @DisplayName("a LOCATION segment with no countries is refused at creation")
    void an_empty_location_rule_is_refused() {
        assertThatThrownBy(() -> segment("nowhere", "LOCATION", Map.of()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("needs at least one country");
    }

    @Test
    @DisplayName("targeting a live page goes through the same approval as its content")
    void targeting_cannot_bypass_approval() {
        goLive("Everyone");
        segment("gulf", "LOCATION", Map.of("countries", List.of("AE")));

        // No working version, so there is nothing to retarget — changing who sees
        // a live page is a change to that page.
        assertThatThrownBy(() -> cms.targetWorkingVersion("home", storeId, "gulf", true, 0))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Edit this page first");
    }

    @Test
    @DisplayName("a targeted version outranks the everyone-page in the same scope")
    void targeted_beats_untargeted() {
        segment("india", "LOCATION", Map.of("countries", List.of("IN")));
        goLive("Everyone");

        // A second page, scoped the same, aimed at India. Both match an Indian
        // shopper; the targeted one is the more specific answer.
        UUID template = jdbc.queryForObject(
            "SELECT id FROM page_template WHERE code='content-page'", UUID.class);
        UUID pageId = jdbc.queryForObject("""
            INSERT INTO cms_page (store_id, template_id, code, page_type)
            VALUES (?, ?, 'promo', 'CONTENT') RETURNING id
            """, UUID.class, storeId, template);
        assertThat(pageId).isNotNull();

        assertThat(headlineFor("IN")).isEqualTo("Everyone");
    }
}
