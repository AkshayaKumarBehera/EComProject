import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
export class CheckoutApi {
    http = inject(HttpClient);
    base = '/storefront/v1/orders';
    placeOrder(input) {
        return firstValueFrom(this.http.post(this.base, input));
    }
    /**
     * Starts payment for an already-placed order.
     *
     * <p>Separate from placement so an abandoned provider checkout can be resumed
     * without creating a second order — which would double-reserve stock and give
     * the customer two invoices.
     */
    startPayment(orderNumber, methodType, guestToken) {
        return firstValueFrom(this.http.post(`${this.base}/${orderNumber}/payment`, { methodType }, { headers: this.guestHeaders(guestToken) }));
    }
    /** Reads back a payment already started — how an abandoned checkout resumes. */
    payment(orderNumber, guestToken) {
        return firstValueFrom(this.http.get(`${this.base}/${orderNumber}/payment`, { headers: this.guestHeaders(guestToken) }));
    }
    order(orderNumber, guestToken) {
        return firstValueFrom(this.http.get(`${this.base}/${orderNumber}`, { headers: this.guestHeaders(guestToken) }));
    }
    guestHeaders(guestToken) {
        return guestToken ? new HttpHeaders({ 'X-Guest-Token': guestToken }) : new HttpHeaders();
    }
    static ɵfac = function CheckoutApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CheckoutApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CheckoutApi, factory: CheckoutApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CheckoutApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
