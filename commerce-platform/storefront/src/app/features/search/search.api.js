import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Maps an index hit onto the tile the shared card renders.
 *
 * <p>Shared rather than duplicated: the search results page and any rail built
 * from a search (similar products, a category preview) need the exact same
 * conversion, and two copies is how they'd quietly drift.
 */
export function hitToTile(hit, currency) {
    return {
        code: hit.code,
        name: hit.name,
        brand: hit.brand,
        imageUrl: hit.imageUrl ?? '',
        price: {
            from: hit.priceFrom, to: hit.priceTo, highestMrp: hit.highestMrp,
            currency, varies: hit.priceVaries,
        },
        swatches: hit.swatches,
        badge: hit.inStock ? null : 'Out of stock',
        rating: hit.rating,
        reviewCount: hit.reviewCount,
    };
}
export class SearchApi {
    http = inject(HttpClient);
    /**
     * Runs a search.
     *
     * <p>Facet selections go out as their own parameters — `?fabric=cotton,linen`
     * — rather than as an encoded blob, because that URL is the thing a customer
     * pastes into a message and the server reads it back the same way.
     */
    search(request) {
        let params = new HttpParams()
            .set('sort', request.sort)
            .set('page', request.page);
        if (request.q)
            params = params.set('q', request.q);
        if (request.size)
            params = params.set('size', request.size);
        if (request.category)
            params = params.set('category', request.category);
        if (request.priceMin != null)
            params = params.set('priceMin', request.priceMin);
        if (request.priceMax != null)
            params = params.set('priceMax', request.priceMax);
        if (request.minDiscountPercent != null) {
            params = params.set('minDiscountPercent', request.minDiscountPercent);
        }
        for (const [code, values] of Object.entries(request.filters)) {
            if (values.length)
                params = params.set(code, values.join(','));
        }
        return firstValueFrom(this.http.get('/storefront/v1/search', { params }));
    }
    /**
     * Type-ahead candidates for a partial term.
     *
     * <p>A different endpoint from the search itself, because it answers a
     * different question. The search matches whole words, so it returns nothing
     * for "kur"; this matches on prefix and substring, which is what a customer
     * three letters into a word needs.
     */
    suggest(term, max = 8) {
        const params = new HttpParams().set('term', term).set('max', max);
        return firstValueFrom(this.http.get('/storefront/v1/search/suggestions', { params }));
    }
    static ɵfac = function SearchApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SearchApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: SearchApi, factory: SearchApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SearchApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
