package com.fashion.commerce.wishlist.web;

import com.fashion.commerce.wishlist.api.WishlistService;
import com.fashion.commerce.wishlist.api.WishlistService.WishlistSummary;
import com.fashion.commerce.wishlist.api.WishlistView;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * The customer's wishlists — plural. Under {@code /account} so the security
 * filter chain requires a bearer token, and the customer comes from that
 * token rather than from the request — a customer id in the path would let
 * anyone read anyone's saved products.
 */
@RestController
@RequestMapping("/account/wishlists")
class WishlistController {

    private final WishlistService wishlist;

    WishlistController(WishlistService wishlist) { this.wishlist = wishlist; }

    record CreateList(@NotBlank String name) {}
    record RenameList(@NotBlank String name) {}
    record AddItem(@NotBlank String productCode, UUID variantId) {}
    record MoveEntry(@NotNull UUID targetWishlistId) {}
    record MoveToCart(@NotNull UUID cartId) {}

    @GetMapping
    List<WishlistSummary> lists() {
        StoreContextHolder.require();
        return wishlist.listsFor(CurrentCustomer.require());
    }

    @PostMapping
    WishlistSummary createList(@Valid @RequestBody CreateList request) {
        StoreContextHolder.require();
        return wishlist.createList(CurrentCustomer.require(), request.name());
    }

    @GetMapping("/{wishlistId}")
    WishlistView get(@PathVariable UUID wishlistId) {
        StoreContextHolder.require();
        return wishlist.get(CurrentCustomer.require(), wishlistId);
    }

    @PutMapping("/{wishlistId}")
    WishlistSummary rename(@PathVariable UUID wishlistId, @Valid @RequestBody RenameList request) {
        StoreContextHolder.require();
        return wishlist.renameList(CurrentCustomer.require(), wishlistId, request.name());
    }

    @DeleteMapping("/{wishlistId}")
    void deleteList(@PathVariable UUID wishlistId) {
        StoreContextHolder.require();
        wishlist.deleteList(CurrentCustomer.require(), wishlistId);
    }

    @PostMapping("/{wishlistId}/items")
    WishlistView add(@PathVariable UUID wishlistId, @Valid @RequestBody AddItem request) {
        StoreContextHolder.require();
        return wishlist.add(CurrentCustomer.require(), wishlistId, request.productCode(), request.variantId());
    }

    /** The default-list shorthand a product page's save button uses — it doesn't know about named lists. */
    @PostMapping("/default/items")
    WishlistView addToDefault(@Valid @RequestBody AddItem request) {
        StoreContextHolder.require();
        return wishlist.add(CurrentCustomer.require(), null, request.productCode(), request.variantId());
    }

    @DeleteMapping("/items/{entryId}")
    WishlistView remove(@PathVariable UUID entryId) {
        StoreContextHolder.require();
        return wishlist.remove(CurrentCustomer.require(), entryId);
    }

    @PostMapping("/items/{entryId}/move")
    WishlistView moveEntry(@PathVariable UUID entryId, @Valid @RequestBody MoveEntry request) {
        StoreContextHolder.require();
        return wishlist.moveEntry(CurrentCustomer.require(), entryId, request.targetWishlistId());
    }

    @PostMapping("/items/{entryId}/move-to-cart")
    WishlistView moveToCart(@PathVariable UUID entryId, @Valid @RequestBody MoveToCart request) {
        StoreContextHolder.require();
        return wishlist.moveToCart(CurrentCustomer.require(), entryId, request.cartId());
    }
}
