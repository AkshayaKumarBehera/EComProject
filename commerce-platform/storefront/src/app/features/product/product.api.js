import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
export class ProductApi {
    http = inject(HttpClient);
    /**
     * The whole page in one call.
     *
     * <p>`variantId` selects that variant's photography; the server falls back to
     * the product-level gallery when a variant has none of its own, so it is
     * always safe to ask for.
     */
    detail(code, variantId) {
        const params = variantId ? new HttpParams().set('variantId', variantId) : undefined;
        return firstValueFrom(this.http.get(`/storefront/v1/product-details/${code}`, { params }));
    }
    /**
     * Resolves curated tiles in one request through the same pricing domain as
     * PDP and cart. Missing keys deliberately mean "not priced in this market".
     */
    priceRanges(codes) {
        let params = new HttpParams();
        for (const code of [...new Set(codes)])
            params = params.append('code', code);
        return firstValueFrom(this.http.get('/storefront/v1/product-prices', { params }));
    }
    static ɵfac = function ProductApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ProductApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: ProductApi, factory: ProductApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ProductApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
