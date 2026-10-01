package com.fashion.commerce.it;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.ContentDirectory.ContentPage;
import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Website and Market targeting for locally authored pages.
 *
 * <p>{@code cms_page} keyed on store alone, so every market on a store saw the
 * same page — the Gulf home page was the Indian one, and §22's market-specific
 * content was unreachable through the built-in CMS however it was configured.
 *
 * <p>The fallback is as important as the targeting: a global page is one row,
 * and a market that needs something different adds one row that outranks it.
 * Without it every page would have to be duplicated into every market to express
 * a difference that usually does not exist.
 */
class LocalCmsScopeIT extends AbstractIntegrationTest {

    @Autowired ContentDirectory content;
    @Autowired CmsAdminService cms;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, websiteId, indiaMarket, gulfMarket, template;

    @DynamicPropertySource
    static void useLocalDelivery(DynamicPropertyRegistry registry) {
        registry.add("commerce.content.local-delivery-enabled", () -> "true");
        registry.add("commerce.content.external-pull-enabled", () -> "false");
    }

    @BeforeEach
    void world() {
        storeId = fixtures.store("CMS-SCOPE");
        jdbc.update("INSERT INTO currency (code) VALUES ('AED') ON CONFLICT DO NOTHING");

        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'CMS-WEB', 'Cms Web', 'cms-scope.example.com',
                    'https://cms-scope.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        indiaMarket = market("CMS-IN", "IN");
        gulfMarket = market("CMS-GULF", "AE");

        template = jdbc.queryForObject(
            "SELECT id FROM page_template WHERE code = 'content-page'", UUID.class);
    }

