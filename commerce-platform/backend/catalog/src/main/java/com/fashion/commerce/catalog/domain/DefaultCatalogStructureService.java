package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.CatalogStructureService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reads the hierarchy one level at a time.
 *
 * <p>Plain SQL rather than entity traversal: every level wants a count of the
 * level below it, and getting those from mapped collections is the shape of N+1
 * that only shows up once a catalogue is real.
 */
@Service
class DefaultCatalogStructureService implements CatalogStructureService {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final JdbcTemplate jdbc;

    DefaultCatalogStructureService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogView> catalogsForStore(String storeCode) {
        return jdbc.query("""
            SELECT c.id, c.code, c.name, c.status, c.is_default, sc.position,
                   (SELECT count(*) FROM category cat WHERE cat.catalog_id = c.id) AS categories,
                   (SELECT count(DISTINCT pc.product_id)
                      FROM product_category pc
                      JOIN category cat ON cat.id = pc.category_id
                     WHERE cat.catalog_id = c.id) AS products
              FROM catalog c
              JOIN store_catalog sc ON sc.catalog_id = c.id
              JOIN store s          ON s.id = sc.store_id
             WHERE s.code = ? AND c.status <> 'ARCHIVED'
             ORDER BY sc.position, c.code
            """,
            (rs, n) -> new CatalogView(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("status"), rs.getBoolean("is_default"),
                rs.getInt("position"), rs.getInt("categories"), rs.getInt("products")),
            storeCode);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogSummary> allCatalogs() {
        return jdbc.query("""
            SELECT c.id, c.code, c.name, c.status, c.is_default,
                   (SELECT count(*) FROM category cat WHERE cat.catalog_id = c.id) AS categories,
                   (SELECT count(DISTINCT pc.product_id)
                      FROM product_category pc
                      JOIN category cat ON cat.id = pc.category_id
                     WHERE cat.catalog_id = c.id) AS products,
                   COALESCE((SELECT string_agg(s.code, ',' ORDER BY sc.position, s.code)
                               FROM store_catalog sc
                               JOIN store s ON s.id = sc.store_id
                              WHERE sc.catalog_id = c.id), '') AS stores
              FROM catalog c
             ORDER BY c.is_default DESC, c.code
            """,
            (rs, n) -> {
                String stores = rs.getString("stores");
                return new CatalogSummary(rs.getObject("id", UUID.class), rs.getString("code"),
                    rs.getString("name"), rs.getString("status"), rs.getBoolean("is_default"),
                    rs.getInt("categories"), rs.getInt("products"),
                    stores.isEmpty() ? List.of() : List.of(stores.split(",")));
            });
    }

    /** One row of the tree, before parents and children are joined up. */
    private record Node(UUID id, UUID parentId, String code, String name, String status,
                        int position, int productCount) {}

    @Override
    @Transactional(readOnly = true)
    public List<CategoryNodeView> categoryTree(String catalogCode) {
        // Edges are restricted to pairs where both ends are in this catalog, so
        // a category whose only parent sits elsewhere reads as a root here
        // rather than disappearing because its parent is not in the result.
        List<Node> nodes = jdbc.query("""
            SELECT c.id,
                   (SELECT cp.parent_id
                      FROM category_parent cp
                      JOIN category p ON p.id = cp.parent_id
                     WHERE cp.category_id = c.id AND p.catalog_id = cat.id
                     ORDER BY cp.position LIMIT 1) AS parent_id,
                   c.code, c.status, c.position,
                   COALESCE(t.name, c.code) AS name,
                   (SELECT count(*) FROM product_category pc WHERE pc.category_id = c.id)
                     AS product_count
              FROM category c
              JOIN catalog cat ON cat.id = c.catalog_id
              LEFT JOIN LATERAL (
                  SELECT tr.name FROM category_translation tr
                   WHERE tr.category_id = c.id
                   ORDER BY (tr.locale = ?) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             WHERE cat.code = ?
             ORDER BY c.position, c.code
            """,
            (rs, n) -> new Node(rs.getObject("id", UUID.class),
                rs.getObject("parent_id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("status"), rs.getInt("position"),
                rs.getInt("product_count")),
            DEFAULT_LOCALE, catalogCode);

        return assemble(nodes);
    }

    /**
     * Flat rows into a tree.
     *
     * <p>A category reached by two parents inside one catalog — "Festive" hangs
     * under both Men and Women — is placed under the first of them by edge
     * order, not duplicated. The screen is a navigation aid, and the same node
     * appearing twice reads as two categories.
     */
    private static List<CategoryNodeView> assemble(List<Node> nodes) {
        Map<UUID, Node> byId = new LinkedHashMap<>();
        for (Node node : nodes) byId.put(node.id(), node);

        // Grouped first, then built top-down. Building as the rows arrive would
        // require every parent to be seen before its children, which no single
        // ORDER BY over a hierarchy actually guarantees — a grandchild can sort
        // ahead of its parent, and the parent is then built with an incomplete
        // child list and never revisited.
        Map<UUID, List<Node>> childrenOf = new LinkedHashMap<>();
        List<Node> roots = new ArrayList<>();
        for (Node node : nodes) {
            if (node.parentId() == null || !byId.containsKey(node.parentId())) {
                roots.add(node);
            } else {
                childrenOf.computeIfAbsent(node.parentId(), k -> new ArrayList<>()).add(node);
            }
        }

        List<CategoryNodeView> out = new ArrayList<>();
        for (Node root : roots) out.add(build(root, childrenOf, new HashSet<>()));
        return List.copyOf(out);
    }

    /**
     * @param seen guards against a cycle. Cycles are rejected when a parent is
     *        added, but a screen that hangs is a worse way to find out that one
     *        slipped through than a branch that stops.
     */
    private static CategoryNodeView build(Node node, Map<UUID, List<Node>> childrenOf,
                                          Set<UUID> seen) {
        List<CategoryNodeView> children = new ArrayList<>();
        if (seen.add(node.id())) {
            for (Node child : childrenOf.getOrDefault(node.id(), List.of())) {
                children.add(build(child, childrenOf, seen));
            }
        }
        return new CategoryNodeView(node.id(), node.code(), node.name(), node.status(),
            node.position(), node.productCount(), List.copyOf(children));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryProductView> productsInCategory(String categoryCode, String storeCode) {
        return jdbc.query("""
            SELECT p.id, p.code, p.status, b.code AS brand_code,
                   COALESCE(t.name, p.code) AS name,
                   (SELECT count(*) FROM product_variant pv WHERE pv.product_id = p.id)
                     AS variant_count,
                   COALESCE((SELECT ps.visible FROM product_store ps
                               JOIN store s ON s.id = ps.store_id
                              WHERE ps.product_id = p.id AND s.code = ?), false) AS live
              FROM product p
              JOIN product_category pc ON pc.product_id = p.id
              JOIN category c          ON c.id = pc.category_id
              LEFT JOIN brand b        ON b.id = p.brand_id
              LEFT JOIN LATERAL (
                  SELECT tr.name FROM product_translation tr
                   WHERE tr.product_id = p.id
                   ORDER BY (tr.locale = ?) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             WHERE c.code = ?
             ORDER BY COALESCE(t.name, p.code), p.code
            """,
            (rs, n) -> new CategoryProductView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("name"), rs.getString("status"),
                rs.getString("brand_code"), rs.getInt("variant_count"), rs.getBoolean("live")),
            storeCode, DEFAULT_LOCALE, categoryCode);
    }
}
