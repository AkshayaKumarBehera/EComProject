import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
export class StoreLocatorApi {
    http = inject(HttpClient);
    list(country) {
        return firstValueFrom(this.http.get('/storefront/v1/store-locations', { params: country ? { country } : {} }));
    }
    static ɵfac = function StoreLocatorApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || StoreLocatorApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: StoreLocatorApi, factory: StoreLocatorApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(StoreLocatorApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
