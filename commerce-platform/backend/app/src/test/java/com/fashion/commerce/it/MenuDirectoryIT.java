package com.fashion.commerce.it;

import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.content.api.MenuDirectory;
import com.fashion.commerce.content.api.MenuDirectory.Menu;
import com.fashion.commerce.content.api.MenuDirectory.MenuItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Menus over the navigation tree that has existed since V1 and been read by
 * nothing.
 *
 * <p>The storefront's navigation comes from the category tree, which is why the
 * gap went unnoticed — and why a merchandiser cannot put a CMS page or a
 * campaign link in the main menu at all. These cover the cases the category tree
 * cannot express.
 */
class MenuDirectoryIT extends AbstractIntegrationTest {

    @Autowired MenuDirectory menus;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, websiteId, indiaMarket, gulfMarket;

    @BeforeEach
    void world() {
        storeId = fixtures.store("MENU-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'MENU-WEB', 'Menu Web', 'menu.example.com', 'https://menu.example.com',
                    'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        indiaMarket = market("MENU-IN", "IN");
        gulfMarket = market("MENU-GULF", "AE");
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
            """, UUID.class, websiteId, marketId, "MENU-IN".equals(code));
    }

    private UUID menu(String code, String name, UUID websiteScope, UUID marketScope) {
        return jdbc.queryForObject("""
            INSERT INTO cms_menu (store_id, website_id, website_market_id, code, name,
                                  location, status)
            VALUES (?, ?, ?, ?, ?, 'HEADER', 'PUBLISHED') RETURNING id
            """, UUID.class, storeId, websiteScope, marketScope, code, name);
    }

    private UUID item(UUID menuId, UUID parentId, int position, String type, String title,
                      UUID categoryId, UUID pageId, String url) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO navigation_node (store_id, menu_id, parent_id, position, link_type,
                                         category_id, page_id, external_url)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
            """, UUID.class, storeId, menuId, parentId, position, type, categoryId, pageId, url);
        jdbc.update("INSERT INTO navigation_node_translation (node_id, locale, title) "
            + "VALUES (?, 'en-IN', ?)", id, title);
        return id;
    }

    private ContentScope scope(UUID websiteMarketId) {
        return new ContentScope("MENU-STORE", "MENU-WEB", "MENU-IN",
            websiteId, websiteMarketId, "IN", "en-IN");
    }

    @Test
    @DisplayName("a menu carries category, page and external links side by side")
    void mixed_link_types_in_one_menu() {
        UUID category = jdbc.queryForObject("""
            INSERT INTO category (code) VALUES ('women')
             ON CONFLICT (code) DO UPDATE SET code = EXCLUDED.code RETURNING id
            """, UUID.class);
        UUID template = jdbc.queryForObject(
            "SELECT id FROM page_template WHERE code='content-page'", UUID.class);
        UUID page = jdbc.queryForObject("""
            INSERT INTO cms_page (store_id, template_id, code, page_type)
            VALUES (?, ?, 'size-guide', 'CONTENT') RETURNING id
            """, UUID.class, storeId, template);

        UUID menuId = menu("main", "Main", null, null);
        item(menuId, null, 0, "CATEGORY", "Women", category, null, null);
        item(menuId, null, 1, "PAGE", "Size guide", null, page, null);
        item(menuId, null, 2, "URL", "Careers", null, null, "https://careers.example.com");

        Menu menu = menus.menu("main", scope(indiaMarket)).orElseThrow();

        // The category tree cannot express any of the last two, which is exactly
        // why a merchandiser could not build a real menu before this.
        assertThat(menu.items()).extracting(MenuItem::title)
            .containsExactly("Women", "Size guide", "Careers");
        assertThat(menu.items()).extracting(i -> i.type().name())
            .containsExactly("CATEGORY", "PAGE", "URL");
        assertThat(menu.items()).extracting(MenuItem::target)
            .containsExactly("women", "size-guide", "https://careers.example.com");
    }

    @Test
    @DisplayName("children nest under their parent in position order")
    void the_tree_is_assembled() {
        UUID menuId = menu("main", "Main", null, null);
        UUID women = item(menuId, null, 0, "NONE", "Women", null, null, null);
        item(menuId, women, 1, "URL", "Sarees", null, null, "https://x/sarees");
        item(menuId, women, 0, "URL", "Kurtas", null, null, "https://x/kurtas");

        Menu menu = menus.menu("main", scope(indiaMarket)).orElseThrow();

        assertThat(menu.items()).hasSize(1);
        assertThat(menu.items().get(0).children()).extracting(MenuItem::title)
            .containsExactly("Kurtas", "Sarees");
    }

    @Test
    @DisplayName("a market's own menu outranks the store's, for that market only")
    void scope_precedence_applies() {
        UUID global = menu("main", "Global", null, null);
        item(global, null, 0, "URL", "Global link", null, null, "https://x/global");
        UUID gulf = menu("main", "Gulf", websiteId, gulfMarket);
        item(gulf, null, 0, "URL", "Gulf link", null, null, "https://x/gulf");

        assertThat(menus.menu("main", scope(gulfMarket)).orElseThrow().items())
            .extracting(MenuItem::title).containsExactly("Gulf link");
        assertThat(menus.menu("main", scope(indiaMarket)).orElseThrow().items())
            .extracting(MenuItem::title).containsExactly("Global link");
    }

