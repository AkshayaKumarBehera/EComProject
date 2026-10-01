import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { HomeDataService } from './home.data';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.headline;
const _forTrack1 = ($index, $item) => $item.code;
const _forTrack2 = ($index, $item) => $item.title;
function HomePageComponent_For_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "article", 16);
    i0.ɵɵelement(1, "img", 17);
    i0.ɵɵelementStart(2, "div", 18)(3, "div", 19)(4, "h1");
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(6, "p");
    i0.ɵɵtext(7);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(8, "a", 20);
    i0.ɵɵtext(9);
    i0.ɵɵelementEnd()()()();
} if (rf & 2) {
    const slide_r1 = ctx.$implicit;
    const ɵ$index_7_r2 = ctx.$index;
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵclassProp("right", slide_r1.align === "right");
    i0.ɵɵproperty("hidden", ɵ$index_7_r2 !== ctx_r2.activeSlide());
    i0.ɵɵattribute("aria-label", ɵ$index_7_r2 + 1 + " of " + ctx_r2.data.hero().length);
    i0.ɵɵadvance();
    i0.ɵɵproperty("src", slide_r1.imageUrl, i0.ɵɵsanitizeUrl)("alt", "");
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(slide_r1.headline);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(slide_r1.subhead);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", slide_r1.ctaHref, i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(slide_r1.ctaLabel);
} }
function HomePageComponent_Conditional_5_For_6_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "li")(1, "button", 24);
    i0.ɵɵlistener("click", function HomePageComponent_Conditional_5_For_6_Template_button_click_1_listener() { const ɵ$index_34_r6 = i0.ɵɵrestoreView(_r5).$index; const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.activeSlide.set(ɵ$index_34_r6)); });
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ɵ$index_34_r6 = ctx.$index;
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵclassProp("on", ɵ$index_34_r6 === ctx_r2.activeSlide());
    i0.ɵɵattribute("aria-label", "Go to slide " + (ɵ$index_34_r6 + 1));
} }
function HomePageComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 21);
    i0.ɵɵlistener("click", function HomePageComponent_Conditional_5_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r4); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.step(-1)); });
    i0.ɵɵtext(1, "\u2039");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "button", 22);
    i0.ɵɵlistener("click", function HomePageComponent_Conditional_5_Template_button_click_2_listener() { i0.ɵɵrestoreView(_r4); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.step(1)); });
    i0.ɵɵtext(3, "\u203A");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "ul", 23);
    i0.ɵɵrepeaterCreate(5, HomePageComponent_Conditional_5_For_6_Template, 2, 3, "li", null, _forTrack0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵrepeater(ctx_r2.data.hero());
} }
function HomePageComponent_For_27_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li")(1, "a", 25);
    i0.ɵɵelement(2, "img", 26);
    i0.ɵɵelementStart(3, "span");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const category_r7 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", "/in/c/" + category_r7.code, i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵproperty("src", category_r7.imageUrl, i0.ɵɵsanitizeUrl)("alt", "");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(category_r7.name);
} }
function HomePageComponent_For_29_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 28);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function HomePageComponent_For_29_For_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li");
    i0.ɵɵelement(1, "app-product-card", 31);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const product_r8 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵproperty("product", product_r8);
} }
function HomePageComponent_For_29_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 14)(1, "header", 27)(2, "div")(3, "h2");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, HomePageComponent_For_29_Conditional_5_Template, 2, 1, "p", 28);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(6, "a", 29);
    i0.ɵɵtext(7, "View all");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(8, "ul", 30);
    i0.ɵɵrepeaterCreate(9, HomePageComponent_For_29_For_10_Template, 2, 1, "li", null, _forTrack1);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    let tmp_12_0;
    const rail_r9 = ctx.$implicit;
    i0.ɵɵattribute("aria-label", rail_r9.title);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(rail_r9.title);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_12_0 = rail_r9.subtitle) ? 5 : -1, tmp_12_0);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", rail_r9.viewAllHref, i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(3);
    i0.ɵɵrepeater(rail_r9.products);
} }
/**
 * The home page.
 *
 * <p>Ordered by what an Indian fashion shopper actually does on arrival: look at
 * the campaign, jump to a category, then browse a curated rail. Everything above
 * the fold is server-rendered — this page is the primary organic landing surface,
 * and it has to be readable on a mid-range Android over patchy mobile data.
 *
 * <p>The delivery check sits high on purpose. "Do you deliver to my PIN code, and
 * can I pay cash?" is the question that decides whether the rest of the page is
 * worth reading, and burying it until checkout wastes the visit.
 */
