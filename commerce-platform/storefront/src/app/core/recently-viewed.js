import { Injectable, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from './safe-storage';
import * as i0 from "@angular/core";
/**
 * Product pages the shopper has actually looked at, most recent first.
 *
 * <p>Per-browser rather than per-account: the point is "what was I just
 * looking at", which a signed-out shopper needs as much as a signed-in one,
 * and which should not follow them to a different device.
 */
export class RecentlyViewedService {
    static KEY = 'kala:recently-viewed';
    static MAX = 8;
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    /** Everything seen so far, oldest first excluded — newest is always [0]. */
    list(excludeCode) {
        if (!this.isBrowser)
            return [];
        return this.readAll().filter(tile => tile.code !== excludeCode);
    }
    /**
     * Records a visit.
     *
     * <p>A repeat visit moves the product back to the front rather than adding a
     * second entry — the list says what a shopper is interested in now, not how
     * many times they have reloaded the page.
     */
    record(tile) {
        if (!this.isBrowser)
            return;
        const rest = this.readAll().filter(t => t.code !== tile.code);
        const next = [tile, ...rest].slice(0, RecentlyViewedService.MAX);
        safeStorage.write(RecentlyViewedService.KEY, JSON.stringify(next));
    }
    readAll() {
        const raw = safeStorage.read(RecentlyViewedService.KEY);
        if (!raw)
            return [];
        try {
            const parsed = JSON.parse(raw);
            return Array.isArray(parsed) ? parsed : [];
        }
        catch {
            return [];
        }
    }
    static ɵfac = function RecentlyViewedService_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || RecentlyViewedService)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: RecentlyViewedService, factory: RecentlyViewedService.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(RecentlyViewedService, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
