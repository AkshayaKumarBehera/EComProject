package com.fashion.commerce.catalog.api;

import java.util.List;
import java.util.UUID;

/**
 * One node of the navigation tree, with its children resolved.
 *
 * <p>The catalogue is a DAG, but navigation is rendered as a tree: a category
 * reachable by two paths appears under both. The tree is therefore built from a
 * chosen root downward rather than being the graph itself, and {@code path} is
 * the route taken to get here — which is what breadcrumbs and canonical URLs
 * need, and what the graph alone cannot tell you.
 */
public record CategoryNode(UUID id, String code, String name, String path,
                           int productCount, List<CategoryNode> children) {

    public boolean isLeaf() { return children.isEmpty(); }
}
