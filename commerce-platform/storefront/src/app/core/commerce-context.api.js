import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, firstValueFrom, of, timeout } from 'rxjs';
import * as i0 from "@angular/core";
/** Same deadline and the same reasoning as `StoreContextApi` — see its note. */
const CONTEXT_TIMEOUT_MS = 2000;
/**
 * The market, country, currency and language the storefront is trading in.
 *
 * <p>Read at bootstrap alongside the store's identity, and written whenever the
 * shopper uses a selector. The write is not fire-and-forget: it is the call that
 * reprices the cart, and its answer is what the shopper has to be shown.
 */
export class CommerceContextApi {
    http = inject(HttpClient);
    /**
     * Resolves to `null` rather than rejecting. A site with no markets configured
     * yet still has a catalogue to render; the selectors simply do not appear.
     */
    current() {
        return firstValueFrom(this.http.get('/storefront/v1/context').pipe(timeout(CONTEXT_TIMEOUT_MS), catchError(() => of(null))));
    }
    /**
     * Unlike the read, this one rejects.
     *
     * <p>A refused selection has to reach the shopper. Swallowing it would leave
     * the currency switcher looking like it worked while every price on the page
     * stayed as it was — and if a cart was in play, it would hide the fact that
     * the repricing never happened.
     */
    select(selection) {
        return firstValueFrom(this.http.put('/storefront/v1/context', selection));
    }
    static ɵfac = function CommerceContextApi_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CommerceContextApi)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CommerceContextApi, factory: CommerceContextApi.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CommerceContextApi, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
