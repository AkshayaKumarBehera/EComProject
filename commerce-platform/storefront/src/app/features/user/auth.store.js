import { Injectable, signal, computed, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../../core/safe-storage';
import * as i0 from "@angular/core";
/**
 * The signed-in customer's tokens.
 *
 * <p>Held in `localStorage` rather than a cookie, because the backend is
 * deliberately stateless and cookie-free — adding one would reintroduce CSRF for
 * a session the server does not keep. The trade is that a script on this origin
 * could read the token, which is what makes the fifteen-minute access-token
 * lifetime and refresh rotation load-bearing rather than decorative.
 *
 * <p>Storage is guarded by a platform check: `localStorage` does not exist during
 * server rendering, and touching it there breaks SSR outright.
 */
export class AuthStore {
    static KEY = 'kala.auth';
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    _tokens = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_tokens" }] : /* istanbul ignore next */ []));
    customerId = computed(() => this._tokens()?.customerId ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "customerId" }] : /* istanbul ignore next */ []));
    isSignedIn = computed(() => this._tokens() !== null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "isSignedIn" }] : /* istanbul ignore next */ []));
    constructor() {
        if (this.isBrowser)
            this.restore();
    }
    /** Null when signed out — the interceptor omits the header rather than sending "Bearer null". */
    accessToken() {
        return this._tokens()?.accessToken ?? null;
    }
    signIn(tokens) {
        const stored = {
            customerId: tokens.customerId,
            accessToken: tokens.accessToken,
            refreshToken: tokens.refreshToken,
            expiresAt: Date.now() + tokens.expiresInSeconds * 1000,
        };
        this._tokens.set(stored);
        this.persist(stored);
    }
    signOut() {
        this._tokens.set(null);
        if (this.isBrowser)
            safeStorage.remove(AuthStore.KEY);
    }
    persist(tokens) {
        if (this.isBrowser)
            safeStorage.write(AuthStore.KEY, JSON.stringify(tokens));
    }
    restore() {
        const raw = safeStorage.read(AuthStore.KEY);
        if (!raw)
            return;
        try {
            const tokens = JSON.parse(raw);
            // An expired access token is discarded rather than sent. Refresh rotation
            // will replace it; presenting a stale one just earns a 401 per request.
            if (tokens.expiresAt > Date.now())
                this._tokens.set(tokens);
            else
                safeStorage.remove(AuthStore.KEY);
        }
        catch {
            safeStorage.remove(AuthStore.KEY); // a corrupt entry is not worth recovering
        }
    }
    static ɵfac = function AuthStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || AuthStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: AuthStore, factory: AuthStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(AuthStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], () => [], null); })();
