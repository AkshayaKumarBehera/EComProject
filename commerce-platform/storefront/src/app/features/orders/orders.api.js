import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Order history and detail.
 *
 * <p>Separate from `features/user` because it mirrors a separate backend module:
 * orders live in `sales`, not `user`. The account page links to it rather than
 * owning it, so a later orders page with tracking and returns grows here without
 * touching the profile.
 */
export class OrdersApi {
    http = inject(HttpClient);
    history() {
        return firstValueFrom(this.http.get('/storefront/v1/orders'));
    }
    byNumber(orderNumber) {
        return firstValueFrom(this.http.get(`/storefront/v1/orders/${orderNumber}`));
    }
    static ɵfac = function OrdersApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || OrdersApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: OrdersApi, factory: OrdersApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(OrdersApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
