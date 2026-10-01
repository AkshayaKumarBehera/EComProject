import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreLocatorApi } from './store-locator.api';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
function StoreLocatorPageComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 3);
    i0.ɵɵtext(1, "Loading stores\u2026");
    i0.ɵɵelementEnd();
} }
function StoreLocatorPageComponent_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 3);
    i0.ɵɵtext(1, "No stores are listed yet.");
    i0.ɵɵelementEnd();
} }
function StoreLocatorPageComponent_Conditional_9_For_2_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const location_r1 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵtextInterpolate1(", ", location_r1.addressLine2);
} }
function StoreLocatorPageComponent_Conditional_9_For_2_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const location_r1 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵtextInterpolate1(", ", location_r1.region);
} }
function StoreLocatorPageComponent_Conditional_9_For_2_Conditional_12_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const location_r1 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(location_r1.contactPhone);
} }
function StoreLocatorPageComponent_Conditional_9_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li", 5)(1, "h2");
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "address");
    i0.ɵɵtext(4);
    i0.ɵɵconditionalCreate(5, StoreLocatorPageComponent_Conditional_9_For_2_Conditional_5_Template, 1, 1);
    i0.ɵɵelement(6, "br");
    i0.ɵɵtext(7);
    i0.ɵɵconditionalCreate(8, StoreLocatorPageComponent_Conditional_9_For_2_Conditional_8_Template, 1, 1);
    i0.ɵɵtext(9);
    i0.ɵɵelement(10, "br");
    i0.ɵɵtext(11);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(12, StoreLocatorPageComponent_Conditional_9_For_2_Conditional_12_Template, 2, 1, "p", 6);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const location_r1 = ctx.$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(location_r1.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", location_r1.addressLine1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(location_r1.addressLine2 ? 5 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", location_r1.city);
    i0.ɵɵadvance();
    i0.ɵɵconditional(location_r1.region ? 8 : -1);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", location_r1.postalCode);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", location_r1.country, " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(location_r1.contactPhone ? 12 : -1);
} }
function StoreLocatorPageComponent_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 4);
    i0.ɵɵrepeaterCreate(1, StoreLocatorPageComponent_Conditional_9_For_2_Template, 13, 8, "li", 5, _forTrack0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.locations());
} }
/**
 * Real content for the "Store Locator" link every page's header and footer
 * already carry — previously dead (`href="/stores"`, no route behind it).
 * Public and unauthenticated on the backend, so this loads fine during SSR
 * too, unlike per-customer pages like Wishlist.
 */
export class StoreLocatorPageComponent {
    api = inject(StoreLocatorApi);
    locations = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "locations" }] : /* istanbul ignore next */ []));
    loading = signal(true, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loading" }] : /* istanbul ignore next */ []));
    constructor() {
        void this.load();
    }
    async load() {
        this.loading.set(true);
        this.locations.set(await this.api.list());
        this.loading.set(false);
    }
    static ɵfac = function StoreLocatorPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || StoreLocatorPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: StoreLocatorPageComponent, selectors: [["app-store-locator-page"]], decls: 11, vars: 1, consts: [["id", "main", 1, "container"], [1, "head"], [1, "sub"], [1, "status"], [1, "locations"], [1, "location"], [1, "phone"]], template: function StoreLocatorPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0)(2, "header", 1)(3, "h1");
            i0.ɵɵtext(4, "Store Locator");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(5, "p", 2);
            i0.ɵɵtext(6, "Find a Kal\u0101 store near you.");
            i0.ɵɵelementEnd()();
            i0.ɵɵconditionalCreate(7, StoreLocatorPageComponent_Conditional_7_Template, 2, 0, "p", 3)(8, StoreLocatorPageComponent_Conditional_8_Template, 2, 0, "p", 3)(9, StoreLocatorPageComponent_Conditional_9_Template, 3, 0, "ul", 4);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(10, "app-site-footer");
        } if (rf & 2) {
            i0.ɵɵadvance(7);
            i0.ɵɵconditional(ctx.loading() ? 7 : ctx.locations().length === 0 ? 8 : 9);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent], styles: [".head[_ngcontent-%COMP%] { padding-block: var(--%NS%s-8) var(--%NS%s-6); }\n.head[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-3xl); font-weight: var(--%NS%w-regular); margin: 0; }\n.sub[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); margin: var(--%NS%s-2) 0 0; }\n\n.status[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); padding-block: var(--%NS%s-6); }\n\n.locations[_ngcontent-%COMP%] {\n  list-style: none;\n  margin: 0 0 var(--%NS%s-8);\n  padding: 0;\n  display: grid;\n  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));\n  gap: var(--%NS%s-5);\n}\n\n.location[_ngcontent-%COMP%] {\n  padding: var(--%NS%s-5);\n  border: 1px solid var(--%NS%c-border, #eee);\n  border-radius: var(--%NS%radius, 8px);\n\n  h2 { margin: 0 0 var(--%NS%s-3); font-size: var(--%NS%t-lg); font-weight: var(--%NS%w-semibold); }\n  address { font-style: normal; color: var(--%NS%c-ink-soft); font-size: var(--%NS%t-sm); line-height: 1.6; }\n  .phone { margin: var(--%NS%s-3) 0 0; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n}"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(StoreLocatorPageComponent, [{
        type: Component,
        args: [{ selector: 'app-store-locator-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  <header class=\"head\">\n    <h1>Store Locator</h1>\n    <p class=\"sub\">Find a Kal\u0101 store near you.</p>\n  </header>\n\n  @if (loading()) {\n    <p class=\"status\">Loading stores\u2026</p>\n  } @else if (locations().length === 0) {\n    <p class=\"status\">No stores are listed yet.</p>\n  } @else {\n    <ul class=\"locations\">\n      @for (location of locations(); track location.id) {\n        <li class=\"location\">\n          <h2>{{ location.name }}</h2>\n          <address>\n            {{ location.addressLine1 }}@if (location.addressLine2) {, {{ location.addressLine2 }}}<br>\n            {{ location.city }}@if (location.region) {, {{ location.region }}} {{ location.postalCode }}<br>\n            {{ location.country }}\n          </address>\n          @if (location.contactPhone) { <p class=\"phone\">{{ location.contactPhone }}</p> }\n        </li>\n      }\n    </ul>\n  }\n</main>\n\n<app-site-footer />\n", styles: [".head { padding-block: var(--s-8) var(--s-6); }\n.head h1 { font-family: var(--f-display); font-size: var(--t-3xl); font-weight: var(--w-regular); margin: 0; }\n.sub { color: var(--c-ink-muted); margin: var(--s-2) 0 0; }\n\n.status { color: var(--c-ink-muted); padding-block: var(--s-6); }\n\n.locations {\n  list-style: none;\n  margin: 0 0 var(--s-8);\n  padding: 0;\n  display: grid;\n  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));\n  gap: var(--s-5);\n}\n\n.location {\n  padding: var(--s-5);\n  border: 1px solid var(--c-border, #eee);\n  border-radius: var(--radius, 8px);\n\n  h2 { margin: 0 0 var(--s-3); font-size: var(--t-lg); font-weight: var(--w-semibold); }\n  address { font-style: normal; color: var(--c-ink-soft); font-size: var(--t-sm); line-height: 1.6; }\n  .phone { margin: var(--s-3) 0 0; font-size: var(--t-sm); color: var(--c-ink-muted); }\n}\n"] }]
    }], () => [], null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(StoreLocatorPageComponent, { className: "StoreLocatorPageComponent", filePath: "src/app/features/store-locator/store-locator.page.ts", lineNumber: 19 }); })();
