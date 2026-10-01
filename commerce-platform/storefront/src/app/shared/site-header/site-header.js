import { Component, ChangeDetectionStrategy, inject, signal, afterNextRender } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { NavigationStore } from '../../core/navigation.store';
import { AuthStore } from '../../features/user/auth.store';
import { CartStore } from '../../features/cart/cart.store';
import { MegaMenuComponent } from './mega-menu/mega-menu';
import { SearchBoxComponent } from '../search-box/search-box';
import { MarketSelectorComponent } from '../market-selector/market-selector';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.code;
function SiteHeaderComponent_Conditional_28_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li")(1, "a", 3);
    i0.ɵɵtext(2);
    i0.ɵɵelementStart(3, "span", 24);
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const market_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r1.rootOf(market_r1.urlPrefix), i0.ɵɵsanitizeUrl);
    i0.ɵɵattribute("aria-current", market_r1.code === ctx_r1.context.market().code ? "true" : null);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", market_r1.name, " ");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(market_r1.currency);
} }
function SiteHeaderComponent_Conditional_28_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 11);
    i0.ɵɵrepeaterCreate(1, SiteHeaderComponent_Conditional_28_For_2_Template, 5, 4, "li", null, _forTrack0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.context.markets());
} }
function SiteHeaderComponent_Conditional_38_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "ul", 26)(1, "li")(2, "a", 3);
    i0.ɵɵtext(3, "Profile");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(4, "li")(5, "a", 3);
    i0.ɵɵtext(6, "Orders");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(7, "li")(8, "button", 27);
    i0.ɵɵlistener("click", function SiteHeaderComponent_Conditional_38_Conditional_6_Template_button_click_8_listener() { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.signOut()); });
    i0.ɵɵtext(9, "Log Out");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("href", ctx_r1.marketPath("account"), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.marketPath("account") + "#orders", i0.ɵɵsanitizeUrl);
} }
function SiteHeaderComponent_Conditional_38_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 18)(1, "button", 25);
    i0.ɵɵlistener("click", function SiteHeaderComponent_Conditional_38_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.accountMenuOpen.set(!ctx_r1.accountMenuOpen())); });
    i0.ɵɵelementStart(2, "span", 19);
    i0.ɵɵtext(3, "\u25CC");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "span", 20);
    i0.ɵɵtext(5, "Account");
    i0.ɵɵelementEnd()();
    i0.ɵɵconditionalCreate(6, SiteHeaderComponent_Conditional_38_Conditional_6_Template, 10, 2, "ul", 26);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵattribute("aria-expanded", ctx_r1.accountMenuOpen());
    i0.ɵɵadvance(5);
    i0.ɵɵconditional(ctx_r1.accountMenuOpen() ? 6 : -1);
} }
function SiteHeaderComponent_Conditional_39_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "a", 3)(1, "span", 19);
    i0.ɵɵtext(2, "\u25CC");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "span", 20);
    i0.ɵɵtext(4, "Sign in");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵproperty("href", ctx_r1.accountHref(), i0.ɵɵsanitizeUrl);
} }
function SiteHeaderComponent_Conditional_48_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 22);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r1.cart.itemCount());
} }
/**
 * The site header.
 *
 * <p>Three bands, which is the established pattern for this category: a
 * promotional strip, a brand row carrying identity plus the utilities customers
 * reach for, and a dedicated navigation row. Splitting navigation onto its own
 * line is what lets a nine-item taxonomy breathe — collapsing it into the brand
 * row is where these headers usually go wrong.
 *
 * <p>Search sits in the centre of the brand row rather than behind an icon.
 * Ethnic-wear shoppers arrive knowing the garment word they want — kurta, saree,
 * lehenga — and hiding the field costs a tap on the most common entry path.
 */
