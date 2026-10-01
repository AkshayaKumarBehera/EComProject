package com.fashion.commerce.it;

import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.CmsAdminService.ComponentInput;
import com.fashion.commerce.content.api.CmsAdminService.PageInput;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Templates that actually constrain a page.
 *
 * <p>{@code page_template} and {@code template_slot} have existed since V1 and
 * were read by nothing: every component went into a slot literally named
 * {@code main} because the writer hard-coded it. A slot name that is never
 * checked is free text that renders nothing when it is wrong — the component
 * saves, the page comes out empty, and the author has no way to tell why.
 */
class CmsTemplateSlotIT extends AbstractIntegrationTest {

    @Autowired CmsAdminService cms;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CMS-TPL");
    }

    private PageInput page(String templateCode, ComponentInput... components) {
        return new PageInput(storeId, null, null, templateCode, "Home", "en-IN", "CONTENT",
            null, null, List.of(components), null, null, null, 0);
    }

    private static ComponentInput component(String type, String slot) {
        return new ComponentInput(null, type, type + " block", slot, 0,
            Map.of("headline", "x"));
    }

    @Test
    @DisplayName("the templates and their slots are readable")
    void templates_are_exposed() {
        assertThat(cms.templates()).extracting(CmsAdminService.TemplateView::code)
            .contains("content-page", "landing-page");

        var landing = cms.templates().stream()
            .filter(t -> t.code().equals("landing-page")).findFirst().orElseThrow();
        assertThat(landing.slots()).extracting(CmsAdminService.SlotView::slotCode)
            .containsExactly("hero", "main", "footer-band");
    }

    @Test
    @DisplayName("a component in a slot the template does not have is refused")
    void an_unknown_slot_is_refused() {
        assertThatThrownBy(() ->
            cms.create("home", page("landing-page", component("hero", "sidebar")), false))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("is not a slot on this template");
    }

    @Test
    @DisplayName("a slot that accepts only some types refuses the others")
    void a_disallowed_component_type_is_refused() {
        // footer-band takes banners. A hero saved there would render nowhere.
        assertThatThrownBy(() ->
            cms.create("home", page("landing-page", component("hero", "footer-band")), false))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("accepts");
    }

    @Test
    @DisplayName("a slot with no restriction takes anything")
    void an_unconstrained_slot_accepts_any_type() {
        cms.create("home", page("landing-page", component("richText", "main")), false);

        assertThat(jdbc.queryForObject("""
            SELECT slot_code FROM page_slot_component psc
              JOIN cms_page_version v ON v.id = psc.page_version_id
              JOIN cms_page p ON p.id = v.page_id WHERE p.code = 'home'
            """, String.class)).isEqualTo("main");
    }

    @Test
    @DisplayName("a component with no slot named takes the template's first")
    void the_first_slot_is_the_default() {
        cms.create("home", page("landing-page", component("hero", null)), false);

        // Not the literal "main": that is a slot this template has, but it is not
        // the one an editor means by "the top of the page".
        assertThat(jdbc.queryForObject("""
            SELECT slot_code FROM page_slot_component psc
              JOIN cms_page_version v ON v.id = psc.page_version_id
              JOIN cms_page p ON p.id = v.page_id WHERE p.code = 'home'
            """, String.class)).isEqualTo("hero");
    }

    @Test
    @DisplayName("an unknown template is refused rather than silently substituted")
    void an_unknown_template_is_refused() {
        assertThatThrownBy(() ->
            cms.create("home", page("no-such-template", component("hero", null)), false))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("is not a page template");
    }

    @Test
    @DisplayName("pages authored before templates were chosen still default correctly")
    void the_default_template_is_content_page() {
        cms.create("home", page(null, component("hero", null)), false);

        assertThat(jdbc.queryForObject("""
            SELECT t.code FROM cms_page p JOIN page_template t ON t.id = p.template_id
             WHERE p.code = 'home'
            """, String.class)).isEqualTo("content-page");
    }
}
