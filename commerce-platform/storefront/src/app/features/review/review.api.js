import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * Review endpoints.
 *
 * <p>Reading is public and sits under `/storefront`; writing and voting sit
 * under `/account` and carry the bearer token. The customer is never a
 * parameter — the server takes it from the token, which is what stops one
 * account voting as another.
 */
export class ReviewApi {
    http = inject(HttpClient);
    published(productCode) {
        return firstValueFrom(this.http.get(`/storefront/v1/products/${productCode}/reviews`));
    }
    write(draft) {
        return firstValueFrom(this.http.post('/account/reviews', draft));
    }
    vote(reviewId, helpful) {
        return firstValueFrom(this.http.post(`/account/reviews/${reviewId}/vote`, { helpful }));
    }
    static ɵfac = function ReviewApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ReviewApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: ReviewApi, factory: ReviewApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ReviewApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
