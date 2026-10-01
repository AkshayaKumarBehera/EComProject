import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Cart endpoints.
 *
 * <p>Every mutation returns the whole recalculated cart, so the client never
 * computes a total. That is deliberate on the server side — a client that can
 * post a price can post any price — and mirroring it here means there is no
 * local arithmetic to drift out of step.
 */
export class CartApi {
    http = inject(HttpClient);
    base = '/storefront/v1/carts';
    create() {
        return firstValueFrom(this.http.post(this.base, {}));
    }
    get(cartId) {
        return firstValueFrom(this.http.get(`${this.base}/${cartId}`));
    }
    add(cartId, variantId, quantity) {
        return firstValueFrom(this.http.post(`${this.base}/${cartId}/entries`, { variantId, quantity }));
    }
    updateQuantity(cartId, variantId, quantity) {
        return firstValueFrom(this.http.put(`${this.base}/${cartId}/entries/${variantId}`, { quantity }));
    }
    removeEntry(cartId, variantId) {
        return firstValueFrom(this.http.delete(`${this.base}/${cartId}/entries/${variantId}`));
    }
    setDeliveryMode(cartId, deliveryModeCode) {
        return firstValueFrom(this.http.put(`${this.base}/${cartId}/delivery-mode`, { deliveryModeCode }));
    }
    setPaymentMethod(cartId, paymentMethod) {
        return firstValueFrom(this.http.put(`${this.base}/${cartId}/payment-method`, { paymentMethod }));
    }
    deliveryOptions(cartId) {
        return firstValueFrom(this.http.get(`${this.base}/${cartId}/delivery-options`));
    }
    paymentOptions(cartId) {
        return firstValueFrom(this.http.get(`${this.base}/${cartId}/payment-options`));
    }
    static ɵfac = function CartApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CartApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CartApi, factory: CartApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CartApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
