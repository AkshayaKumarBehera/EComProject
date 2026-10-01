import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Wishlist endpoints.
 *
 * <p>All under `/account`, so every call needs the bearer token the interceptor
 * attaches. The customer is never a parameter — the server takes it from the
 * token, which is what stops one account reading another's saved products.
 */
export class WishlistApi {
    http = inject(HttpClient);
    base = '/account/wishlists';
    lists() {
        return firstValueFrom(this.http.get(this.base));
    }
    get(wishlistId) {
        return firstValueFrom(this.http.get(`${this.base}/${wishlistId}`));
    }
    createList(name) {
        return firstValueFrom(this.http.post(this.base, { name }));
    }
    renameList(wishlistId, name) {
        return firstValueFrom(this.http.put(`${this.base}/${wishlistId}`, { name }));
    }
    deleteList(wishlistId) {
        return firstValueFrom(this.http.delete(`${this.base}/${wishlistId}`));
    }
    /** Saves to a specific list. */
    add(wishlistId, productCode, variantId = null) {
        return firstValueFrom(this.http.post(`${this.base}/${wishlistId}/items`, { productCode, variantId }));
    }
    /** Saves to the default list — what a product page's heart button uses, with no list to choose. */
    addToDefault(productCode, variantId = null) {
        return firstValueFrom(this.http.post(`${this.base}/default/items`, { productCode, variantId }));
    }
    remove(entryId) {
        return firstValueFrom(this.http.delete(`${this.base}/items/${entryId}`));
    }
    moveEntry(entryId, targetWishlistId) {
        return firstValueFrom(this.http.post(`${this.base}/items/${entryId}/move`, { targetWishlistId }));
    }
    moveToCart(entryId, cartId) {
        return firstValueFrom(this.http.post(`${this.base}/items/${entryId}/move-to-cart`, { cartId }));
    }
    static ɵfac = function WishlistApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || WishlistApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: WishlistApi, factory: WishlistApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(WishlistApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
