package com.fashion.commerce.content.api;

import java.util.List;
import java.util.UUID;

/**
 * Authoring for storefront menus.
 *
 * <p>Unlike a page, a menu has no staged version: it is a short list of links
 * whose whole content is visible at a glance, and an approval step on reordering
 * two items would be ceremony without a reader. Status is the control instead —
 * a menu is built as DRAFT and published when it is ready.
 */
public interface MenuAdminService {

    record MenuInput(UUID storeId, UUID websiteId, UUID websiteMarketId,
                     String code, String name, String location, long expectedVersion) {}

    record MenuView(UUID id, String code, String name, String location, String status,
                    UUID storeId, UUID websiteId, UUID websiteMarketId,
                    long rowVersion, List<ItemView> items) {}

    /**
     * @param target the category or page code, or the external URL — whichever
     *        the type calls for.
     */
    record ItemInput(UUID id, UUID parentId, int position, String linkType, String target,
                     String title, String locale, boolean openInNewTab, String icon,
                     boolean active) {}

    record ItemView(UUID id, UUID parentId, int position, String linkType, String target,
                    String title, boolean openInNewTab, String icon, boolean active,
                    List<ItemView> children) {}

    List<MenuView> menus(UUID storeId);

    MenuView menu(UUID menuId);

    MenuView createMenu(MenuInput input);

    MenuView updateMenu(UUID menuId, MenuInput input);

    /** DRAFT, PUBLISHED or ARCHIVED — a menu is only served when published. */
    MenuView changeStatus(UUID menuId, String status);

    /**
     * Adds or updates one item.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 when the
     *         target does not resolve — a menu item pointing at a category or
     *         page that does not exist renders as a dead link, and the author is
     *         the only person who can still fix it cheaply.
     */
    ItemView saveItem(UUID menuId, ItemInput input);

    void deleteItem(UUID menuId, UUID itemId);
}