    private UUID market(String code, String country) {
        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES (?, ?, 'ACTIVE', ?, 'NONE', ?) RETURNING id
            """, UUID.class, code, code, country, code.toLowerCase());
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,?,true)",
            marketId, country);
        return jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default)
            VALUES (?, ?, 'ACTIVE', ?) RETURNING id
            """, UUID.class, websiteId, marketId, "CMS-IN".equals(code));
    }

    /**
     * A published page at one scope. Nulls mean "not narrowed to that level".
     *
     * <p>Two rows now: the page, which is the stable identity, and the published
     * version that carries its content.
     */
    private UUID publish(String code, String title, UUID websiteScope, UUID marketScope) {
        UUID pageId = jdbc.queryForObject("""
            INSERT INTO cms_page (store_id, website_id, website_market_id, template_id, code,
                                  page_type)
            VALUES (?, ?, ?, ?, ?, 'CONTENT') RETURNING id
            """, UUID.class, storeId, websiteScope, marketScope, template, code);
        UUID versionId = jdbc.queryForObject("""
            INSERT INTO cms_page_version (page_id, version_number, status, published_at)
            VALUES (?, 1, 'PUBLISHED', now()) RETURNING id
            """, UUID.class, pageId);
        jdbc.update("INSERT INTO cms_page_translation (page_version_id, locale, title) "
            + "VALUES (?, 'en-IN', ?)", versionId, title);

        UUID componentId = jdbc.queryForObject("""
            INSERT INTO cms_component (store_id, component_type, name, status, config)
            VALUES (?, 'hero', 'Hero', 'PUBLISHED', '{}') RETURNING id
            """, UUID.class, storeId);
        jdbc.update("""
            INSERT INTO cms_component_translation (component_id, locale, content)
            VALUES (?, 'en-IN', ?::jsonb)
            """, componentId, "{\"headline\":\"" + title + "\"}");
        jdbc.update("""
            INSERT INTO page_slot_component (page_version_id, slot_code, component_id, position)
            VALUES (?, 'main', ?, 0)
            """, versionId, componentId);
        return pageId;
    }

    private ContentScope scopeFor(UUID websiteMarketId) {
        return new ContentScope("CMS-SCOPE", "CMS-WEB", "CMS-IN",
            websiteId, websiteMarketId, "IN", "en-IN");
    }

    @Test
    @DisplayName("a global page serves every market of the store")
    void the_global_page_is_the_fallback() {
        publish("home", "Global Home", null, null);

        assertThat(content.page("home", scopeFor(indiaMarket)).title()).isEqualTo("Global Home");
        assertThat(content.page("home", scopeFor(gulfMarket)).title()).isEqualTo("Global Home");
    }

    @Test
    @DisplayName("a market's own page outranks the global one, for that market only")
    void the_market_page_wins_where_it_applies() {
        publish("home", "Global Home", null, null);
        publish("home", "Ramadan Home", websiteId, gulfMarket);

        // The whole point of §22: one slug, two markets, two campaigns — without
        // duplicating the page into every market that did not need its own.
        assertThat(content.page("home", scopeFor(gulfMarket)).title()).isEqualTo("Ramadan Home");
        assertThat(content.page("home", scopeFor(indiaMarket)).title()).isEqualTo("Global Home");
    }

    @Test
    @DisplayName("admin operations require a stable id when scoped pages share a code")
    void admin_addressing_is_scope_safe() {
        publish("home", "Global Home", null, null);
        UUID gulfPage = publish("home", "Ramadan Home", websiteId, gulfMarket);

        assertThatThrownBy(() -> cms.find("home", storeId))
            .hasMessageContaining("address it by page id");
        assertThat(cms.find(gulfPage)).get().extracting(CmsAdminService.PageDetail::title)
            .isEqualTo("Ramadan Home");

        cms.unpublish(gulfPage);
        assertThat(content.page("home", scopeFor(gulfMarket)).title()).isEqualTo("Global Home");
    }

    @Test
    @DisplayName("a website page sits between the market page and the global one")
    void the_website_page_is_the_middle_rung() {
        publish("home", "Global Home", null, null);
        publish("home", "Site Home", websiteId, null);
        publish("home", "Ramadan Home", websiteId, gulfMarket);

        assertThat(content.page("home", scopeFor(gulfMarket)).title()).isEqualTo("Ramadan Home");
        assertThat(content.page("home", scopeFor(indiaMarket)).title()).isEqualTo("Site Home");
    }

    @Test
    @DisplayName("another market's page never leaks into this one")
    void a_foreign_market_page_is_not_visible() {
        publish("lookbook", "Gulf Lookbook", websiteId, gulfMarket);

        // Sharing a store is not permission to be served. Without the scope
        // predicate this row would satisfy a store-keyed lookup from India.
        ContentPage page = content.page("lookbook", scopeFor(indiaMarket));

        assertThat(page.published()).isFalse();
        assertThat(page.components()).isEmpty();
    }

    @Test
    @DisplayName("a language with no authored copy falls back rather than rendering blank")
    void a_missing_translation_falls_back() {
        publish("home", "Global Home", null, null);

        // hi-IN is a language the site supports; nobody has written this page in
        // it. A plain join on the requested locale answered `published: true`
        // with a null title and every component field empty — which reads as
        // "the editors wrote nothing", and nobody investigates that.
        ContentPage page = content.page("home", new ContentScope(
            "CMS-SCOPE", "CMS-WEB", "CMS-IN", websiteId, indiaMarket, "IN", "hi-IN"));

        assertThat(page.published()).isTrue();
        assertThat(page.title()).isEqualTo("Global Home");
        assertThat(page.components()).isNotEmpty();
        assertThat(page.components().get(0).fields()).isNotEmpty();
    }

    @Test
    @DisplayName("a pre-market context still gets the global page")
    void a_store_only_context_resolves() {
        publish("home", "Global Home", null, null);

        assertThat(content.page("home", ContentScope.ofStore("CMS-SCOPE", "IN", "en-IN")).title())
            .as("a client that predates websites must keep working")
            .isEqualTo("Global Home");
    }
}
