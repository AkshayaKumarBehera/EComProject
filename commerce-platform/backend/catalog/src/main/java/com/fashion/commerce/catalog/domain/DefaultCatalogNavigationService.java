package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.CatalogNavigationService;
import com.fashion.commerce.catalog.api.CategoryNode;
import com.fashion.commerce.catalog.persistence.CatalogListingRepository;
import com.fashion.commerce.catalog.persistence.CategoryRepository;
import com.fashion.commerce.catalog.persistence.CatalogListingRepository.CategoryRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultCatalogNavigationService implements CatalogNavigationService {

    /** Every store falls back to this when a translation is missing. */
    private static final String FALLBACK_LOCALE = "en-IN";

    private final CatalogListingRepository listings;
    private final CategoryRepository categories;

    DefaultCatalogNavigationService(CatalogListingRepository listings, CategoryRepository categories) {
        this.listings = listings;
        this.categories = categories;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryNode> navigationTree(java.util.UUID storeId, String locale) {
        return roots(load(storeId, locale));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CategoryNode> category(String code, java.util.UUID storeId, String locale) {
        return find(roots(load(storeId, locale)), code);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryNode> breadcrumb(String code, java.util.UUID storeId, String locale) {
        List<CategoryNode> trail = new ArrayList<>();
        // Walks the built tree rather than the graph, so the trail is the route
        // actually taken — a DAG node has more than one set of ancestors, and
        // only the path used to reach it is meaningful to the customer.
        collectTrail(roots(load(storeId, locale)), code, new ArrayDeque<>(), trail);
        return trail;
    }

    @Override
    public List<CategoryNode> breadcrumbForProduct(String productCode, java.util.UUID storeId,
                                                  String locale) {
        // No category pinned is a merchandising gap, not a failure: the product
        // page still works, it just has no trail above it.
        return categories.primaryCategoryCode(productCode)
            .map(code -> breadcrumb(code, storeId, locale))
            .orElseGet(List::of);
    }

    // ------------------------------------------------------------- internals

    private List<CategoryRow> load(java.util.UUID storeId, String locale) {
        return listings.categoryEdges(storeId, locale == null ? FALLBACK_LOCALE : locale, FALLBACK_LOCALE);
    }

    /**
     * Builds the tree in one pass over the edge list.
     *
     * <p>A category with several parents is materialised once under each, which
     * is what navigation needs: "Kurtas" genuinely appears under both Women and
     * Festive, and a customer arriving from either expects to stay in that
     * context.
     */
    private List<CategoryNode> roots(List<CategoryRow> rows) {
        Map<UUID, List<CategoryRow>> byParent = new LinkedHashMap<>();
        Map<UUID, CategoryRow> byId = new LinkedHashMap<>();
        for (CategoryRow row : rows) {
            byId.putIfAbsent(row.id(), row);
            byParent.computeIfAbsent(row.parentId(), k -> new ArrayList<>()).add(row);
        }
        return byParent.getOrDefault(null, List.of()).stream()
            .map(row -> build(row, "", byParent, new HashSet<>()))
            .toList();
    }

    private CategoryNode build(CategoryRow row, String parentPath,
                               Map<UUID, List<CategoryRow>> byParent, Set<UUID> onPath) {
        String path = parentPath + "/" + row.code();

        // Cycles are rejected at write time, but a read path that would loop
        // forever on bad data is not worth the risk on a customer-facing menu.
        if (!onPath.add(row.id())) return new CategoryNode(row.id(), row.code(), row.name(), path, 0, List.of());

        List<CategoryNode> children = byParent.getOrDefault(row.id(), List.of()).stream()
            .map(child -> build(child, path, byParent, onPath))
            .toList();

        onPath.remove(row.id());
        return new CategoryNode(row.id(), row.code(), row.name(), path, 0, children);
    }

    private Optional<CategoryNode> find(List<CategoryNode> nodes, String code) {
        for (CategoryNode node : nodes) {
            if (node.code().equals(code)) return Optional.of(node);
            Optional<CategoryNode> nested = find(node.children(), code);
            if (nested.isPresent()) return nested;
        }
        return Optional.empty();
    }

    private boolean collectTrail(List<CategoryNode> nodes, String code,
                                 Deque<CategoryNode> stack, List<CategoryNode> out) {
        for (CategoryNode node : nodes) {
            stack.addLast(node);
            if (node.code().equals(code) || collectTrail(node.children(), code, stack, out)) {
                if (out.isEmpty()) out.addAll(stack);
                return true;
            }
            stack.removeLast();
        }
        return false;
    }
}