export class SiteHeaderComponent {
    context = inject(StoreContextService);
    navigation = inject(NavigationStore);
    auth = inject(AuthStore);
    cart = inject(CartStore);
    marketsOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "marketsOpen" }] : /* istanbul ignore next */ []));
    accountMenuOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "accountMenuOpen" }] : /* istanbul ignore next */ []));
    /** Signed out, the account icon goes to sign-in rather than to a guarded page. */
    accountHref() {
        return this.marketPath(this.auth.isSignedIn() ? 'account' : 'sign-in');
    }
    /** The root of another storefront, for the switcher — not a link inside this one. */
    rootOf(urlPrefix) {
        return this.context.rootOf(urlPrefix);
    }
    marketPath(path) {
        return this.context.path(path);
    }
    signOut() {
        this.auth.signOut();
        location.href = this.context.path();
    }
    constructor() {
        // Browser-only, via afterNextRender. On the server there is no catalogue API
        // to call, and an in-flight request keeps the renderer waiting for stability
        // — which failed prerendering outright rather than degrading. The fallback
        // tree is what SSR emits; the browser upgrades it after paint.
        afterNextRender(() => {
            void this.navigation.load();
            void this.cart.restore();
        });
    }
    static ɵfac = function SiteHeaderComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SiteHeaderComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SiteHeaderComponent, selectors: [["app-site-header"]], decls: 52, vars: 15, consts: [[1, "utilitybar"], [1, "container", "utility-inner"], [1, "promo"], [3, "href"], ["aria-label", "Customer services", 1, "utility-links"], ["href", "#"], [1, "market", 3, "hidden"], ["type", "button", 1, "market-toggle", 3, "click"], ["aria-hidden", "true", 1, "globe"], ["aria-hidden", "true", 1, "caret"], [1, "visually-hidden"], [1, "market-menu"], [1, "brandbar"], [1, "container", "brandbar-inner"], [1, "logo", 3, "href"], [1, "wordmark"], [1, "tagline"], ["aria-label", "Account and cart", 1, "utils"], [1, "account"], ["aria-hidden", "true", 1, "ico"], [1, "label"], [1, "cart", 3, "href"], [1, "count"], [3, "tree"], [1, "ccy"], ["type", "button", 1, "account-toggle", 3, "click"], [1, "account-menu"], ["type", "button", 3, "click"]], template: function SiteHeaderComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelementStart(0, "div", 0)(1, "div", 1)(2, "p", 2);
            i0.ɵɵtext(3, " Discover ");
            i0.ɵɵelementStart(4, "strong");
            i0.ɵɵtext(5, "Svarnim");
            i0.ɵɵelementEnd();
            i0.ɵɵtext(6, " \u2014 a festive collection crafted for every celebration. ");
            i0.ɵɵelementStart(7, "a", 3);
            i0.ɵɵtext(8, "Shop now");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(9, "nav", 4)(10, "a", 3);
            i0.ɵɵtext(11, "Store Locator");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(12, "a", 3);
            i0.ɵɵtext(13, "Track Order");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(14, "a", 5);
            i0.ɵɵtext(15, "Gift Card");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(16, "a", 5);
            i0.ɵɵtext(17, "Bulk Orders");
            i0.ɵɵelementEnd();
            i0.ɵɵelement(18, "app-market-selector");
            i0.ɵɵelementStart(19, "div", 6)(20, "button", 7);
            i0.ɵɵlistener("click", function SiteHeaderComponent_Template_button_click_20_listener() { return ctx.marketsOpen.set(!ctx.marketsOpen()); });
            i0.ɵɵelementStart(21, "span", 8);
            i0.ɵɵtext(22, "\u2295");
            i0.ɵɵelementEnd();
            i0.ɵɵtext(23);
            i0.ɵɵelementStart(24, "span", 9);
            i0.ɵɵtext(25, "\u25BE");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(26, "span", 10);
            i0.ɵɵtext(27, "Change store");
            i0.ɵɵelementEnd()();
            i0.ɵɵconditionalCreate(28, SiteHeaderComponent_Conditional_28_Template, 3, 0, "ul", 11);
            i0.ɵɵelementEnd()()()();
            i0.ɵɵelementStart(29, "div", 12)(30, "div", 13)(31, "a", 14)(32, "span", 15);
            i0.ɵɵtext(33, "Kal\u0101");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(34, "span", 16);
            i0.ɵɵtext(35, "Handmade in India");
            i0.ɵɵelementEnd()();
            i0.ɵɵelement(36, "app-search-box");
            i0.ɵɵelementStart(37, "nav", 17);
            i0.ɵɵconditionalCreate(38, SiteHeaderComponent_Conditional_38_Template, 7, 2, "div", 18)(39, SiteHeaderComponent_Conditional_39_Template, 5, 1, "a", 3);
            i0.ɵɵelementStart(40, "a", 3)(41, "span", 19);
            i0.ɵɵtext(42, "\u2661");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(43, "span", 20);
            i0.ɵɵtext(44, "Wishlist");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(45, "a", 21)(46, "span", 19);
            i0.ɵɵtext(47, "\u26C9 ");
            i0.ɵɵconditionalCreate(48, SiteHeaderComponent_Conditional_48_Template, 2, 1, "span", 22);
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(49, "span", 20);
            i0.ɵɵtext(50, "Bag");
            i0.ɵɵelementEnd()()()()();
            i0.ɵɵelement(51, "app-mega-menu", 23);
        } if (rf & 2) {
            i0.ɵɵadvance(7);
            i0.ɵɵproperty("href", ctx.context.path("c", "festive"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(3);
            i0.ɵɵproperty("href", ctx.marketPath("stores"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("href", ctx.marketPath("account"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(7);
            i0.ɵɵproperty("hidden", ctx.context.markets().length < 2);
            i0.ɵɵadvance();
            i0.ɵɵattribute("aria-expanded", ctx.marketsOpen());
            i0.ɵɵadvance(3);
            i0.ɵɵtextInterpolate2(" ", ctx.context.market().name, " \u00B7 ", ctx.context.market().currency, " ");
            i0.ɵɵadvance(5);
            i0.ɵɵconditional(ctx.marketsOpen() ? 28 : -1);
            i0.ɵɵadvance(3);
            i0.ɵɵproperty("href", ctx.context.path(), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(7);
            i0.ɵɵconditional(ctx.auth.isSignedIn() ? 38 : 39);
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("href", ctx.marketPath("wishlist"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(5);
            i0.ɵɵproperty("href", ctx.marketPath("cart"), i0.ɵɵsanitizeUrl);
            i0.ɵɵattribute("aria-label", "Bag, " + ctx.cart.itemCount() + " item(s)");
            i0.ɵɵadvance(3);
            i0.ɵɵconditional(ctx.cart.itemCount() ? 48 : -1);
            i0.ɵɵadvance(3);
            i0.ɵɵproperty("tree", ctx.navigation.tree());
        } }, dependencies: [MegaMenuComponent, SearchBoxComponent, MarketSelectorComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   utility[_ngcontent-%COMP%]   band\n\n\n\n.utilitybar[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); border-bottom: 1px solid var(--%NS%c-border);\n              font-size: var(--%NS%t-xs); }\n.utility-inner[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n                 gap: var(--%NS%s-6); min-height: 34px; }\n.promo[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); }\n.promo[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); color: var(--%NS%c-ink); }\n.promo[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 2px; }\n\n.utility-links[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-5); white-space: nowrap; }\n.utility-links[_ngcontent-%COMP%]    > a[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); }\n.utility-links[_ngcontent-%COMP%]    > a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n@media (max-width: 900px) {\n  .promo[_ngcontent-%COMP%] { display: none; }\n  .utility-inner[_ngcontent-%COMP%] { justify-content: center; }\n  .utility-links[_ngcontent-%COMP%] { gap: var(--%NS%s-4); overflow-x: auto; scrollbar-width: none; }\n}\n\n.market[_ngcontent-%COMP%] { position: relative; }\n.market-toggle[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); background: none;\n                 border: 0; cursor: pointer; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft);\n                 font-family: inherit; }\n.market-toggle[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.globe[_ngcontent-%COMP%] { color: var(--%NS%c-accent); font-size: var(--%NS%t-sm); }\n.caret[_ngcontent-%COMP%] { font-size: 9px; }\n.market-menu[_ngcontent-%COMP%] { position: absolute; inset-inline-end: 0; margin-top: var(--%NS%s-2); z-index: 30;\n               background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n               box-shadow: var(--%NS%shadow); min-width: 190px; }\n.market-menu[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { display: flex; justify-content: space-between; gap: var(--%NS%s-4);\n                 padding: var(--%NS%s-3) var(--%NS%s-4); font-size: var(--%NS%t-sm); }\n.market-menu[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-warm); }\n.market-menu[_ngcontent-%COMP%]   [aria-current][_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); color: var(--%NS%c-accent); }\n.ccy[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   ---------------------------------------------------------------[_ngcontent-%COMP%]   brand[_ngcontent-%COMP%]   band\n.brandbar[_ngcontent-%COMP%] { background: var(--%NS%c-surface); }\n.brandbar-inner[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-8);\n                  min-height: 84px; }\n\n.logo[_ngcontent-%COMP%] { display: grid; justify-items: center; gap: 1px; flex: none; }\n.wordmark[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: 2rem; font-weight: var(--%NS%w-semibold);\n            color: var(--%NS%c-accent); line-height: 1; letter-spacing: -0.01em; }\n.tagline[_ngcontent-%COMP%] { font-size: 8.5px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n           color: var(--%NS%c-ink-muted); }\n\n\n@media (max-width: 860px) { app-search-box[_ngcontent-%COMP%] { display: none; } }\n\n.utils[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-6); flex: none; }\n.utils[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { display: grid; justify-items: center; gap: 2px; color: var(--%NS%c-ink); }\n.utils[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.ico[_ngcontent-%COMP%] { position: relative; font-size: var(--%NS%t-lg); line-height: 1; color: var(--%NS%c-accent); }\n.label[_ngcontent-%COMP%] { font-size: 10px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n         color: var(--%NS%c-ink-soft); }\n.utils[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover   .label[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }\n.count[_ngcontent-%COMP%] { position: absolute; top: -6px; right: -10px; background: var(--%NS%c-accent); color: #fff;\n         font-size: 10px; min-width: 16px; height: 16px; border-radius: var(--%NS%radius-pill);\n         display: grid; place-items: center; padding-inline: 4px;\n         font-family: var(--%NS%f-sans); }\n@media (max-width: 520px) { .label[_ngcontent-%COMP%] { display: none; } .utils[_ngcontent-%COMP%] { gap: var(--%NS%s-5); } }\n\n.account[_ngcontent-%COMP%] { position: relative; }\n.account-toggle[_ngcontent-%COMP%] { display: grid; justify-items: center; gap: 2px; background: none; border: 0;\n                   cursor: pointer; font-family: inherit; color: var(--%NS%c-ink); }\n.account-toggle[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.account-toggle[_ngcontent-%COMP%]:hover   .label[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }\n.account-menu[_ngcontent-%COMP%] { position: absolute; inset-inline-end: 0; margin-top: var(--%NS%s-3); z-index: 30;\n                background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n                box-shadow: var(--%NS%shadow); min-width: 160px; list-style: none;\n                padding: var(--%NS%s-2) 0; }\n.account-menu[_ngcontent-%COMP%]::before { content: ''; position: absolute; top: -6px; inset-inline-end: 14px;\n                         width: 10px; height: 10px; background: var(--%NS%c-surface);\n                         border-inline-start: 1px solid var(--%NS%c-border);\n                         border-block-start: 1px solid var(--%NS%c-border); transform: rotate(45deg); }\n.account-menu[_ngcontent-%COMP%]   a[_ngcontent-%COMP%], .account-menu[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] {\n  display: block; width: 100%; text-align: start; padding: var(--%NS%s-2) var(--%NS%s-4);\n  font-size: var(--%NS%t-sm); color: var(--%NS%c-ink); background: none; border: 0; cursor: pointer;\n  font-family: inherit;\n}\n.account-menu[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover, .account-menu[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-warm);\n                                                     color: var(--%NS%c-accent); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SiteHeaderComponent, [{
        type: Component,
        args: [{ selector: 'app-site-header', changeDetection: ChangeDetectionStrategy.OnPush, imports: [MegaMenuComponent, SearchBoxComponent, MarketSelectorComponent], template: "<!-- Band one: service links and the market, not marketing alone. These are the\n     errands a returning customer arrives to run \u2014 tracking a parcel, finding a\n     shop \u2014 and they belong above the brand rather than hidden behind glyphs. -->\n<div class=\"utilitybar\">\n  <div class=\"container utility-inner\">\n    <p class=\"promo\">\n      Discover <strong>Svarnim</strong> \u2014 a festive collection crafted for every celebration.\n      <a [href]=\"context.path('c', 'festive')\">Shop now</a>\n    </p>\n\n    <nav class=\"utility-links\" aria-label=\"Customer services\">\n      <a [href]=\"marketPath('stores')\">Store Locator</a>\n      <a [href]=\"marketPath('account')\">Track Order</a>\n      <a href=\"#\">Gift Card</a>\n      <a href=\"#\">Bulk Orders</a>\n\n      <!-- Where the shopper is buying from, as opposed to which brand's site\n           they are on. The site switcher below changes storefront; this changes\n           what it costs, and the two are deliberately not one control. -->\n      <app-market-selector />\n\n      <!-- Hidden on a single-store deployment: a switcher with one option is a\n           control that cannot do anything. -->\n      <div class=\"market\" [hidden]=\"context.markets().length < 2\">\n        <button type=\"button\" class=\"market-toggle\"\n                [attr.aria-expanded]=\"marketsOpen()\"\n                (click)=\"marketsOpen.set(!marketsOpen())\">\n          <span class=\"globe\" aria-hidden=\"true\">\u2295</span>\n          {{ context.market().name }} \u00B7 {{ context.market().currency }}\n          <span class=\"caret\" aria-hidden=\"true\">\u25BE</span>\n          <span class=\"visually-hidden\">Change store</span>\n        </button>\n        @if (marketsOpen()) {\n          <ul class=\"market-menu\">\n            @for (market of context.markets(); track market.code) {\n              <li>\n                <a [href]=\"rootOf(market.urlPrefix)\"\n                   [attr.aria-current]=\"market.code === context.market().code ? 'true' : null\">\n                  {{ market.name }} <span class=\"ccy\">{{ market.currency }}</span>\n                </a>\n              </li>\n            }\n          </ul>\n        }\n      </div>\n    </nav>\n  </div>\n</div>\n\n<!-- Band two: identity, search, and the three things a shopper acts on. -->\n<div class=\"brandbar\">\n  <div class=\"container brandbar-inner\">\n    <a class=\"logo\" [href]=\"context.path()\">\n      <span class=\"wordmark\">Kal\u0101</span>\n      <span class=\"tagline\">Handmade in India</span>\n    </a>\n\n    <app-search-box />\n\n    <nav class=\"utils\" aria-label=\"Account and cart\">\n      <!-- Labelled, not glyph-only: a lone outline shape is a guess, and the\n           label is what makes the target reliable on a phone. -->\n      @if (auth.isSignedIn()) {\n        <div class=\"account\">\n          <button type=\"button\" class=\"account-toggle\" [attr.aria-expanded]=\"accountMenuOpen()\"\n                  (click)=\"accountMenuOpen.set(!accountMenuOpen())\">\n            <span class=\"ico\" aria-hidden=\"true\">\u25CC</span>\n            <span class=\"label\">Account</span>\n          </button>\n          @if (accountMenuOpen()) {\n            <ul class=\"account-menu\">\n              <li><a [href]=\"marketPath('account')\">Profile</a></li>\n              <li><a [href]=\"marketPath('account') + '#orders'\">Orders</a></li>\n              <li><button type=\"button\" (click)=\"signOut()\">Log Out</button></li>\n            </ul>\n          }\n        </div>\n      } @else {\n        <a [href]=\"accountHref()\">\n          <span class=\"ico\" aria-hidden=\"true\">\u25CC</span>\n          <span class=\"label\">Sign in</span>\n        </a>\n      }\n      <a [href]=\"marketPath('wishlist')\">\n        <span class=\"ico\" aria-hidden=\"true\">\u2661</span>\n        <span class=\"label\">Wishlist</span>\n      </a>\n      <a class=\"cart\" [href]=\"marketPath('cart')\"\n         [attr.aria-label]=\"'Bag, ' + cart.itemCount() + ' item(s)'\">\n        <span class=\"ico\" aria-hidden=\"true\">\u26C9\n          @if (cart.itemCount()) { <span class=\"count\">{{ cart.itemCount() }}</span> }\n        </span>\n        <span class=\"label\">Bag</span>\n      </a>\n    </nav>\n  </div>\n</div>\n\n<app-mega-menu [tree]=\"navigation.tree()\" />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n// ------------------------------------------------------------- utility band\n/* Quiet by design. It carries errands, not merchandising, so it sits back from\n   the brand row instead of competing with it \u2014 a full-width accent strip here\n   is what makes a storefront read as a promotion rather than a shop. */\n.utilitybar { background: var(--c-surface-sunk); border-bottom: 1px solid var(--c-border);\n              font-size: var(--t-xs); }\n.utility-inner { display: flex; align-items: center; justify-content: space-between;\n                 gap: var(--s-6); min-height: 34px; }\n.promo { color: var(--c-ink-soft); }\n.promo strong { font-weight: var(--w-semibold); color: var(--c-ink); }\n.promo a { color: var(--c-accent); text-decoration: underline; text-underline-offset: 2px; }\n\n.utility-links { display: flex; align-items: center; gap: var(--s-5); white-space: nowrap; }\n.utility-links > a { color: var(--c-ink-soft); }\n.utility-links > a:hover { color: var(--c-accent); }\n\n@media (max-width: 900px) {\n  .promo { display: none; }\n  .utility-inner { justify-content: center; }\n  .utility-links { gap: var(--s-4); overflow-x: auto; scrollbar-width: none; }\n}\n\n.market { position: relative; }\n.market-toggle { display: flex; align-items: center; gap: var(--s-2); background: none;\n                 border: 0; cursor: pointer; font-size: var(--t-xs); color: var(--c-ink-soft);\n                 font-family: inherit; }\n.market-toggle:hover { color: var(--c-accent); }\n.globe { color: var(--c-accent); font-size: var(--t-sm); }\n.caret { font-size: 9px; }\n.market-menu { position: absolute; inset-inline-end: 0; margin-top: var(--s-2); z-index: 30;\n               background: var(--c-surface); border: 1px solid var(--c-border);\n               box-shadow: var(--shadow); min-width: 190px; }\n.market-menu a { display: flex; justify-content: space-between; gap: var(--s-4);\n                 padding: var(--s-3) var(--s-4); font-size: var(--t-sm); }\n.market-menu a:hover { background: var(--c-surface-warm); }\n.market-menu [aria-current] { font-weight: var(--w-semibold); color: var(--c-accent); }\n.ccy { color: var(--c-ink-muted); }\n\n// --------------------------------------------------------------- brand band\n.brandbar { background: var(--c-surface); }\n.brandbar-inner { display: flex; align-items: center; gap: var(--s-8);\n                  min-height: 84px; }\n\n.logo { display: grid; justify-items: center; gap: 1px; flex: none; }\n.wordmark { font-family: var(--f-display); font-size: 2rem; font-weight: var(--w-semibold);\n            color: var(--c-accent); line-height: 1; letter-spacing: -0.01em; }\n.tagline { font-size: 8.5px; text-transform: uppercase; letter-spacing: var(--track-wide);\n           color: var(--c-ink-muted); }\n\n/* The field itself lives in app-search-box, which owns its dropdown too. */\n@media (max-width: 860px) { app-search-box { display: none; } }\n\n.utils { display: flex; align-items: center; gap: var(--s-6); flex: none; }\n.utils a { display: grid; justify-items: center; gap: 2px; color: var(--c-ink); }\n.utils a:hover { color: var(--c-accent); }\n.ico { position: relative; font-size: var(--t-lg); line-height: 1; color: var(--c-accent); }\n.label { font-size: 10px; text-transform: uppercase; letter-spacing: var(--track-wide);\n         color: var(--c-ink-soft); }\n.utils a:hover .label { color: var(--c-accent); }\n.count { position: absolute; top: -6px; right: -10px; background: var(--c-accent); color: #fff;\n         font-size: 10px; min-width: 16px; height: 16px; border-radius: var(--radius-pill);\n         display: grid; place-items: center; padding-inline: 4px;\n         font-family: var(--f-sans); }\n@media (max-width: 520px) { .label { display: none; } .utils { gap: var(--s-5); } }\n\n.account { position: relative; }\n.account-toggle { display: grid; justify-items: center; gap: 2px; background: none; border: 0;\n                   cursor: pointer; font-family: inherit; color: var(--c-ink); }\n.account-toggle:hover { color: var(--c-accent); }\n.account-toggle:hover .label { color: var(--c-accent); }\n.account-menu { position: absolute; inset-inline-end: 0; margin-top: var(--s-3); z-index: 30;\n                background: var(--c-surface); border: 1px solid var(--c-border);\n                box-shadow: var(--shadow); min-width: 160px; list-style: none;\n                padding: var(--s-2) 0; }\n.account-menu::before { content: ''; position: absolute; top: -6px; inset-inline-end: 14px;\n                         width: 10px; height: 10px; background: var(--c-surface);\n                         border-inline-start: 1px solid var(--c-border);\n                         border-block-start: 1px solid var(--c-border); transform: rotate(45deg); }\n.account-menu a, .account-menu button {\n  display: block; width: 100%; text-align: start; padding: var(--s-2) var(--s-4);\n  font-size: var(--t-sm); color: var(--c-ink); background: none; border: 0; cursor: pointer;\n  font-family: inherit;\n}\n.account-menu a:hover, .account-menu button:hover { background: var(--c-surface-warm);\n                                                     color: var(--c-accent); }\n"] }]
    }], () => [], null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SiteHeaderComponent, { className: "SiteHeaderComponent", filePath: "src/app/shared/site-header/site-header.ts", lineNumber: 30 }); })();
