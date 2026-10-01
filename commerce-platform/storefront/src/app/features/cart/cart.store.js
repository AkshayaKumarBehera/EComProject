import { Injectable, inject, signal, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';
import { CartApi } from './cart.api';
import * as i0 from "@angular/core";
/**
 * The current cart.
 *
 * <p>The cart id is kept in `localStorage` so a guest keeps their bag across a
 * reload — carts belong to a browser before they belong to an account, and
 * losing one on refresh is the most avoidable way to lose a sale.
 *
 * <p>Totals are never computed here. Every mutation replaces the whole cart with
 * what the server returned, so what the customer sees is always what would be
 * charged.
 */
export class CartStore {
    static KEY = 'kala.cart';
    api = inject(CartApi);
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    _cart = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_cart" }] : /* istanbul ignore next */ []));
    _status = signal('idle', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_status" }] : /* istanbul ignore next */ []));
    _error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_error" }] : /* istanbul ignore next */ []));
    _deliveryOptions = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_deliveryOptions" }] : /* istanbul ignore next */ []));
    _paymentOptions = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_paymentOptions" }] : /* istanbul ignore next */ []));
    cart = this._cart.asReadonly();
    status = this._status.asReadonly();
    error = this._error.asReadonly();
    deliveryOptions = this._deliveryOptions.asReadonly();
    paymentOptions = this._paymentOptions.asReadonly();
    lines = computed(() => this._cart()?.lines ?? [], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "lines" }] : /* istanbul ignore next */ []));
    itemCount = computed(() => this.lines().reduce((total, line) => total + line.quantity, 0), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "itemCount" }] : /* istanbul ignore next */ []));
    isEmpty = computed(() => this.lines().length === 0, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "isEmpty" }] : /* istanbul ignore next */ []));
    /** Loads the stored cart, if this browser has one. */
    async restore() {
        const id = this.storedId();
        if (!id)
            return;
        await this.run(() => this.api.get(id), false);
        // A cart that has been ordered or cleaned up is gone; forget it rather than
        // showing the customer an error they cannot act on.
        if (this._status() === 'error')
            this.forget();
    }
    async add(variantId, quantity = 1) {
        this._status.set('loading');
        this._error.set(null);
        try {
            const cart = await this.withActiveCartId(id => this.api.add(id, variantId, quantity));
            if (!cart) {
                this._status.set('error');
                return false;
            }
            this._cart.set(cart);
            this.store(cart.id);
            this._status.set('idle');
            return true;
        }
        catch (failure) {
            const problem = failure;
            this._error.set(problem?.error?.detail ?? 'That did not work.');
            this._status.set('error');
            return false;
        }
    }
    async setQuantity(variantId, quantity) {
        const id = this._cart()?.id;
        return id ? this.run(() => this.api.updateQuantity(id, variantId, quantity)) : false;
    }
    async remove(variantId) {
        const id = this._cart()?.id;
        return id ? this.run(() => this.api.removeEntry(id, variantId)) : false;
    }
    async chooseDelivery(code) {
        const id = this._cart()?.id;
        return id ? this.run(() => this.api.setDeliveryMode(id, code)) : false;
    }
    async choosePayment(method) {
        const id = this._cart()?.id;
        return id ? this.run(() => this.api.setPaymentMethod(id, method)) : false;
    }
    async loadOptions() {
        const id = this._cart()?.id;
        if (!id)
            return;
        // Settled, not all: a missing payment list must not blank the delivery list.
        const [delivery, payment] = await Promise.allSettled([
            this.api.deliveryOptions(id), this.api.paymentOptions(id),
        ]);
        if (delivery.status === 'fulfilled')
            this._deliveryOptions.set(delivery.value);
        if (payment.status === 'fulfilled')
            this._paymentOptions.set(payment.value);
    }
    /** The current cart's id, creating one first if this browser has none yet — what any "add to bag" action outside this store (e.g. the wishlist's "move to bag") needs before it can call the cart API directly. */
    async ensureCartId() {
        const existing = this._cart()?.id ?? this.storedId();
        if (existing)
            return existing;
        try {
            const created = await this.api.create();
            this._cart.set(created);
            this.store(created.id);
            return created.id;
        }
        catch {
            this._error.set('We could not start a bag just now.');
            this._status.set('error');
            return null;
        }
    }
    /**
     * Runs a cart-mutating call keyed to the current cart id, recovering once
     * if that id turns out to already be a completed order rather than an
     * active cart — a stale id left over from before an order-placement path
     * cleared it (or simply a browser tab that outlived its own checkout).
     *
     * <p>Public and generic rather than folded into `add()`, because the
     * wishlist's "move to bag" needs the same resilience but calls the
     * wishlist API (which moves the item into the cart server-side), not
     * `CartApi` — so its return shape is a `Wishlist`, not a `Cart`, and this
     * store can't assume what to do with the result beyond handing it back.
     */
    async withActiveCartId(operation) {
        const id = await this.ensureCartId();
        if (!id)
            return null;
        try {
            return await operation(id);
        }
        catch (failure) {
            const problem = failure;
            if (problem?.error?.code !== 'cart.not_active')
                throw failure;
            this.forget();
            const freshId = await this.ensureCartId();
            return freshId ? operation(freshId) : null;
        }
    }
    async run(operation, surfaceError = true) {
        this._status.set('loading');
        if (surfaceError)
            this._error.set(null);
        try {
            const cart = await operation();
            this._cart.set(cart);
            this.store(cart.id);
            this._status.set('idle');
            return true;
        }
        catch (failure) {
            const problem = failure;
            if (surfaceError)
                this._error.set(problem?.error?.detail ?? 'That did not work.');
            this._status.set('error');
            return false;
        }
    }
    storedId() {
        return this.isBrowser ? safeStorage.read(CartStore.KEY) : null;
    }
    store(id) {
        if (this.isBrowser)
            safeStorage.write(CartStore.KEY, id);
    }
    /**
     * Drops the current cart — public so checkout can call it once an order is
     * placed. A cart that has just become an order is ORDERED server-side and
     * refuses every further write; without this, the next "add to bag" (from
     * anywhere — the product page, the wishlist's "move to bag") would keep
     * reusing that same dead id and fail the same way `restore()` already
     * recovers from when the server reports the cart gone.
     */
    forget() {
        this._cart.set(null);
        this._status.set('idle');
        if (this.isBrowser)
            safeStorage.remove(CartStore.KEY);
    }
    static ɵfac = function CartStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CartStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CartStore, factory: CartStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CartStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
