package com.fashion.commerce.content.api;

import java.util.List;
import java.util.Optional;

/**
 * The storefront's menus, resolved for one commerce context.
 *
 * <p>Scope precedence is the same as a page's — market, then website, then the
 * store's global menu — so a footer that differs only in the Gulf is one extra
 * row rather than a copy of every menu in every market.
 *
 * <h2>Targets are codes, not URLs</h2>
 *
 * An item says <em>what</em> it points at; the storefront decides how that reads
 * as a URL, because it is the storefront that knows its own routing and its own
 * country/storefront scope. A platform that emitted {@code /in/apparel/c/kurtas} would be deciding
 * another application's URL scheme, and would be wrong the day that scheme
 * changed.
 */
public interface MenuDirectory {

    enum LinkType {
        /** Points at a category; the target is its code. */
        CATEGORY,
        /** Points at a CMS page; the target is its code. */
        PAGE,
        /** An absolute external URL. */
        URL,
        /** A heading with no link of its own — a column title in a mega menu. */
        NONE
    }

    /**
     * @param target the category or page code, or the external URL. Null for
     *        {@link LinkType#NONE}.
     */
    record MenuItem(String id, String title, LinkType type, String target,
                    boolean openInNewTab, String icon, List<MenuItem> children) {}

    record Menu(String code, String name, String location, List<MenuItem> items) {}

    /**
     * @return empty when no menu of that code is published for this context.
     *         Empty rather than an exception: a storefront with no footer menu
     *         configured renders its own, and that is a layout decision rather
     *         than a failure.
     */
    Optional<Menu> menu(String code, ContentDirectory.ContentScope scope);

    /**
     * The menu published into one slot of the layout — the header, the footer.
     *
     * <p>By slot rather than by code because that is the question a storefront
     * actually has. A header that fetched {@code main-nav} by name would be
     * holding a convention no column in the schema enforces, and renaming the
     * menu in the Backoffice would empty the navigation with nothing to say why.
     * {@code location} is the field that already means "where this renders".
     *
     * <p>Nothing stops two menus claiming the same slot in the same scope, so
     * the tie is broken the same way as everywhere else — narrowest scope first,
     * then code — rather than left to the order the rows come back in.
     *
     * @param location one of HEADER, FOOTER, MEGA, SIDEBAR.
     * @return empty when this storefront publishes no menu into that slot, which
     *         is the ordinary case for a site that has not been given one.
     */
    Optional<Menu> menuAt(String location, ContentDirectory.ContentScope scope);
}
