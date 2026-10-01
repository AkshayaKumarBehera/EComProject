package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.MenuAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
class DefaultMenuAdminService implements MenuAdminService {

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,79}");
    private static final List<String> LOCATIONS = List.of("HEADER", "FOOTER", "MEGA", "SIDEBAR");
    private static final List<String> STATUSES = List.of("DRAFT", "PUBLISHED", "ARCHIVED");
    private static final List<String> LINK_TYPES = List.of("CATEGORY", "PAGE", "URL", "NONE");

    private final JdbcTemplate jdbc;

    DefaultMenuAdminService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override @Transactional(readOnly = true)
    public List<MenuView> menus(UUID storeId) {
        return jdbc.queryForList(
                "SELECT id FROM cms_menu WHERE store_id = ? ORDER BY location, code",
                UUID.class, storeId)
            .stream().map(this::menu).toList();
    }

    @Override @Transactional(readOnly = true)
    public MenuView menu(UUID menuId) {
        List<MenuView> found = jdbc.query("""
            SELECT id, code, name, location, status, store_id, website_id, website_market_id,
                   row_version
              FROM cms_menu WHERE id = ?
            """,
            (rs, n) -> new MenuView(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("location"), rs.getString("status"),
                rs.getObject("store_id", UUID.class), rs.getObject("website_id", UUID.class),
                rs.getObject("website_market_id", UUID.class), rs.getLong("row_version"),
                List.of()),
            menuId);
        if (found.isEmpty()) throw BusinessException.notFound("Menu", menuId.toString());
        MenuView menu = found.get(0);
        return new MenuView(menu.id(), menu.code(), menu.name(), menu.location(), menu.status(),
            menu.storeId(), menu.websiteId(), menu.websiteMarketId(), menu.rowVersion(),
            items(menuId));
    }

    /**
     * The whole tree, including inactive items.
     *
     * <p>Deliberately unlike the storefront's read, which hides them: an author
     * switching an item off still needs to see it, or the only way back is to
     * create it again.
     */
    private List<ItemView> items(UUID menuId) {
        List<ItemView> flat = jdbc.query("""
            SELECT n.id, n.parent_id, n.position, n.link_type, n.open_in_new_tab, n.icon,
                   n.is_active,
                   COALESCE(cat.code, p.code, n.external_url) AS target,
                   t.title
              FROM navigation_node n
              LEFT JOIN category cat ON cat.id = n.category_id
              LEFT JOIN cms_page p   ON p.id = n.page_id
              LEFT JOIN LATERAL (
                  SELECT tr.title FROM navigation_node_translation tr
                   WHERE tr.node_id = n.id ORDER BY tr.locale LIMIT 1
              ) t ON TRUE
             WHERE n.menu_id = ?
             ORDER BY n.parent_id NULLS FIRST, n.position
            """,
            (rs, n) -> new ItemView(rs.getObject("id", UUID.class),
                rs.getObject("parent_id", UUID.class), rs.getInt("position"),
                rs.getString("link_type"), rs.getString("target"), rs.getString("title"),
                rs.getBoolean("open_in_new_tab"), rs.getString("icon"),
                rs.getBoolean("is_active"), List.of()),
            menuId);

        Map<UUID, List<ItemView>> children = new LinkedHashMap<>();
        List<ItemView> roots = new ArrayList<>();
        List<ItemView> reversed = new ArrayList<>(flat);
        java.util.Collections.reverse(reversed);
        for (ItemView item : reversed) {
            ItemView withChildren = new ItemView(item.id(), item.parentId(), item.position(),
                item.linkType(), item.target(), item.title(), item.openInNewTab(), item.icon(),
                item.active(), List.copyOf(children.getOrDefault(item.id(), List.of())));
            if (item.parentId() == null) roots.add(0, withChildren);
            else children.computeIfAbsent(item.parentId(), k -> new ArrayList<>()).add(0, withChildren);
        }
        return List.copyOf(roots);
    }

    @Override @Transactional
    public MenuView createMenu(MenuInput input) {
        validate(input);
        try {
            UUID id = jdbc.queryForObject("""
                INSERT INTO cms_menu (store_id, website_id, website_market_id, code, name, location)
                VALUES (?,?,?,?,?,?) RETURNING id
                """, UUID.class, input.storeId(), input.websiteId(), input.websiteMarketId(),
                input.code().trim(), input.name(), location(input.location()));
            return menu(id);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("menu.exists",
                "A menu with this code already exists in this scope");
        }
    }

    @Override @Transactional
    public MenuView updateMenu(UUID menuId, MenuInput input) {
        validate(input);
        requireVersion(menuId, input.expectedVersion());
        jdbc.update("""
            UPDATE cms_menu SET name = ?, location = ?, updated_at = now(),
              row_version = row_version + 1 WHERE id = ?
            """, input.name(), location(input.location()), menuId);
        return menu(menuId);
    }

    @Override @Transactional
    public MenuView changeStatus(UUID menuId, String status) {
        String wanted = required(status, "status").toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(wanted)) {
            throw BusinessException.badRequest("menu.unknown_status",
                "'" + wanted + "' is not a menu status. Expected one of: " + STATUSES);
        }
        int n = jdbc.update("""
            UPDATE cms_menu SET status = ?, updated_at = now(), row_version = row_version + 1
             WHERE id = ?
            """, wanted, menuId);
        if (n == 0) throw BusinessException.notFound("Menu", menuId.toString());
        return menu(menuId);
    }

    @Override @Transactional
    public ItemView saveItem(UUID menuId, ItemInput input) {
        MenuView menu = menu(menuId);
        String type = required(input.linkType(), "link type").toUpperCase(Locale.ROOT);
        if (!LINK_TYPES.contains(type)) {
            throw BusinessException.badRequest("menu.unknown_link_type",
                "'" + type + "' is not a link type. Expected one of: " + LINK_TYPES);
        }
        if (input.parentId() != null && !belongsToMenu(input.parentId(), menuId)) {
            throw BusinessException.unprocessable("menu.foreign_parent",
                "That parent item belongs to a different menu");
        }

        UUID categoryId = null;
        UUID pageId = null;
        String url = null;
        switch (type) {
            case "CATEGORY" -> categoryId = requireCategory(input.target());
            case "PAGE" -> pageId = requirePage(input.target(), menu.storeId());
            case "URL" -> url = requireUrl(input.target());
            default -> { }   // NONE: a heading with no link of its own
        }

        UUID id = input.id();
        if (id == null) {
            id = jdbc.queryForObject("""
                INSERT INTO navigation_node (store_id, menu_id, parent_id, position, link_type,
                                             category_id, page_id, external_url,
                                             open_in_new_tab, icon, is_active)
                VALUES (?,?,?,?,?,?,?,?,?,?,?) RETURNING id
                """, UUID.class, menu.storeId(), menuId, input.parentId(), input.position(), type,
                categoryId, pageId, url, input.openInNewTab(), input.icon(), input.active());
        } else {
            if (!belongsToMenu(id, menuId)) {
                throw BusinessException.notFound("Menu item", id.toString());
            }
            jdbc.update("""
                UPDATE navigation_node SET parent_id=?, position=?, link_type=?, category_id=?,
                  page_id=?, external_url=?, open_in_new_tab=?, icon=?, is_active=?,
                  row_version = row_version + 1
                 WHERE id = ?
                """, input.parentId(), input.position(), type, categoryId, pageId, url,
                input.openInNewTab(), input.icon(), input.active(), id);
        }

        if (input.title() != null && !input.title().isBlank()) {
            jdbc.update("""
                INSERT INTO navigation_node_translation (node_id, locale, title)
                VALUES (?,?,?) ON CONFLICT (node_id, locale) DO UPDATE SET title = excluded.title
                """, id, input.locale() == null ? "en-IN" : input.locale(), input.title());
        }
        UUID saved = id;
        return items(menuId).stream().flatMap(DefaultMenuAdminService::flatten)
            .filter(i -> i.id().equals(saved)).findFirst()
            .orElseThrow(() -> BusinessException.notFound("Menu item", saved.toString()));
    }

    private static java.util.stream.Stream<ItemView> flatten(ItemView item) {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(item),
            item.children().stream().flatMap(DefaultMenuAdminService::flatten));
    }

    @Override @Transactional
    public void deleteItem(UUID menuId, UUID itemId) {
        if (!belongsToMenu(itemId, menuId)) {
            throw BusinessException.notFound("Menu item", itemId.toString());
        }
        // Children cascade: removing a section removes what was under it, which
        // is what an author means, and leaves no orphan pointing at a gone parent.
        jdbc.update("DELETE FROM navigation_node WHERE id = ?", itemId);
    }

    // --------------------------------------------------------------- helpers

    private boolean belongsToMenu(UUID itemId, UUID menuId) {
        Long n = jdbc.queryForObject(
            "SELECT count(*) FROM navigation_node WHERE id = ? AND menu_id = ?",
            Long.class, itemId, menuId);
        return n != null && n > 0;
    }

    /**
     * Resolved now, not at render time.
     *
     * <p>A menu item pointing at a category that does not exist renders as a dead
     * link to a shopper and as nothing at all to the author, who is the only
     * person who can still fix it cheaply.
     */
    private UUID requireCategory(String code) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM category WHERE code = ?",
            UUID.class, required(code, "category code"));
        if (ids.isEmpty()) throw BusinessException.unprocessable("menu.unknown_category",
            "No category with code '" + code + "'");
        return ids.get(0);
    }

    private UUID requirePage(String code, UUID storeId) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM cms_page WHERE code = ? AND store_id = ?",
            UUID.class, required(code, "page code"), storeId);
        if (ids.isEmpty()) throw BusinessException.unprocessable("menu.unknown_page",
            "No CMS page with code '" + code + "' in this store");
        return ids.get(0);
    }

    private static String requireUrl(String url) {
        String value = required(url, "URL");
        if (!value.startsWith("http://") && !value.startsWith("https://") && !value.startsWith("/")) {
            throw BusinessException.unprocessable("menu.invalid_url",
                "A link must be absolute (https://…) or site-relative (/…)");
        }
        return value;
    }

    private void requireVersion(UUID menuId, long expectedVersion) {
        Long current = jdbc.queryForObject("SELECT row_version FROM cms_menu WHERE id = ?",
            Long.class, menuId);
        if (current == null) throw BusinessException.notFound("Menu", menuId.toString());
        if (current != expectedVersion) {
            throw BusinessException.conflict("menu.conflict",
                "This menu was changed by someone else — reload and reapply your changes");
        }
    }

    private void validate(MenuInput input) {
        if (input == null || input.storeId() == null) {
            throw BusinessException.badRequest("menu.store_required", "A store is required");
        }
        if (input.code() == null || !CODE.matcher(input.code()).matches()) {
            throw BusinessException.badRequest("menu.invalid_code",
                "Use lowercase letters, numbers and hyphens for the menu code");
        }
        required(input.name(), "name");
        if (input.websiteMarketId() != null && input.websiteId() == null) {
            throw BusinessException.badRequest("menu.scope_inconsistent",
                "A market-scoped menu must also name its website");
        }
    }

    private static String location(String location) {
        String wanted = required(location, "location").toUpperCase(Locale.ROOT);
        if (!LOCATIONS.contains(wanted)) {
            throw BusinessException.badRequest("menu.unknown_location",
                "'" + wanted + "' is not a menu location. Expected one of: " + LOCATIONS);
        }
        return wanted;
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw BusinessException.badRequest("menu.field_required", label + " is required");
        }
        return value.trim();
    }
}
