import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, firstValueFrom, of, timeout } from 'rxjs';
import * as i0 from "@angular/core";
/**
 * How long this read is allowed to take before the caller gives up on it.
 *
 * <p>Expressed with rxjs `timeout` rather than a racing promise, and that
 * distinction is the whole point: `timeout` unsubscribes, which cancels the
 * request. A promise race leaves the request in flight, and an in-flight request
 * keeps the application unstable — which under SSR means the renderer waits for
 * it anyway, and during the build's route extraction means `ng build` times out
 * instead of building.
 */
const STORE_CONTEXT_TIMEOUT_MS = 2000;
/**
 * The store's own identity, read once before the app renders.
 *
 * <p>Public and unauthenticated by design — a shopper needs to know which site
 * they are on strictly before they could hold any token.
 */
export class StoreContextApi {
    http = inject(HttpClient);
    /**
     * Resolves to `null` rather than rejecting when the store cannot be read. The
     * caller's fallback is a rendering decision, not an error to surface: this
     * read decides how the storefront looks, never whether it works.
     */
    current(prefix) {
        const params = prefix ? { params: { path: prefix } } : {};
        return firstValueFrom(this.http.get('/storefront/v1/store-context', params).pipe(timeout(STORE_CONTEXT_TIMEOUT_MS), catchError(() => of(null))));
    }
    /** The switcher's options. An empty list simply hides the switcher. */
    sites() {
        return firstValueFrom(this.http.get('/storefront/v1/store-context/sites').pipe(timeout(STORE_CONTEXT_TIMEOUT_MS), catchError(() => of([]))));
    }
    static ɵfac = function StoreContextApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || StoreContextApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: StoreContextApi, factory: StoreContextApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(StoreContextApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
