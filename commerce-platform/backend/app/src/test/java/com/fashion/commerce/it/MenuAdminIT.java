package com.fashion.commerce.it;

import com.fashion.commerce.content.api.MenuAdminService;
import com.fashion.commerce.content.api.MenuAdminService.ItemInput;
import com.fashion.commerce.content.api.MenuAdminService.MenuInput;
import com.fashion.commerce.content.api.MenuAdminService.MenuView;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Authoring the menus the storefront reads. */
class MenuAdminIT extends AbstractIntegrationTest {

    @Autowired MenuAdminService menus;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("MENU-ADM");
        jdbc.update("INSERT INTO category (code) VALUES ('women') ON CONFLICT DO NOTHING");
    }

    private MenuView newMenu() {
        return menus.createMenu(new MenuInput(storeId, null, null, "main", "Main", "HEADER", 0));
    }

    private static ItemInput item(String type, String target, String title) {
        return new ItemInput(null, null, 0, type, target, title, "en-IN", false, null, true);
    }

    @Test
    @DisplayName("a menu is created as a draft and published deliberately")
    void a_menu_starts_as_a_draft() {
        MenuView menu = newMenu();
        assertThat(menu.status()).isEqualTo("DRAFT");

        assertThat(menus.changeStatus(menu.id(), "PUBLISHED").status()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("items nest, and the tree comes back assembled")
    void items_nest() {
        MenuView menu = newMenu();
        var women = menus.saveItem(menu.id(), item("CATEGORY", "women", "Women"));
        menus.saveItem(menu.id(), new ItemInput(null, women.id(), 0, "URL",
            "https://x/kurtas", "Kurtas", "en-IN", false, null, true));

        MenuView loaded = menus.menu(menu.id());
        assertThat(loaded.items()).hasSize(1);
        assertThat(loaded.items().get(0).children()).extracting(i -> i.title())
            .containsExactly("Kurtas");
    }

    @Test
    @DisplayName("a link to a category that does not exist is refused at save time")
    void a_dead_link_is_refused() {
        MenuView menu = newMenu();

        // Unvalidated, this renders as a dead link to a shopper and as nothing at
        // all to the author, who is the only one who can still fix it cheaply.
        assertThatThrownBy(() -> menus.saveItem(menu.id(), item("CATEGORY", "no-such", "Nope")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("No category with code");
    }

    @Test
    @DisplayName("a relative or absolute URL is accepted; anything else is not")
    void urls_are_checked() {
        MenuView menu = newMenu();
        menus.saveItem(menu.id(), item("URL", "/in/c/sale", "Sale"));

        assertThatThrownBy(() -> menus.saveItem(menu.id(), item("URL", "javascript:alert(1)", "X")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("absolute");
    }

    @Test
    @DisplayName("an item cannot be reparented into another menu")
    void a_foreign_parent_is_refused() {
        MenuView main = newMenu();
        MenuView footer = menus.createMenu(
            new MenuInput(storeId, null, null, "footer", "Footer", "FOOTER", 0));
        var inMain = menus.saveItem(main.id(), item("URL", "https://x", "Link"));

        assertThatThrownBy(() -> menus.saveItem(footer.id(), new ItemInput(null, inMain.id(), 0,
                "URL", "https://y", "Child", "en-IN", false, null, true)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("different menu");
    }

    @Test
    @DisplayName("a stale save is refused rather than overwriting")
    void concurrent_edits_conflict() {
        MenuView menu = newMenu();
        long stale = menu.rowVersion();
        menus.updateMenu(menu.id(), new MenuInput(storeId, null, null, "main", "Renamed",
            "HEADER", stale));

        assertThatThrownBy(() -> menus.updateMenu(menu.id(), new MenuInput(storeId, null, null,
                "main", "Renamed again", "HEADER", stale)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("changed by someone else");
    }

    @Test
    @DisplayName("the author's view keeps switched-off items; the storefront's does not")
    void inactive_items_stay_visible_to_the_author() {
        MenuView menu = newMenu();
        var link = menus.saveItem(menu.id(), item("URL", "https://x", "Link"));
        menus.saveItem(menu.id(), new ItemInput(link.id(), null, 0, "URL", "https://x",
            "Link", "en-IN", false, null, false));

        // Hidden from an author, the only way back from switching an item off is
        // to create it again.
        assertThat(menus.menu(menu.id()).items()).extracting(i -> i.active())
            .containsExactly(false);
    }

    @Test
    @DisplayName("removing a section removes what was under it")
    void deleting_cascades_to_children() {
        MenuView menu = newMenu();
        var women = menus.saveItem(menu.id(), item("CATEGORY", "women", "Women"));
        menus.saveItem(menu.id(), new ItemInput(null, women.id(), 0, "URL", "https://x",
            "Kurtas", "en-IN", false, null, true));

        menus.deleteItem(menu.id(), women.id());

        assertThat(menus.menu(menu.id()).items()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM navigation_node WHERE menu_id = ?",
            Long.class, menu.id())).isZero();
    }
}
