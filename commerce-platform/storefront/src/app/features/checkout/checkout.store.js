import { Injectable, inject, signal, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';
import { CartStore } from '../cart/cart.store';
import { CheckoutApi } from './checkout.api';
import * as i0 from "@angular/core";
/**
 * Checkout, as three steps over one cart.
 *
 * <p>The order is placed when the customer commits to paying, not when they
 * finish typing an address. That ordering is forced by the money: cash on
 * delivery carries a surcharge, so choosing it changes the amount owed. An
 * order placed before the payment method is known has already been priced,
 * invoiced and stock-reserved at a total that the customer's next click can
 * invalidate — and the invoice is the part that cannot simply be re-summed.
 *
 * <p>Once placed, the order number survives in storage. A customer who abandons
 * the provider's payment sheet and comes back must resume the order they
 * already have; placing a second would reserve stock twice and issue two GST
 * invoices for one purchase.
 */
export class CheckoutStore {
    static PENDING_KEY = 'kala.checkout.pending';
    static ADDRESS_KEY = 'kala.checkout.address';
    api = inject(CheckoutApi);
    cart = inject(CartStore);
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    _step = signal('address', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_step" }] : /* istanbul ignore next */ []));
    _address = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_address" }] : /* istanbul ignore next */ []));
    _choice = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_choice" }] : /* istanbul ignore next */ []));
    _order = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_order" }] : /* istanbul ignore next */ []));
    _payment = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_payment" }] : /* istanbul ignore next */ []));
    _busy = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_busy" }] : /* istanbul ignore next */ []));
    _error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_error" }] : /* istanbul ignore next */ []));
    _notice = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_notice" }] : /* istanbul ignore next */ []));
    step = this._step.asReadonly();
    address = this._address.asReadonly();
    choice = this._choice.asReadonly();
    order = this._order.asReadonly();
    payment = this._payment.asReadonly();
    busy = this._busy.asReadonly();
    error = this._error.asReadonly();
    /** A total that moved under the customer, surfaced rather than applied quietly. */
    notice = this._notice.asReadonly();
    isCod = computed(() => this._choice() === 'COD', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "isCod" }] : /* istanbul ignore next */ []));
    // ------------------------------------------------------------- step one
    /**
     * Accepts the delivery address and moves on. Nothing is placed here — this
     * step only decides where the parcel goes, and the customer can still change
     * their mind about the amount.
     */
    useAddress(address) {
        this._address.set(address);
        this._error.set(null);
        this.remember(CheckoutStore.ADDRESS_KEY, address);
        this._step.set('payment');
    }
    backToAddress() {
        this._error.set(null);
        this._step.set('address');
    }
    // ------------------------------------------------------------- step two
    /**
     * Records the payment choice and re-prices the cart through it.
     *
     * <p>Only the prepaid/COD distinction reaches the server, because that is the
     * only one that changes what is owed — a UPI cart and a card cart cost the
     * same. The surcharge is applied by the backend and read back, never added
     * here.
     */
    async chooseMethod(choice) {
        this._choice.set(choice);
        this._error.set(null);
        const before = this.cart.cart()?.grandTotal ?? null;
        const applied = await this.cart.choosePayment(choice === 'COD' ? 'COD' : 'PREPAID');
        if (!applied) {
            this._error.set('We could not apply that payment method. Please try another.');
            return;
        }
        const after = this.cart.cart()?.grandTotal ?? null;
        this._notice.set(before !== null && after !== null && before !== after
            ? 'The amount payable has changed for this payment method. Please check the order summary before you pay.'
            : null);
    }
    dismissNotice() { this._notice.set(null); }
    /**
     * Places the order, then starts payment against it.
     *
     * <p>Two calls, in this order, and the gap between them is deliberate: if
     * placement succeeds and payment does not, an unpaid order exists and can be
     * resumed. The reverse — money taken against nothing — has no such recovery.
     */
    async payNow() {
        const cartId = this.cart.cart()?.id;
        const address = this._address();
        const choice = this._choice();
        if (!cartId || !address || !choice)
            return false;
        this._busy.set(true);
        this._error.set(null);
        try {
            const order = this._order() ?? await this.api.placeOrder({ cartId, ...address });
            this._order.set(order);
            this.remember(CheckoutStore.PENDING_KEY, { orderNumber: order.orderNumber, guestToken: order.guestLookupToken });
            const payment = await this.api.startPayment(order.orderNumber, choice, order.guestLookupToken);
            this._payment.set(payment);
            this._step.set('placed');
            this.clearPending();
            this.forget(CheckoutStore.ADDRESS_KEY);
            // The cart is now an order and refuses every further write; holding on
            // to its id would make the next "add to bag" — from anywhere — fail
            // against a cart that can never be modified again.
            this.cart.forget();
            return true;
        }
        catch (failure) {
            this._error.set(this.explain(failure));
            return false;
        }
        finally {
            this._busy.set(false);
        }
    }
    // -------------------------------------------------------------- resuming
    /**
     * Picks up an order that was placed but never paid for.
     *
     * <p>Returning to a checkout with stock already reserved and an invoice
     * number already issued must not start again from the bag.
     */
    async resume() {
        const pending = this.recall(CheckoutStore.PENDING_KEY);
        if (!pending) {
            const address = this.recall(CheckoutStore.ADDRESS_KEY);
            if (address)
                this._address.set(address);
            return;
        }
        try {
            const order = await this.api.order(pending.orderNumber, pending.guestToken);
            const payment = await this.api.payment(pending.orderNumber, pending.guestToken)
                .catch(() => null);
            this._order.set(order);
            this._payment.set(payment);
            if (payment && (payment.status === 'AUTHORIZED' || payment.status === 'CAPTURED')) {
                this._step.set('placed');
                this.clearPending();
            }
            else {
                // Placed and unpaid: the address is settled, the money is not.
                this._step.set('payment');
            }
        }
        catch {
            // The order is gone, or this browser has no claim to it. Starting over is
            // the only honest outcome, and is better than a checkout stuck on an
            // order the customer cannot see.
            this.clearPending();
        }
    }
    clearPending() { this.forget(CheckoutStore.PENDING_KEY); }
    reset() {
        this._step.set('address');
        this._order.set(null);
        this._payment.set(null);
        this._choice.set(null);
        this._error.set(null);
        this._notice.set(null);
        this.clearPending();
        this.forget(CheckoutStore.ADDRESS_KEY);
    }
    // ---------------------------------------------------------------- detail
    /**
     * Turns a server error code into something the customer can act on.
     *
     * <p>The server's messages are written for whoever reads the logs. "Stale
     * cart" is accurate and tells a shopper nothing about what to do next.
     */
    explain(failure) {
        const problem = failure;
        switch (problem?.error?.code) {
            case 'order.out_of_stock':
                return 'Something in your bag sold out while you were checking out. '
                    + 'Please review your bag and try again.';
            case 'order.stale_cart':
                return 'Your bag changed while you were checking out. Please review it and try again.';
            case 'order.empty_cart':
                return 'Your bag is empty.';
            case 'order.origin_not_registered':
            case 'payment.no_merchant_account':
                return 'We cannot take payment for this order right now. Nothing has been charged — '
                    + 'please contact us and we will complete it for you.';
            case 'cart.payment_method':
                return 'That payment method is not available for this order.';
            default:
                return problem?.error?.detail ?? 'We could not complete that. Please try again.';
        }
    }
    remember(key, value) {
        if (this.isBrowser)
            safeStorage.write(key, JSON.stringify(value));
    }
    recall(key) {
        if (!this.isBrowser)
            return null;
        const raw = safeStorage.read(key);
        if (!raw)
            return null;
        try {
            return JSON.parse(raw);
        }
        catch {
            return null;
        }
    }
    forget(key) {
        if (this.isBrowser)
            safeStorage.remove(key);
    }
    static ɵfac = function CheckoutStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CheckoutStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CheckoutStore, factory: CheckoutStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CheckoutStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
