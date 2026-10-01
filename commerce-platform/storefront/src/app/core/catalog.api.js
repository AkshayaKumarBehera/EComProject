import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * The storefront's catalogue client.
 *
 * <p>One place that knows the API shape. Everything downstream consumes the view
 * models in `catalog.models`, so a change to a response body stops here.
 */
export class CatalogApi {
    http = inject(HttpClient);
    base = '/storefront/v1';
    /**
     * The navigation tree, fetched once.
     *
     * <p>Cached for the lifetime of the app: the taxonomy changes when a
     * merchandiser edits it, not between page views, and re-fetching it on every
     * navigation would put a request in front of every menu open.
     */
    navigationCache = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "navigationCache" }] : /* istanbul ignore next */ []));
    async navigation() {
        const cached = this.navigationCache();
        if (cached)
            return cached;
        const tree = await firstValueFrom(this.http.get(`${this.base}/navigation`));
        this.navigationCache.set(tree);
        return tree;
    }
    category(code) {
        return firstValueFrom(this.http.get(`${this.base}/categories/${code}`));
    }
    breadcrumb(code) {
        return firstValueFrom(this.http.get(`${this.base}/categories/${code}/breadcrumb`));
    }
    /**
     * A page of a category's products, optionally narrowed.
     *
     * <p>Facet selections go out as their own parameters — `?fabric=cotton,linen`
     * — because that URL is the thing a customer copies into a message. A packed
     * `filter=` blob would work equally well for the server and be unreadable to
     * everyone else.
     */
    products(code, options = {}) {
        let params = new HttpParams()
            .set('sort', options.sort ?? 'newest')
            .set('page', String(options.page ?? 0))
            .set('size', String(options.size ?? 24));
        if (options.priceMin != null)
            params = params.set('priceMin', options.priceMin);
        if (options.priceMax != null)
            params = params.set('priceMax', options.priceMax);
        if (options.minDiscountPercent != null) {
            params = params.set('minDiscountPercent', options.minDiscountPercent);
        }
        for (const [code, values] of Object.entries(options.filters ?? {})) {
            if (values.length)
                params = params.set(code, values.join(','));
        }
        return firstValueFrom(this.http.get(`${this.base}/categories/${code}/products`, { params }));
    }
    static ɵfac = function CatalogApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CatalogApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CatalogApi, factory: CatalogApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CatalogApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
