import { Injectable, inject, signal, computed } from '@angular/core';
import { WishlistApi } from './wishlist.api';
import { CartStore } from '../cart/cart.store';
import * as i0 from "@angular/core";
/**
 * Wishlist state, as a signal store.
 *
 * <p>Two things are tracked independently, because they're read by different
 * pages for different reasons. `lists` is every named list as a card — what
 * the wishlist page's overview shows. `active`/`openId` is one list's full
 * contents — what the wishlist page shows once a card is opened. A product
 * page's heart button needs neither: it only ever saves to and checks the
 * default list, so that state (`saved`) is tracked separately from whatever
 * list a customer happens to have open on the wishlist page at the same time.
 *
 * <p>`openId` is kept apart from `active` on purpose: `openId` is set the
 * moment a card is opened and `active` only once the fetch succeeds, so a
 * failed load can still show "try again" for the right list instead of
 * falling back to the cards view because there's technically no active list.
 */
export class WishlistStore {
    api = inject(WishlistApi);
    cartStore = inject(CartStore);
    _lists = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_lists" }] : /* istanbul ignore next */ []));
    _listsStatus = signal('idle', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_listsStatus" }] : /* istanbul ignore next */ []));
    _openId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_openId" }] : /* istanbul ignore next */ []));
    _active = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_active" }] : /* istanbul ignore next */ []));
    _activeStatus = signal('idle', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_activeStatus" }] : /* istanbul ignore next */ []));
    _defaultItems = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_defaultItems" }] : /* istanbul ignore next */ []));
    _error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_error" }] : /* istanbul ignore next */ []));
    lists = this._lists.asReadonly();
    listsStatus = this._listsStatus.asReadonly();
    openId = this._openId.asReadonly();
    active = this._active.asReadonly();
    activeStatus = this._activeStatus.asReadonly();
    error = this._error.asReadonly();
    /** True when this exact product+size is already saved to the default list — drives the filled heart. */
    saved = computed(() => {
        const keys = new Set(this._defaultItems().map(i => `${i.productCode}:${i.variantId ?? ''}`));
        return (productCode, variantId = null) => keys.has(`${productCode}:${variantId ?? ''}`);
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saved" }] : /* istanbul ignore next */ []));
    async loadLists() {
        this._listsStatus.set('loading');
        try {
            this._lists.set(await this.api.lists());
            this._listsStatus.set('idle');
        }
        catch {
            this._listsStatus.set('error');
        }
    }
    /**
     * Loads the default list's items for the heart-button check only. Failures
     * are silent — a heart icon that fails to fill is not worth a page error
     * on every product a customer looks at.
     */
    async loadDefault() {
        try {
            const lists = await this.api.lists();
            const defaultList = lists.find(l => l.defaultList);
            if (!defaultList)
                return;
            this._defaultItems.set((await this.api.get(defaultList.id)).items);
        }
        catch { /* the heart just stays unfilled */ }
    }
    async open(wishlistId) {
        this._openId.set(wishlistId);
        this._active.set(null);
        this._activeStatus.set('loading');
        try {
            this._active.set(await this.api.get(wishlistId));
            this._activeStatus.set('idle');
        }
        catch {
            this._activeStatus.set('error');
        }
    }
    /** Retries whichever list is open after a failed load. */
    async retryOpen() {
        const id = this._openId();
        if (id)
            await this.open(id);
    }
    closeActive() {
        this._openId.set(null);
        this._active.set(null);
    }
    /** Returns the created list — so a caller like the product page's save picker can save straight into it. */
    async createList(name) {
        this._error.set(null);
        try {
            const created = await this.api.createList(name);
            await this.loadLists();
            return created;
        }
        catch (failure) {
            const problem = failure;
            this._error.set(problem?.error?.detail ?? 'That did not work.');
            return null;
        }
    }
    async renameList(wishlistId, name) {
        return this.mutate(async () => {
            await this.api.renameList(wishlistId, name);
            await this.loadLists();
            if (this._openId() === wishlistId)
                await this.open(wishlistId);
        });
    }
    async deleteList(wishlistId) {
        return this.mutate(async () => {
            await this.api.deleteList(wishlistId);
            await this.loadLists();
            if (this._openId() === wishlistId)
                this.closeActive();
        });
    }
    /** Saves to the default list — what a product page's heart button uses; it knows nothing about named lists. */
    async add(productCode, variantId = null) {
        try {
            this._defaultItems.set((await this.api.addToDefault(productCode, variantId)).items);
        }
        catch { /* the heart just doesn't fill; nothing else on the page depends on this */ }
    }
    /**
     * Flips a product's default-list membership — what a heart button anywhere
     * that only ever shows one state (saved or not) uses, on a listing page
     * where there is no "open list" to remove from the way the wishlist page's
     * own remove button has. Looked up against `_defaultItems` rather than
     * calling `remove` blind, because removing needs the entry's own id, not
     * the product code the button actually knows.
     */
    async toggleDefault(productCode, variantId = null) {
        const key = `${productCode}:${variantId ?? ''}`;
        const existing = this._defaultItems().find(item => `${item.productCode}:${item.variantId ?? ''}` === key);
        if (!existing) {
            await this.add(productCode, variantId);
            return;
        }
        try {
            await this.api.remove(existing.entryId);
            this._defaultItems.update(items => items.filter(item => item.entryId !== existing.entryId));
        }
        catch { /* the heart just stays filled; nothing else on the page depends on this */ }
    }
    /** Saves to a chosen list — the wishlist page's own "add to this list" flow. */
    async addToList(wishlistId, productCode, variantId = null) {
        return this.mutate(async () => {
            const updated = await this.api.add(wishlistId, productCode, variantId);
            if (this._openId() === wishlistId)
                this._active.set(updated);
            await this.loadLists();
        });
    }
    async remove(entryId) {
        return this.mutate(async () => {
            this._active.set(await this.api.remove(entryId));
            await this.loadLists();
        });
    }
    async moveEntry(entryId, targetWishlistId) {
        return this.mutate(async () => {
            this._active.set(await this.api.moveEntry(entryId, targetWishlistId));
            await this.loadLists();
        });
    }
    /**
     * Moves a saved item into the cart. Resolves the cart id through
     * `CartStore.withActiveCartId` rather than taking one as a parameter — a
     * cart id kept from before an order was placed is no longer active, and
     * this recovers from that by starting a fresh cart, the same as the "add
     * to bag" button elsewhere does.
     */
    async moveToCart(entryId) {
        return this.mutate(async () => {
            const updated = await this.cartStore.withActiveCartId(cartId => this.api.moveToCart(entryId, cartId));
            if (!updated)
                throw new Error('No cart is available right now.');
            this._active.set(updated);
            await this.loadLists();
            // The header's bag badge reads CartStore's own signal, which has no way
            // to know an item just arrived by a path other than its own add().
            await this.cartStore.restore();
        });
    }
    async mutate(operation) {
        this._error.set(null);
        try {
            await operation();
            return true;
        }
        catch (failure) {
            const problem = failure;
            this._error.set(problem?.error?.detail ?? 'That did not work.');
            return false;
        }
    }
    static ɵfac = function WishlistStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || WishlistStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: WishlistStore, factory: WishlistStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(WishlistStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
