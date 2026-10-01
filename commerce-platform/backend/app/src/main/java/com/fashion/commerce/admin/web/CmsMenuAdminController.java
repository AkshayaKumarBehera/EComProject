package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.ContentOperationsService;
import com.fashion.commerce.content.api.MenuAdminService;
import com.fashion.commerce.content.api.MenuAdminService.ItemInput;
import com.fashion.commerce.content.api.MenuAdminService.ItemView;
import com.fashion.commerce.content.api.MenuAdminService.MenuInput;
import com.fashion.commerce.content.api.MenuAdminService.MenuView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Storefront menus: the header, footer and mega-menu trees. */
@RestController
@RequestMapping("/admin/v1/cms/menus")
class CmsMenuAdminController {

    private final MenuAdminService menus;
    private final ContentOperationsService operations;

    CmsMenuAdminController(MenuAdminService menus, ContentOperationsService operations) {
        this.menus = menus;
        this.operations = operations;
    }

    record MenuRequest(@NotNull UUID storeId, UUID websiteId, UUID websiteMarketId,
                       @NotBlank String code, @NotBlank String name, @NotBlank String location,
                       long expectedVersion) {
        MenuInput toInput() {
            return new MenuInput(storeId, websiteId, websiteMarketId, code, name, location,
                expectedVersion);
        }
    }

    record ItemRequest(UUID id, UUID parentId, int position, @NotBlank String linkType,
                       String target, String title, String locale,
                       Boolean openInNewTab, String icon, Boolean active) {
        ItemInput toInput() {
            return new ItemInput(id, parentId, position, linkType, target, title, locale,
                openInNewTab != null && openInNewTab, icon, active == null || active);
        }
    }

    record StatusRequest(@NotBlank String status) {}

    @GetMapping List<MenuView> list(@RequestParam UUID storeId) { return menus.menus(storeId); }

    @GetMapping("/{menuId}") MenuView one(@PathVariable UUID menuId) { return menus.menu(menuId); }

    @PostMapping MenuView create(@Valid @RequestBody MenuRequest request) {
        return operations.createMenu(request.toInput());
    }

    @PutMapping("/{menuId}") MenuView update(@PathVariable UUID menuId,
                                             @Valid @RequestBody MenuRequest request) {
        return operations.updateMenu(menuId, request.toInput());
    }

    @PatchMapping("/{menuId}/status") MenuView status(@PathVariable UUID menuId,
                                                      @Valid @RequestBody StatusRequest request) {
        return operations.changeMenuStatus(menuId, request.status());
    }

    @PutMapping("/{menuId}/items") ItemView saveItem(@PathVariable UUID menuId,
                                                     @Valid @RequestBody ItemRequest request) {
        return operations.saveMenuItem(menuId, request.toInput());
    }

    @DeleteMapping("/{menuId}/items/{itemId}")
    void deleteItem(@PathVariable UUID menuId, @PathVariable UUID itemId) {
        operations.deleteMenuItem(menuId, itemId);
    }
}
