import { Component, ChangeDetectionStrategy, input } from '@angular/core';
import { ProductCardComponent } from '../product-card/product-card';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.code;
function ProductRailComponent_Conditional_0_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 2);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductRailComponent_Conditional_0_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "a", 3);
    i0.ɵɵtext(1, "View all");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵproperty("href", ctx, i0.ɵɵsanitizeUrl);
} }
function ProductRailComponent_Conditional_0_For_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li");
    i0.ɵɵelement(1, "app-product-card", 5);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const product_r1 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵproperty("product", product_r1);
} }
function ProductRailComponent_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 0)(1, "header", 1)(2, "div")(3, "h2");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, ProductRailComponent_Conditional_0_Conditional_5_Template, 2, 1, "p", 2);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(6, ProductRailComponent_Conditional_0_Conditional_6_Template, 2, 1, "a", 3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "ul", 4);
    i0.ɵɵrepeaterCreate(8, ProductRailComponent_Conditional_0_For_9_Template, 2, 1, "li", null, _forTrack0);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    let tmp_3_0;
    let tmp_4_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵattribute("aria-label", ctx_r1.title());
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(ctx_r1.title());
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_3_0 = ctx_r1.subtitle()) ? 5 : -1, tmp_3_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_4_0 = ctx_r1.viewAllHref()) ? 6 : -1, tmp_4_0);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(ctx_r1.products());
} }
/**
 * A titled, horizontally-scrolling row of product tiles.
 *
 * <p>The home page's curated rails and a product page's "similar products" or
 * "recently viewed" are the same shape — a title, an optional link, a row of
 * tiles — so this is the one component both build on rather than each growing
 * its own markup.
 */
export class ProductRailComponent {
    title = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "title" }] : /* istanbul ignore next */ []));
    subtitle = input(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "subtitle" }] : /* istanbul ignore next */ []));
    viewAllHref = input(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "viewAllHref" }] : /* istanbul ignore next */ []));
    products = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "products" }] : /* istanbul ignore next */ []));
    static ɵfac = function ProductRailComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ProductRailComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: ProductRailComponent, selectors: [["app-product-rail"]], inputs: { title: [1, "title"], subtitle: [1, "subtitle"], viewAllHref: [1, "viewAllHref"], products: [1, "products"] }, decls: 1, vars: 1, consts: [[1, "rail-section"], [1, "section-head"], [1, "sub"], [1, "view-all", 3, "href"], [1, "rail"], [3, "product"]], template: function ProductRailComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵconditionalCreate(0, ProductRailComponent_Conditional_0_Template, 10, 4, "section", 0);
        } if (rf & 2) {
            i0.ɵɵconditional(ctx.products().length ? 0 : -1);
        } }, dependencies: [ProductCardComponent], styles: [".rail-section[_ngcontent-%COMP%] {\n  margin-top: var(--%NS%s-12);\n}\n\n.section-head[_ngcontent-%COMP%] {\n  display: flex;\n  align-items: flex-end;\n  justify-content: space-between;\n  gap: var(--%NS%s-4);\n  margin-bottom: var(--%NS%s-5);\n}\n\n.section-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] {\n  font-family: var(--%NS%f-display);\n  font-size: var(--%NS%t-2xl);\n  font-weight: var(--%NS%w-regular);\n}\n\n.sub[_ngcontent-%COMP%] {\n  font-size: var(--%NS%t-sm);\n  color: var(--%NS%c-ink-soft);\n  margin-top: var(--%NS%s-1);\n}\n\n.view-all[_ngcontent-%COMP%] {\n  font-size: var(--%NS%t-sm);\n  font-weight: var(--%NS%w-medium);\n  border-bottom: 1px solid currentColor;\n  padding-bottom: 1px;\n  white-space: nowrap;\n}\n\n.rail[_ngcontent-%COMP%] {\n  display: grid;\n  grid-auto-flow: column;\n  grid-auto-columns: minmax(180px, 1fr);\n  gap: var(--%NS%s-4);\n  overflow-x: auto;\n  scroll-snap-type: x mandatory;\n  padding-bottom: var(--%NS%s-2);\n  scrollbar-width: thin;\n}\n\n.rail[_ngcontent-%COMP%]    > li[_ngcontent-%COMP%] {\n  scroll-snap-align: start;\n}\n\n@media (min-width: 900px) {\n  .rail[_ngcontent-%COMP%] {\n    grid-auto-columns: minmax(220px, 1fr);\n  }\n}"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ProductRailComponent, [{
        type: Component,
        args: [{ selector: 'app-product-rail', changeDetection: ChangeDetectionStrategy.OnPush, imports: [ProductCardComponent], template: "@if (products().length) {\n  <section class=\"rail-section\" [attr.aria-label]=\"title()\">\n    <header class=\"section-head\">\n      <div>\n        <h2>{{ title() }}</h2>\n        @if (subtitle(); as sub) { <p class=\"sub\">{{ sub }}</p> }\n      </div>\n      @if (viewAllHref(); as href) {\n        <a class=\"view-all\" [href]=\"href\">View all</a>\n      }\n    </header>\n\n    <!-- A scroll-snapping row rather than a JS carousel: it works before\n         hydration, honours reduced motion, and is how a phone expects to\n         behave. -->\n    <ul class=\"rail\">\n      @for (product of products(); track product.code) {\n        <li><app-product-card [product]=\"product\" /></li>\n      }\n    </ul>\n  </section>\n}\n", styles: [".rail-section {\n  margin-top: var(--s-12);\n}\n\n.section-head {\n  display: flex;\n  align-items: flex-end;\n  justify-content: space-between;\n  gap: var(--s-4);\n  margin-bottom: var(--s-5);\n}\n\n.section-head h2 {\n  font-family: var(--f-display);\n  font-size: var(--t-2xl);\n  font-weight: var(--w-regular);\n}\n\n.sub {\n  font-size: var(--t-sm);\n  color: var(--c-ink-soft);\n  margin-top: var(--s-1);\n}\n\n.view-all {\n  font-size: var(--t-sm);\n  font-weight: var(--w-medium);\n  border-bottom: 1px solid currentColor;\n  padding-bottom: 1px;\n  white-space: nowrap;\n}\n\n.rail {\n  display: grid;\n  grid-auto-flow: column;\n  grid-auto-columns: minmax(180px, 1fr);\n  gap: var(--s-4);\n  overflow-x: auto;\n  scroll-snap-type: x mandatory;\n  padding-bottom: var(--s-2);\n  scrollbar-width: thin;\n}\n\n.rail > li {\n  scroll-snap-align: start;\n}\n\n@media (min-width: 900px) {\n  .rail {\n    grid-auto-columns: minmax(220px, 1fr);\n  }\n}\n"] }]
    }], null, { title: [{ type: i0.Input, args: [{ isSignal: true, alias: "title", required: true }] }], subtitle: [{ type: i0.Input, args: [{ isSignal: true, alias: "subtitle", required: false }] }], viewAllHref: [{ type: i0.Input, args: [{ isSignal: true, alias: "viewAllHref", required: false }] }], products: [{ type: i0.Input, args: [{ isSignal: true, alias: "products", required: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(ProductRailComponent, { className: "ProductRailComponent", filePath: "src/app/shared/product-rail/product-rail.ts", lineNumber: 20 }); })();
