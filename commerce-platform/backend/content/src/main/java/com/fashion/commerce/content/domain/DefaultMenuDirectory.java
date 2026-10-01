package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.content.api.MenuDirectory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads a published menu and its tree.
 *
 * <p>The whole tree is fetched in one recursive query rather than a walk of one
 * query per level: a mega menu is three levels of a nine-item taxonomy, and
 * doing that per request is the shape of N+1 that only shows up under load.
 */
@Service
class DefaultMenuDirectory implements MenuDirectory {

    private final JdbcTemplate jdbc;

    DefaultMenuDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** One row of the tree, before it is assembled into parents and children. */
    private record Node(UUID id, UUID parentId, String title, String type, String target,
                        boolean openInNewTab, String icon) {}

    @Override
    @Transactional(readOnly = true)
    public Optional<Menu> menu(String code, ContentScope scope) {
        return find("m.code = ?", code, scope);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Menu> menuAt(String location, ContentScope scope) {
        return find("m.location = ?", location, scope);
    }

    /**
     * @param predicate the one column that selects the menu. Spliced rather than
     *        bound because a column name cannot be a parameter; both call sites
     *        pass a literal, and the value itself stays bound.
     */
    private Optional<Menu> find(String predicate, String value, ContentScope scope) {
        if (scope == null || value == null || value.isBlank()) return Optional.empty();

        // The splice sits last so every bound parameter keeps a fixed position.
        // \s holds the space a text block would otherwise strip as trailing
        // whitespace, which would weld AND to the column name.
        String sql = """
            SELECT m.id, m.code, m.name, m.location
              FROM cms_menu m
              JOIN store s ON s.id = m.store_id
             WHERE s.code = ? AND m.status = 'PUBLISHED'
               -- Each scope must either match this request or be unset, so a
               -- menu built for one market cannot surface in another that
               -- happens to share a store.
               AND (m.website_market_id IS NULL OR m.website_market_id = CAST(? AS uuid))
               AND (m.website_id        IS NULL OR m.website_id        = CAST(? AS uuid))
               AND\s""" + predicate + """

             -- Narrowest scope wins; code only breaks a tie that scope could
             -- not, which is the case where two menus claim one slot.
             ORDER BY (m.website_market_id IS NOT NULL) DESC, (m.website_id IS NOT NULL) DESC,
                      m.code
             LIMIT 1
            """;

        List<Object[]> found = jdbc.query(sql,
            (rs, n) -> new Object[] { rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("location") },
            scope.storeCode(), scope.websiteMarketId(), scope.websiteId(), value);

        if (found.isEmpty()) return Optional.empty();
        Object[] menu = found.get(0);
        return Optional.of(new Menu((String) menu[1], (String) menu[2], (String) menu[3],
            tree((UUID) menu[0], scope.language())));
    }

    private List<MenuItem> tree(UUID menuId, String language) {
        List<Node> nodes = jdbc.query("""
            WITH RECURSIVE branch AS (
                SELECT n.id, n.parent_id, n.position, n.link_type, n.category_id, n.page_id,
                       n.external_url, n.open_in_new_tab, n.icon
                  FROM navigation_node n
                 -- Roots only. Children carry menu_id too, so without the
                 -- parent_id predicate every one of them matches the anchor as
                 -- well as the recursive join, and appears twice.
                 WHERE n.menu_id = ? AND n.parent_id IS NULL AND n.is_active
                UNION ALL
                SELECT c.id, c.parent_id, c.position, c.link_type, c.category_id, c.page_id,
                       c.external_url, c.open_in_new_tab, c.icon
                  FROM navigation_node c
                  JOIN branch b ON c.parent_id = b.id
                 WHERE c.is_active
            )
            SELECT b.id, b.parent_id, b.link_type, b.open_in_new_tab, b.icon,
                   COALESCE(t.title, cat.code, p.code, b.external_url) AS title,
                   CASE b.link_type
                       WHEN 'CATEGORY' THEN cat.code
                       WHEN 'PAGE'     THEN p.code
                       WHEN 'URL'      THEN b.external_url
                   END AS target
              FROM branch b
              LEFT JOIN category cat ON cat.id = b.category_id
              LEFT JOIN cms_page p   ON p.id = b.page_id
              -- Falls back to the code when nobody has translated the item, for
              -- the same reason a page does: a blank menu entry reads as a bug
              -- in the storefront rather than as missing copy.
              LEFT JOIN LATERAL (
                  SELECT tr.title FROM navigation_node_translation tr
                   WHERE tr.node_id = b.id
                   ORDER BY (tr.locale = ?) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             ORDER BY b.parent_id NULLS FIRST, b.position
            """,
            (rs, n) -> new Node(rs.getObject("id", UUID.class),
                rs.getObject("parent_id", UUID.class), rs.getString("title"),
                rs.getString("link_type"), rs.getString("target"),
                rs.getBoolean("open_in_new_tab"), rs.getString("icon")),
            menuId, language);

        return assemble(nodes);
    }

    /**
     * Turns the flat rows into a tree, in one pass.
     *
     * <p>Children are attached to whatever parent is already known, and the
     * query's {@code ORDER BY parent_id NULLS FIRST} guarantees a parent is seen
     * before its children. An item whose parent was filtered out — switched off,
     * say — is dropped rather than promoted to the top level: a sub-item that
     * suddenly appears as a root menu entry is worse than one that disappears
     * with its section.
     */
    private static List<MenuItem> assemble(List<Node> nodes) {
        Map<UUID, List<MenuItem>> childrenOf = new LinkedHashMap<>();
        Map<UUID, Node> byId = new LinkedHashMap<>();
        for (Node node : nodes) byId.put(node.id(), node);

        List<MenuItem> roots = new ArrayList<>();
        // Built depth-last: assemble each node's children before the node itself.
        List<Node> reversed = new ArrayList<>(nodes);
        java.util.Collections.reverse(reversed);
        for (Node node : reversed) {
            MenuItem item = new MenuItem(node.id().toString(), node.title(),
                LinkType.valueOf(node.type()), node.target(), node.openInNewTab(), node.icon(),
                List.copyOf(childrenOf.getOrDefault(node.id(), List.of())));
            if (node.parentId() == null) {
                roots.add(0, item);
            } else if (byId.containsKey(node.parentId())) {
                childrenOf.computeIfAbsent(node.parentId(), k -> new ArrayList<>()).add(0, item);
            }
        }
        return List.copyOf(roots);
    }
}