export class HomePageComponent {
    data = inject(HomeDataService);
    /**
     * Which hero slide is showing.
     *
     * <p>Advanced only by the customer. An auto-rotating hero moves the thing
     * someone is reading out from under them, and is one of the most reliably
     * disliked patterns in retail — so the controls exist and the timer does not.
     */
    activeSlide = signal(0, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeSlide" }] : /* istanbul ignore next */ []));
    step(delta) {
        const count = this.data.hero().length;
        this.activeSlide.update(current => (current + delta + count) % count);
    }
    static ɵfac = function HomePageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || HomePageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: HomePageComponent, selectors: [["app-home-page"]], decls: 53, vars: 1, consts: [["id", "main"], ["aria-roledescription", "carousel", "aria-label", "Featured collections", 1, "hero"], [1, "slide", 3, "right", "hidden"], ["aria-labelledby", "check-h", 1, "container", "check"], ["id", "check-h", 1, "visually-hidden"], [1, "check-form", 3, "submit"], ["for", "pin"], ["id", "pin", "name", "pin", "type", "text", "inputmode", "numeric", "pattern", "[1-9][0-9]{5}", "maxlength", "6", "placeholder", "700016", "autocomplete", "postal-code"], ["type", "submit", 1, "btn", "btn-sm"], [1, "check-note"], ["aria-labelledby", "cat-h", 1, "container", "finds"], [1, "finds-title"], ["id", "cat-h"], [1, "cats"], [1, "container", "section"], ["aria-label", "Why shop with us", 1, "container", "trust"], [1, "slide", 3, "hidden"], ["width", "1600", "height", "900", "fetchpriority", "high", "decoding", "async", 1, "hero-img", 3, "src", "alt"], [1, "container", "hero-inner"], [1, "hero-copy"], [1, "btn", 3, "href"], ["type", "button", "aria-label", "Previous slide", 1, "arrow", "prev", 3, "click"], ["type", "button", "aria-label", "Next slide", 1, "arrow", "next", 3, "click"], [1, "dots"], ["type", "button", 3, "click"], [3, "href"], ["width", "400", "height", "500", "loading", "lazy", "decoding", "async", 3, "src", "alt"], [1, "section-head"], [1, "sub"], [1, "view-all", 3, "href"], [1, "rail"], [3, "product"]], template: function HomePageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0)(2, "section", 1);
            i0.ɵɵrepeaterCreate(3, HomePageComponent_For_4_Template, 10, 10, "article", 2, _forTrack0);
            i0.ɵɵconditionalCreate(5, HomePageComponent_Conditional_5_Template, 7, 0);
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(6, "section", 3)(7, "h2", 4);
            i0.ɵɵtext(8, "Check delivery to your area");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(9, "form", 5);
            i0.ɵɵlistener("submit", function HomePageComponent_Template_form_submit_9_listener($event) { return $event.preventDefault(); });
            i0.ɵɵelementStart(10, "label", 6);
            i0.ɵɵtext(11, "Delivery PIN code");
            i0.ɵɵelementEnd();
            i0.ɵɵelement(12, "input", 7);
            i0.ɵɵelementStart(13, "button", 8);
            i0.ɵɵtext(14, "Check");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(15, "span", 9);
            i0.ɵɵtext(16, "See delivery date and cash-on-delivery availability");
            i0.ɵɵelementEnd()()();
            i0.ɵɵelementStart(17, "section", 10)(18, "div", 11)(19, "h2", 12);
            i0.ɵɵtext(20, "Fantastic");
            i0.ɵɵelement(21, "br");
            i0.ɵɵtext(22, "Finds");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(23, "p");
            i0.ɵɵtext(24, "Everyday pieces, under \u20B91,499");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(25, "ul", 13);
            i0.ɵɵrepeaterCreate(26, HomePageComponent_For_27_Template, 5, 4, "li", null, _forTrack1);
            i0.ɵɵelementEnd()();
            i0.ɵɵrepeaterCreate(28, HomePageComponent_For_29_Template, 11, 4, "section", 14, _forTrack2);
            i0.ɵɵelementStart(30, "section", 15)(31, "ul")(32, "li")(33, "strong");
            i0.ɵɵtext(34, "Free delivery");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(35, "span");
            i0.ɵɵtext(36, "on orders over \u20B9999");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(37, "li")(38, "strong");
            i0.ɵɵtext(39, "7-day returns");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(40, "span");
            i0.ɵɵtext(41, "from the day of delivery");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(42, "li")(43, "strong");
            i0.ɵɵtext(44, "Cash on delivery");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(45, "span");
            i0.ɵɵtext(46, "available on most PIN codes");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(47, "li")(48, "strong");
            i0.ɵɵtext(49, "Secure payments");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(50, "span");
            i0.ɵɵtext(51, "UPI, cards, net banking, wallets");
            i0.ɵɵelementEnd()()()()();
            i0.ɵɵelement(52, "app-site-footer");
        } if (rf & 2) {
            i0.ɵɵadvance(3);
            i0.ɵɵrepeater(ctx.data.hero());
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.data.hero().length > 1 ? 5 : -1);
            i0.ɵɵadvance(21);
            i0.ɵɵrepeater(ctx.data.categories());
            i0.ɵɵadvance(2);
            i0.ɵɵrepeater(ctx.data.rails());
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.hero[_ngcontent-%COMP%] { position: relative; background: var(--%NS%c-ink); }\n.slide[_ngcontent-%COMP%] { position: relative; }\n.slide[hidden][_ngcontent-%COMP%] { display: none; }\n.hero-img[_ngcontent-%COMP%] { width: 100%; height: clamp(340px, 44vw, 560px); object-fit: cover; opacity: 0.82; }\n.hero-inner[_ngcontent-%COMP%] { position: absolute; inset: 0; display: flex; align-items: center;\n              justify-content: flex-end; }\n.slide[_ngcontent-%COMP%]:not(.right)   .hero-inner[_ngcontent-%COMP%] { justify-content: flex-start; }\n.hero-copy[_ngcontent-%COMP%] { max-width: 26rem; color: #fff; text-align: center; }\n\n\n\n.hero-copy[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-4xl);\n                font-weight: var(--%NS%w-regular); line-height: 1.1; text-wrap: balance;\n                text-shadow: 0 1px 24px rgb(42 31 28 / 0.4); }\n.hero-copy[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { margin-block: var(--%NS%s-4) var(--%NS%s-6); font-size: var(--%NS%t-base);\n               opacity: 0.92; text-wrap: balance; }\n\n.btn[_ngcontent-%COMP%] { display: inline-block; background: var(--%NS%c-surface-deep); color: var(--%NS%c-ink);\n       padding: var(--%NS%s-4) var(--%NS%s-8); border: 0; cursor: pointer;\n       font-size: var(--%NS%t-xs); font-weight: var(--%NS%w-medium);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.btn[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface); }\n.btn-sm[_ngcontent-%COMP%] { padding: var(--%NS%s-3) var(--%NS%s-5); background: var(--%NS%c-accent); color: #fff; }\n.btn-sm[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n\n.arrow[_ngcontent-%COMP%] { position: absolute; inset-block-start: 50%; transform: translateY(-50%);\n         width: 38px; height: 38px; border-radius: 50%; border: 0; cursor: pointer;\n         background: rgb(255 255 255 / 0.75); color: var(--%NS%c-ink); font-size: 22px;\n         line-height: 1; display: grid; place-items: center; }\n.arrow[_ngcontent-%COMP%]:hover { background: #fff; }\n.prev[_ngcontent-%COMP%] { inset-inline-start: var(--%NS%s-4); }\n.next[_ngcontent-%COMP%] { inset-inline-end: var(--%NS%s-4); }\n\n.dots[_ngcontent-%COMP%] { position: absolute; inset-block-end: var(--%NS%s-4); inset-inline: 0;\n        display: flex; justify-content: center; gap: var(--%NS%s-2); }\n.dots[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { width: 7px; height: 7px; border-radius: 50%; border: 0; padding: 0;\n               background: rgb(255 255 255 / 0.5); cursor: pointer; }\n.dots[_ngcontent-%COMP%]   .on[_ngcontent-%COMP%] { background: var(--%NS%c-accent); }\n\n.check[_ngcontent-%COMP%] { margin-top: var(--%NS%s-6); }\n.check-form[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); flex-wrap: wrap;\n              background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n              border-radius: var(--%NS%radius); padding: var(--%NS%s-4); }\n.check-form[_ngcontent-%COMP%]   label[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium); }\n.check-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { width: 8rem; padding: var(--%NS%s-2) var(--%NS%s-3); font-size: var(--%NS%t-base);\n                    border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.check-note[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.section[_ngcontent-%COMP%] { margin-top: var(--%NS%s-12); }\n.section-head[_ngcontent-%COMP%] { display: flex; align-items: flex-end; justify-content: space-between;\n                gap: var(--%NS%s-4); margin-bottom: var(--%NS%s-5); }\n.section-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl);\n                   font-weight: var(--%NS%w-regular); }\n.sub[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-1); }\n.view-all[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium);\n            border-bottom: 1px solid currentColor; padding-bottom: 1px; white-space: nowrap; }\n\n\n\n\n.finds[_ngcontent-%COMP%] { margin-top: var(--%NS%s-12); background: var(--%NS%c-surface-warm);\n         padding: var(--%NS%s-10) var(--%NS%s-6); display: grid; gap: var(--%NS%s-8); }\n@media (min-width: 900px) {\n  .finds[_ngcontent-%COMP%] { grid-template-columns: 220px 1fr; align-items: center;\n           padding-inline: var(--%NS%s-10); }\n}\n.finds-title[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-3xl);\n                  font-weight: var(--%NS%w-regular); line-height: 1.05; color: var(--%NS%c-ink); }\n.finds-title[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { margin-top: var(--%NS%s-3); font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n\n.cats[_ngcontent-%COMP%] { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(190px, 1fr);\n        gap: var(--%NS%s-4); overflow-x: auto; scroll-snap-type: x mandatory;\n        padding-bottom: var(--%NS%s-2); }\n.cats[_ngcontent-%COMP%]    > li[_ngcontent-%COMP%] { scroll-snap-align: start; }\n.cats[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { position: relative; display: block; }\n.cats[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { aspect-ratio: 3 / 4; object-fit: cover; width: 100%; height: auto; }\n\n\n.cats[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { position: absolute; inset-inline-start: var(--%NS%s-4);\n             inset-block-end: var(--%NS%s-4); color: #fff; font-family: var(--%NS%f-display);\n             font-size: var(--%NS%t-lg); text-shadow: 0 1px 12px rgb(42 31 28 / 0.6); }\n.cats[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]::after { content: \"\"; position: absolute; inset: 0;\n                 background: linear-gradient(to top, rgb(42 31 28 / 0.55), transparent 45%); }\n\n.rail[_ngcontent-%COMP%] { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(180px, 1fr);\n        gap: var(--%NS%s-4); overflow-x: auto; scroll-snap-type: x mandatory;\n        padding-bottom: var(--%NS%s-2); scrollbar-width: thin; }\n.rail[_ngcontent-%COMP%]    > li[_ngcontent-%COMP%] { scroll-snap-align: start; }\n@media (min-width: 900px) {\n  .rail[_ngcontent-%COMP%] { grid-auto-columns: minmax(220px, 1fr); }\n}\n\n.trust[_ngcontent-%COMP%] { margin-top: var(--%NS%s-12); }\n.trust[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-4);\n            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }\n.trust[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { display: grid; gap: 2px; padding: var(--%NS%s-4); background: var(--%NS%c-surface);\n            border: 1px solid var(--%NS%c-border); border-radius: var(--%NS%radius); }\n.trust[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold); }\n.trust[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(HomePageComponent, [{
        type: Component,
        args: [{ selector: 'app-home-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], template: "<app-site-header />\n\n<main id=\"main\">\n  <section class=\"hero\" aria-roledescription=\"carousel\" aria-label=\"Featured collections\">\n    @for (slide of data.hero(); track slide.headline; let i = $index) {\n      <article class=\"slide\" [class.right]=\"slide.align === 'right'\"\n               [hidden]=\"i !== activeSlide()\"\n               [attr.aria-label]=\"(i + 1) + ' of ' + data.hero().length\">\n        <img class=\"hero-img\" [src]=\"slide.imageUrl\" [alt]=\"''\"\n             width=\"1600\" height=\"900\" fetchpriority=\"high\" decoding=\"async\">\n        <div class=\"container hero-inner\">\n          <div class=\"hero-copy\">\n            <h1>{{ slide.headline }}</h1>\n            <p>{{ slide.subhead }}</p>\n            <a class=\"btn\" [href]=\"slide.ctaHref\">{{ slide.ctaLabel }}</a>\n          </div>\n        </div>\n      </article>\n    }\n\n    @if (data.hero().length > 1) {\n      <button type=\"button\" class=\"arrow prev\" (click)=\"step(-1)\" aria-label=\"Previous slide\">\u2039</button>\n      <button type=\"button\" class=\"arrow next\" (click)=\"step(1)\" aria-label=\"Next slide\">\u203A</button>\n      <ul class=\"dots\">\n        @for (slide of data.hero(); track slide.headline; let i = $index) {\n          <li><button type=\"button\" [class.on]=\"i === activeSlide()\"\n                      (click)=\"activeSlide.set(i)\"\n                      [attr.aria-label]=\"'Go to slide ' + (i + 1)\"></button></li>\n        }\n      </ul>\n    }\n  </section>\n\n  <section class=\"container check\" aria-labelledby=\"check-h\">\n    <h2 id=\"check-h\" class=\"visually-hidden\">Check delivery to your area</h2>\n    <form class=\"check-form\" (submit)=\"$event.preventDefault()\">\n      <label for=\"pin\">Delivery PIN code</label>\n      <input id=\"pin\" name=\"pin\" type=\"text\" inputmode=\"numeric\"\n             pattern=\"[1-9][0-9]{5}\" maxlength=\"6\" placeholder=\"700016\"\n             autocomplete=\"postal-code\">\n      <button type=\"submit\" class=\"btn btn-sm\">Check</button>\n      <span class=\"check-note\">See delivery date and cash-on-delivery availability</span>\n    </form>\n  </section>\n\n  <section class=\"container finds\" aria-labelledby=\"cat-h\">\n    <div class=\"finds-title\">\n      <h2 id=\"cat-h\">Fantastic<br>Finds</h2>\n      <p>Everyday pieces, under \u20B91,499</p>\n    </div>\n    <ul class=\"cats\">\n      @for (category of data.categories(); track category.code) {\n        <li>\n          <a [href]=\"'/in/c/' + category.code\">\n            <img [src]=\"category.imageUrl\" [alt]=\"''\" width=\"400\" height=\"500\"\n                 loading=\"lazy\" decoding=\"async\">\n            <span>{{ category.name }}</span>\n          </a>\n        </li>\n      }\n    </ul>\n  </section>\n\n  @for (rail of data.rails(); track rail.title) {\n    <section class=\"container section\" [attr.aria-label]=\"rail.title\">\n      <header class=\"section-head\">\n        <div>\n          <h2>{{ rail.title }}</h2>\n          @if (rail.subtitle; as subtitle) { <p class=\"sub\">{{ subtitle }}</p> }\n        </div>\n        <a class=\"view-all\" [href]=\"rail.viewAllHref\">View all</a>\n      </header>\n\n      <!-- A scroll-snapping row rather than a JS carousel: it works before\n           hydration, honours reduced motion, and is how a phone expects to\n           behave. A custom carousel would be more code and worse. -->\n      <ul class=\"rail\">\n        @for (product of rail.products; track product.code) {\n          <li><app-product-card [product]=\"product\" /></li>\n        }\n      </ul>\n    </section>\n  }\n\n  <section class=\"container trust\" aria-label=\"Why shop with us\">\n    <ul>\n      <li><strong>Free delivery</strong><span>on orders over \u20B9999</span></li>\n      <li><strong>7-day returns</strong><span>from the day of delivery</span></li>\n      <li><strong>Cash on delivery</strong><span>available on most PIN codes</span></li>\n      <li><strong>Secure payments</strong><span>UPI, cards, net banking, wallets</span></li>\n    </ul>\n  </section>\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.hero { position: relative; background: var(--c-ink); }\n.slide { position: relative; }\n.slide[hidden] { display: none; }\n.hero-img { width: 100%; height: clamp(340px, 44vw, 560px); object-fit: cover; opacity: 0.82; }\n.hero-inner { position: absolute; inset: 0; display: flex; align-items: center;\n              justify-content: flex-end; }\n.slide:not(.right) .hero-inner { justify-content: flex-start; }\n.hero-copy { max-width: 26rem; color: #fff; text-align: center; }\n\n/* Serif display, generous leading, no tightening: the heritage voice reads\n   as unhurried, and negative tracking undoes that immediately. */\n.hero-copy h1 { font-family: var(--f-display); font-size: var(--t-4xl);\n                font-weight: var(--w-regular); line-height: 1.1; text-wrap: balance;\n                text-shadow: 0 1px 24px rgb(42 31 28 / 0.4); }\n.hero-copy p { margin-block: var(--s-4) var(--s-6); font-size: var(--t-base);\n               opacity: 0.92; text-wrap: balance; }\n\n.btn { display: inline-block; background: var(--c-surface-deep); color: var(--c-ink);\n       padding: var(--s-4) var(--s-8); border: 0; cursor: pointer;\n       font-size: var(--t-xs); font-weight: var(--w-medium);\n       text-transform: uppercase; letter-spacing: var(--track-wide); }\n.btn:hover { background: var(--c-surface); }\n.btn-sm { padding: var(--s-3) var(--s-5); background: var(--c-accent); color: #fff; }\n.btn-sm:hover { background: var(--c-accent-hover); }\n\n.arrow { position: absolute; inset-block-start: 50%; transform: translateY(-50%);\n         width: 38px; height: 38px; border-radius: 50%; border: 0; cursor: pointer;\n         background: rgb(255 255 255 / 0.75); color: var(--c-ink); font-size: 22px;\n         line-height: 1; display: grid; place-items: center; }\n.arrow:hover { background: #fff; }\n.prev { inset-inline-start: var(--s-4); }\n.next { inset-inline-end: var(--s-4); }\n\n.dots { position: absolute; inset-block-end: var(--s-4); inset-inline: 0;\n        display: flex; justify-content: center; gap: var(--s-2); }\n.dots button { width: 7px; height: 7px; border-radius: 50%; border: 0; padding: 0;\n               background: rgb(255 255 255 / 0.5); cursor: pointer; }\n.dots .on { background: var(--c-accent); }\n\n.check { margin-top: var(--s-6); }\n.check-form { display: flex; align-items: center; gap: var(--s-3); flex-wrap: wrap;\n              background: var(--c-surface); border: 1px solid var(--c-border);\n              border-radius: var(--radius); padding: var(--s-4); }\n.check-form label { font-size: var(--t-sm); font-weight: var(--w-medium); }\n.check-form input { width: 8rem; padding: var(--s-2) var(--s-3); font-size: var(--t-base);\n                    border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.check-note { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.section { margin-top: var(--s-12); }\n.section-head { display: flex; align-items: flex-end; justify-content: space-between;\n                gap: var(--s-4); margin-bottom: var(--s-5); }\n.section-head h2 { font-family: var(--f-display); font-size: var(--t-2xl);\n                   font-weight: var(--w-regular); }\n.sub { font-size: var(--t-sm); color: var(--c-ink-soft); margin-top: var(--s-1); }\n.view-all { font-size: var(--t-sm); font-weight: var(--w-medium);\n            border-bottom: 1px solid currentColor; padding-bottom: 1px; white-space: nowrap; }\n\n/* Title beside the rail, not above it. On a wide screen the heading becomes\n   a fixed anchor while the merchandise scrolls past it, which is what gives\n   this pattern its editorial feel; below 900px it stacks. */\n.finds { margin-top: var(--s-12); background: var(--c-surface-warm);\n         padding: var(--s-10) var(--s-6); display: grid; gap: var(--s-8); }\n@media (min-width: 900px) {\n  .finds { grid-template-columns: 220px 1fr; align-items: center;\n           padding-inline: var(--s-10); }\n}\n.finds-title h2 { font-family: var(--f-display); font-size: var(--t-3xl);\n                  font-weight: var(--w-regular); line-height: 1.05; color: var(--c-ink); }\n.finds-title p { margin-top: var(--s-3); font-size: var(--t-sm); color: var(--c-ink-soft); }\n\n.cats { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(190px, 1fr);\n        gap: var(--s-4); overflow-x: auto; scroll-snap-type: x mandatory;\n        padding-bottom: var(--s-2); }\n.cats > li { scroll-snap-align: start; }\n.cats a { position: relative; display: block; }\n.cats img { aspect-ratio: 3 / 4; object-fit: cover; width: 100%; height: auto; }\n/* Caption sits on the image with a scrim: a label below the tile competes\n   with the product cards further down and flattens the page hierarchy. */\n.cats span { position: absolute; inset-inline-start: var(--s-4);\n             inset-block-end: var(--s-4); color: #fff; font-family: var(--f-display);\n             font-size: var(--t-lg); text-shadow: 0 1px 12px rgb(42 31 28 / 0.6); }\n.cats a::after { content: \"\"; position: absolute; inset: 0;\n                 background: linear-gradient(to top, rgb(42 31 28 / 0.55), transparent 45%); }\n\n.rail { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(180px, 1fr);\n        gap: var(--s-4); overflow-x: auto; scroll-snap-type: x mandatory;\n        padding-bottom: var(--s-2); scrollbar-width: thin; }\n.rail > li { scroll-snap-align: start; }\n@media (min-width: 900px) {\n  .rail { grid-auto-columns: minmax(220px, 1fr); }\n}\n\n.trust { margin-top: var(--s-12); }\n.trust ul { display: grid; gap: var(--s-4);\n            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }\n.trust li { display: grid; gap: 2px; padding: var(--s-4); background: var(--c-surface);\n            border: 1px solid var(--c-border); border-radius: var(--radius); }\n.trust strong { font-size: var(--t-sm); font-weight: var(--w-semibold); }\n.trust span { font-size: var(--t-xs); color: var(--c-ink-soft); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(HomePageComponent, { className: "HomePageComponent", filePath: "src/app/features/home/home.page.ts", lineNumber: 26 }); })();
