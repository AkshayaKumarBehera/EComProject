import { Injectable, inject, signal } from '@angular/core';
import { CatalogApi } from './catalog.api';
import * as i0 from "@angular/core";
/**
 * The navigation tree, with a fallback that renders before the API answers.
 *
 * <p>Starting from a static tree is deliberate. The home page is prerendered at
 * build time, when no backend exists, and a menu that rendered empty until a
 * fetch resolved would ship an empty nav in the HTML — invisible to crawlers and
 * blank for the first paint. It also means a catalogue API outage degrades the
 * menu to its departments rather than removing navigation from the site.
 *
 * <p>The fallback lists departments only. Anything deeper would go stale against
 * the real taxonomy without anyone noticing, and departments change about once a
 * year.
 */
export class NavigationStore {
    api = inject(CatalogApi);
    /**
     * Departments, in the order the catalogue positions them.
     *
     * <p>This list has to agree with `category.position` in the database. It is
     * what server-side rendering emits before any API call has happened, so if
     * the two disagree the menu visibly rearranges itself the moment the real
     * taxonomy arrives.
     */
    static FALLBACK = [
        node('new-in', 'New Arrivals'),
        node('women', 'Women'),
        node('men', 'Men'),
        node('kids', 'Kids'),
        node('home-lifestyle', 'Home & Lifestyle'),
        node('sale', 'Sale'),
    ];
    _tree = signal(NavigationStore.FALLBACK, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_tree" }] : /* istanbul ignore next */ []));
    tree = this._tree.asReadonly();
    /** Upgrades the fallback to the real taxonomy. Failure leaves the fallback in place. */
    async load() {
        try {
            // Taken in the order the server sent. Menu order is merchandising, and it
            // belongs to whoever runs the catalogue — re-sorting it here would mean a
            // department could only be moved by a deploy.
            const tree = await this.api.navigation();
            if (tree.length)
                this._tree.set(tree);
        }
        catch {
            // Intentionally swallowed: the fallback is already rendering, and a menu
            // is not worth an error state on a page the customer came to browse.
        }
    }
    static ɵfac = function NavigationStore_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || NavigationStore)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: NavigationStore, factory: NavigationStore.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(NavigationStore, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
function node(code, name) {
    return { id: code, code, name, path: `/${code}`, productCount: 0, children: [] };
}