    @Test
    @DisplayName("a switched-off item takes its children with it rather than promoting them")
    void an_inactive_branch_disappears_whole() {
        UUID menuId = menu("main", "Main", null, null);
        UUID women = item(menuId, null, 0, "NONE", "Women", null, null, null);
        item(menuId, women, 0, "URL", "Kurtas", null, null, "https://x/kurtas");
        jdbc.update("UPDATE navigation_node SET is_active = false WHERE id = ?", women);

        // A sub-item that suddenly appears as a top-level entry is worse than one
        // that disappears with its section.
        assertThat(menus.menu("main", scope(indiaMarket)).orElseThrow().items()).isEmpty();
    }

    @Test
    @DisplayName("a draft menu is not served")
    void only_published_menus_are_served() {
        UUID menuId = menu("main", "Main", null, null);
        item(menuId, null, 0, "URL", "Link", null, null, "https://x");
        jdbc.update("UPDATE cms_menu SET status = 'DRAFT' WHERE id = ?", menuId);

        assertThat(menus.menu("main", scope(indiaMarket))).isEmpty();
    }

    @Test
    @DisplayName("an untranslated item falls back to its code rather than rendering blank")
    void a_missing_title_falls_back() {
        UUID category = jdbc.queryForObject("""
            INSERT INTO category (code) VALUES ('men')
             ON CONFLICT (code) DO UPDATE SET code = EXCLUDED.code RETURNING id
            """, UUID.class);
        UUID menuId = menu("main", "Main", null, null);
        UUID id = jdbc.queryForObject("""
            INSERT INTO navigation_node (store_id, menu_id, position, link_type, category_id)
            VALUES (?, ?, 0, 'CATEGORY', ?) RETURNING id
            """, UUID.class, storeId, menuId, category);
        assertThat(id).isNotNull();

        assertThat(menus.menu("main", scope(indiaMarket)).orElseThrow().items())
            .extracting(MenuItem::title).containsExactly("men");
    }

    /** Same row as {@link #menu}, with the slot chosen rather than assumed. */
    private UUID menuAt(String code, String location, UUID websiteScope, UUID marketScope) {
        return jdbc.queryForObject("""
            INSERT INTO cms_menu (store_id, website_id, website_market_id, code, name,
                                  location, status)
            VALUES (?, ?, ?, ?, ?, ?, 'PUBLISHED') RETURNING id
            """, UUID.class, storeId, websiteScope, marketScope, code, code, location);
    }

    @Test
    @DisplayName("the header is found by its slot, whatever the menu is called")
    void a_menu_is_found_by_location() {
        UUID menuId = menuAt("autumn-relaunch-nav", "HEADER", null, null);
        item(menuId, null, 0, "URL", "Gifting", null, null, "https://x/gifting");

        // The storefront asks for the slot because that is the question it has.
        // Nothing in the schema makes the code a convention it could rely on.
        Menu found = menus.menuAt("HEADER", scope(indiaMarket)).orElseThrow();
        assertThat(found.code()).isEqualTo("autumn-relaunch-nav");
        assertThat(found.items()).extracting(MenuItem::title).containsExactly("Gifting");
    }

    @Test
    @DisplayName("a footer menu does not answer a request for the header")
    void slots_do_not_bleed() {
        UUID menuId = menuAt("legal", "FOOTER", null, null);
        item(menuId, null, 0, "URL", "Terms", null, null, "https://x/terms");

        assertThat(menus.menuAt("HEADER", scope(indiaMarket))).isEmpty();
        assertThat(menus.menuAt("FOOTER", scope(indiaMarket))).isNotEmpty();
    }

    @Test
    @DisplayName("the narrowest scope wins the slot, exactly as it wins by code")
    void location_lookup_keeps_scope_precedence() {
        item(menuAt("store-wide", "HEADER", null, null), null, 0,
            "URL", "Store link", null, null, "https://x/store");
        item(menuAt("gulf-only", "HEADER", websiteId, gulfMarket), null, 0,
            "URL", "Gulf link", null, null, "https://x/gulf");

        assertThat(menus.menuAt("HEADER", scope(gulfMarket)).orElseThrow().items())
            .extracting(MenuItem::title).containsExactly("Gulf link");
        // India has no menu of its own, so it still sees the store's.
        assertThat(menus.menuAt("HEADER", scope(indiaMarket)).orElseThrow().items())
            .extracting(MenuItem::title).containsExactly("Store link");
    }

    @Test
    @DisplayName("two menus claiming one slot resolve the same way every time")
    void a_contested_slot_is_decided_not_left_to_chance() {
        // Nothing in the schema stops this, so the tie has to be broken by
        // something stable rather than by the order the rows come back in.
        item(menuAt("b-nav", "HEADER", null, null), null, 0,
            "URL", "B", null, null, "https://x/b");
        item(menuAt("a-nav", "HEADER", null, null), null, 0,
            "URL", "A", null, null, "https://x/a");

        for (int attempt = 0; attempt < 3; attempt++) {
            assertThat(menus.menuAt("HEADER", scope(indiaMarket)).orElseThrow().code())
                .isEqualTo("a-nav");
        }
    }

    @Test
    @DisplayName("a draft menu does not fill the slot")
    void only_published_menus_fill_a_slot() {
        UUID menuId = menuAt("main", "HEADER", null, null);
        item(menuId, null, 0, "URL", "Link", null, null, "https://x");
        jdbc.update("UPDATE cms_menu SET status = 'DRAFT' WHERE id = ?", menuId);

        assertThat(menus.menuAt("HEADER", scope(indiaMarket))).isEmpty();
    }
}
