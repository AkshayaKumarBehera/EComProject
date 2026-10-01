import { Component, ChangeDetectionStrategy, inject, signal, computed, input, effect, viewChild, PLATFORM_ID, DestroyRef } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { CatalogApi } from '../../core/catalog.api';
import { StoreContextService } from '../../core/store-context';
import { buildFilterSections, DISCOUNT_PRESETS } from '../../core/facet-order';
import { WishlistStore } from '../wishlist/wishlist.store';
import { AuthStore } from '../user/auth.store';
import * as i0 from "@angular/core";
const _c0 = ["sentinel"];
const _forTrack0 = ($index, $item) => $item.code;
const _forTrack1 = ($index, $item) => $item.kind === "facet" ? $item.facet.code : $item.kind;
function CategoryPageComponent_Conditional_2_For_6_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 11);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const crumb_r1 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(crumb_r1.name);
} }
function CategoryPageComponent_Conditional_2_For_6_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "a", 10);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const crumb_r1 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵproperty("href", ctx_r1.categoryHref(crumb_r1), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(crumb_r1.name);
} }
function CategoryPageComponent_Conditional_2_For_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li");
    i0.ɵɵconditionalCreate(1, CategoryPageComponent_Conditional_2_For_6_Conditional_1_Template, 2, 1, "span", 11)(2, CategoryPageComponent_Conditional_2_For_6_Conditional_2_Template, 2, 2, "a", 10);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ɵ$index_15_r3 = ctx.$index;
    const ɵ$count_15_r4 = ctx.$count;
    i0.ɵɵadvance();
    i0.ɵɵconditional(ɵ$index_15_r3 === ɵ$count_15_r4 - 1 ? 1 : 2);
} }
function CategoryPageComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "nav", 4)(1, "ol")(2, "li")(3, "a", 10);
    i0.ɵɵtext(4, "Home");
    i0.ɵɵelementEnd()();
    i0.ɵɵrepeaterCreate(5, CategoryPageComponent_Conditional_2_For_6_Template, 3, 1, "li", null, _forTrack0);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.context.path(), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(ctx_r1.breadcrumb());
} }
function CategoryPageComponent_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2("", ctx_r1.total(), " ", ctx_r1.total() === 1 ? "product" : "products");
} }
function CategoryPageComponent_Conditional_7_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li")(1, "a", 10);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const child_r5 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r1.categoryHref(child_r5), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(child_r5.name);
} }
function CategoryPageComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 7);
    i0.ɵɵrepeaterCreate(1, CategoryPageComponent_Conditional_7_For_2_Template, 3, 2, "li", null, _forTrack0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.subcategories());
} }
function CategoryPageComponent_Conditional_8_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "li", 12);
} }
function CategoryPageComponent_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 8);
    i0.ɵɵrepeaterCreate(1, CategoryPageComponent_Conditional_8_For_2_Template, 1, 0, "li", 12, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.skeletons);
} }
function CategoryPageComponent_Conditional_9_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    const _r7 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 29);
    i0.ɵɵlistener("click", function CategoryPageComponent_Conditional_9_Conditional_5_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r7); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.clearFilters()); });
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" Clear ", ctx_r1.activeFilterCount(), " ");
} }
function CategoryPageComponent_Conditional_9_For_7_Case_0_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r8 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 32)(1, "input", 33);
    i0.ɵɵlistener("change", function CategoryPageComponent_Conditional_9_For_7_Case_0_For_5_Template_input_change_1_listener() { const value_r9 = i0.ɵɵrestoreView(_r8).$implicit; const section_r10 = i0.ɵɵnextContext(2).$implicit; const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.toggleFacet(section_r10.facet.code, value_r9.code)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 34);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "span", 35);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const value_r9 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵproperty("checked", value_r9.selected);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(value_r9.label);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(value_r9.count);
} }
function CategoryPageComponent_Conditional_9_For_7_Case_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "details", 30)(1, "summary");
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 31);
    i0.ɵɵrepeaterCreate(4, CategoryPageComponent_Conditional_9_For_7_Case_0_For_5_Template, 6, 3, "label", 32, _forTrack0);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const section_r10 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(section_r10.facet.name);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(section_r10.facet.values);
} }
function CategoryPageComponent_Conditional_9_For_7_Case_1_Template(rf, ctx) { if (rf & 1) {
    const _r11 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "details", 30)(1, "summary");
    i0.ɵɵtext(2, "Price");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 36)(4, "div", 37)(5, "label", 38);
    i0.ɵɵtext(6, "Minimum price");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(7, "input", 39, 0);
    i0.ɵɵelementStart(9, "span", 40);
    i0.ɵɵtext(10, "\u2013");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(11, "label", 41);
    i0.ɵɵtext(12, "Maximum price");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(13, "input", 42, 1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(15, "button", 43);
    i0.ɵɵlistener("click", function CategoryPageComponent_Conditional_9_For_7_Case_1_Template_button_click_15_listener() { i0.ɵɵrestoreView(_r11); const priceMinInput_r12 = i0.ɵɵreference(8); const priceMaxInput_r13 = i0.ɵɵreference(14); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.applyPrice(priceMinInput_r12, priceMaxInput_r13)); });
    i0.ɵɵtext(16, "Apply");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(7);
    i0.ɵɵproperty("value", ctx_r1.priceMin() ?? "");
    i0.ɵɵadvance(6);
    i0.ɵɵproperty("value", ctx_r1.priceMax() ?? "");
} }
function CategoryPageComponent_Conditional_9_For_7_Case_2_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r14 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 32)(1, "input", 44);
    i0.ɵɵlistener("change", function CategoryPageComponent_Conditional_9_For_7_Case_2_For_5_Template_input_change_1_listener() { const preset_r15 = i0.ɵɵrestoreView(_r14).$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.setDiscount(preset_r15)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 34);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const preset_r15 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵproperty("checked", ctx_r1.minDiscountPercent() === preset_r15);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", preset_r15, "% and above");
} }
function CategoryPageComponent_Conditional_9_For_7_Case_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "details", 30)(1, "summary");
    i0.ɵɵtext(2, "Discount");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 31);
    i0.ɵɵrepeaterCreate(4, CategoryPageComponent_Conditional_9_For_7_Case_2_For_5_Template, 4, 2, "label", 32, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(ctx_r1.discountPresets);
} }
function CategoryPageComponent_Conditional_9_For_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, CategoryPageComponent_Conditional_9_For_7_Case_0_Template, 6, 1, "details", 30)(1, CategoryPageComponent_Conditional_9_For_7_Case_1_Template, 17, 2, "details", 30)(2, CategoryPageComponent_Conditional_9_For_7_Case_2_Template, 6, 0, "details", 30);
} if (rf & 2) {
    let tmp_11_0;
    const section_r10 = ctx.$implicit;
    i0.ɵɵconditional((tmp_11_0 = section_r10.kind) === "facet" ? 0 : tmp_11_0 === "price" ? 1 : tmp_11_0 === "discount" ? 2 : -1);
} }
function CategoryPageComponent_Conditional_9_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2("", ctx_r1.total(), " ", ctx_r1.total() === 1 ? "product" : "products");
} }
function CategoryPageComponent_Conditional_9_Conditional_27_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r16 = i0.ɵɵgetCurrentView();
    i0.ɵɵtext(0, " Nothing matches those filters. ");
    i0.ɵɵelementStart(1, "button", 45);
    i0.ɵɵlistener("click", function CategoryPageComponent_Conditional_9_Conditional_27_Conditional_1_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r16); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.clearFilters()); });
    i0.ɵɵtext(2, "Clear them");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3, " to see everything in this category. ");
} }
function CategoryPageComponent_Conditional_9_Conditional_27_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0, " Nothing here yet. Try a different category. ");
} }
function CategoryPageComponent_Conditional_9_Conditional_27_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 28);
    i0.ɵɵconditionalCreate(1, CategoryPageComponent_Conditional_9_Conditional_27_Conditional_1_Template, 4, 0)(2, CategoryPageComponent_Conditional_9_Conditional_27_Conditional_2_Template, 1, 0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.activeFilterCount() > 0 ? 1 : 2);
} }
function CategoryPageComponent_Conditional_9_Conditional_28_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li");
    i0.ɵɵelement(1, "app-product-card", 47);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const product_r17 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵproperty("product", product_r17)("layout", ctx_r1.layout());
} }
function CategoryPageComponent_Conditional_9_Conditional_28_Conditional_3_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 49);
    i0.ɵɵtext(1, "Loading more\u2026");
    i0.ɵɵelementEnd();
} }
function CategoryPageComponent_Conditional_9_Conditional_28_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "div", 48, 2);
    i0.ɵɵconditionalCreate(2, CategoryPageComponent_Conditional_9_Conditional_28_Conditional_3_Conditional_2_Template, 2, 0, "p", 49);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.loadingMore() ? 2 : -1);
} }
function CategoryPageComponent_Conditional_9_Conditional_28_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 46);
    i0.ɵɵrepeaterCreate(1, CategoryPageComponent_Conditional_9_Conditional_28_For_2_Template, 2, 2, "li", null, _forTrack0);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(3, CategoryPageComponent_Conditional_9_Conditional_28_Conditional_3_Template, 3, 1);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵclassProp("list", ctx_r1.layout() === "list");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.products());
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.hasMore() ? 3 : -1);
} }
function CategoryPageComponent_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 9)(1, "aside", 13)(2, "div", 14)(3, "h2", 15);
    i0.ɵɵtext(4, "Filters");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, CategoryPageComponent_Conditional_9_Conditional_5_Template, 2, 1, "button", 16);
    i0.ɵɵelementEnd();
    i0.ɵɵrepeaterCreate(6, CategoryPageComponent_Conditional_9_For_7_Template, 3, 1, null, null, _forTrack1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(8, "div", 17)(9, "div", 18);
    i0.ɵɵconditionalCreate(10, CategoryPageComponent_Conditional_9_Conditional_10_Template, 2, 2, "p", 6);
    i0.ɵɵelementStart(11, "div", 19)(12, "button", 20);
    i0.ɵɵlistener("click", function CategoryPageComponent_Conditional_9_Template_button_click_12_listener() { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.setLayout("grid")); });
    i0.ɵɵtext(13, "\u25A6");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(14, "button", 21);
    i0.ɵɵlistener("click", function CategoryPageComponent_Conditional_9_Template_button_click_14_listener() { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.setLayout("list")); });
    i0.ɵɵtext(15, "\u2630");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(16, "label", 22);
    i0.ɵɵtext(17, "Sort");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(18, "select", 23);
    i0.ɵɵlistener("change", function CategoryPageComponent_Conditional_9_Template_select_change_18_listener($event) { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.changeSort($event)); });
    i0.ɵɵelementStart(19, "option", 24);
    i0.ɵɵtext(20, "Newest first");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(21, "option", 25);
    i0.ɵɵtext(22, "Price: low to high");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(23, "option", 26);
    i0.ɵɵtext(24, "Price: high to low");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(25, "option", 27);
    i0.ɵɵtext(26, "Name");
    i0.ɵɵelementEnd()()();
    i0.ɵɵconditionalCreate(27, CategoryPageComponent_Conditional_9_Conditional_27_Template, 3, 1, "p", 28)(28, CategoryPageComponent_Conditional_9_Conditional_28_Template, 4, 3);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵconditional(ctx_r1.activeFilterCount() > 0 ? 5 : -1);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.filterSections());
    i0.ɵɵadvance(4);
    i0.ɵɵconditional(ctx_r1.total() !== null ? 10 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵclassProp("on", ctx_r1.layout() === "grid");
    i0.ɵɵattribute("aria-pressed", ctx_r1.layout() === "grid");
    i0.ɵɵadvance(2);
    i0.ɵɵclassProp("on", ctx_r1.layout() === "list");
    i0.ɵɵattribute("aria-pressed", ctx_r1.layout() === "list");
    i0.ɵɵadvance(4);
    i0.ɵɵproperty("value", ctx_r1.sort());
    i0.ɵɵadvance(9);
    i0.ɵɵconditional(ctx_r1.products().length === 0 ? 27 : 28);
} }
/** How many products one fetch loads, whether the first screen or a scroll-triggered one. */
const PAGE_SIZE = 20;
/**
 * Category landing and product listing, in one page.
 *
 * <p>Deliberately one component rather than two. A department like "Women" is
 * mostly a set of subcategory tiles; a leaf like "Kurtas" is mostly a product
 * grid — but both show breadcrumbs, both show a heading, and most real
 * categories want a little of each. Splitting them would duplicate all of that
 * and force a routing decision on data the router does not have yet.
 */
export class CategoryPageComponent {
    /** Bound from the route, so a navigation re-runs the load without a manual subscription. */
    code = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "code" }] : /* istanbul ignore next */ []));
    context = inject(StoreContextService);
    api = inject(CatalogApi);
    wishlist = inject(WishlistStore);
    auth = inject(AuthStore);
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    category = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "category" }] : /* istanbul ignore next */ []));
    breadcrumb = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "breadcrumb" }] : /* istanbul ignore next */ []));
    products = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "products" }] : /* istanbul ignore next */ []));
    total = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "total" }] : /* istanbul ignore next */ []));
    sort = signal('newest', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "sort" }] : /* istanbul ignore next */ []));
    /** The first, replacing fetch — shows the skeleton grid. */
    loading = signal(true, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loading" }] : /* istanbul ignore next */ []));
    /** A scroll-triggered fetch appending more — shows a small inline spinner instead. */
    loadingMore = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loadingMore" }] : /* istanbul ignore next */ []));
    facets = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "facets" }] : /* istanbul ignore next */ []));
    /** How many pages of PAGE_SIZE have been loaded so far; the next scroll fetches this one. */
    nextPage = 0;
    /** More to fetch as long as fewer products are loaded than the result actually has. */
    hasMore = computed(() => this.products().length < (this.total() ?? 0), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "hasMore" }] : /* istanbul ignore next */ []));
    /** Grid by default; a shopper's choice of list view is not worth persisting
     *  across a fresh visit, so this starts fresh on every load rather than
     *  reading from storage. */
    layout = signal('grid', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "layout" }] : /* istanbul ignore next */ []));
    /** What the customer has ticked, by attribute code. */
    filters = signal({}, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "filters" }] : /* istanbul ignore next */ []));
    priceMin = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "priceMin" }] : /* istanbul ignore next */ []));
    priceMax = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "priceMax" }] : /* istanbul ignore next */ []));
    minDiscountPercent = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "minDiscountPercent" }] : /* istanbul ignore next */ []));
    discountPresets = DISCOUNT_PRESETS;
    subcategories = computed(() => this.category()?.children ?? [], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "subcategories" }] : /* istanbul ignore next */ []));
    skeletons = Array.from({ length: 8 }, (_, i) => i);
    filterSections = computed(() => buildFilterSections(this.facets()), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "filterSections" }] : /* istanbul ignore next */ []));
    /** Rendered only while there is more to load; an IntersectionObserver on it
     *  is what turns scrolling into the next fetch, with no button to click. */
    sentinel = viewChild('sentinel', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "sentinel" }] : /* istanbul ignore next */ []));
    observer = null;
    constructor() {
        effect(() => {
            const code = this.code();
            this.sort(); // re-run when the sort changes
            this.filters(); // and when a facet is ticked
            this.priceMin();
            this.priceMax();
            this.minDiscountPercent();
            void this.load(code, true);
        });
        // Drives the wishlist heart on every card; a signed-out shopper has
        // nothing to load, and the heart just stays unfilled for them.
        if (this.auth.isSignedIn())
            void this.wishlist.loadDefault();
        // Browser-only: there is no scrolling during a server render, and an
        // observer with nothing to disconnect from would hold the renderer open.
        if (this.isBrowser) {
            effect(() => {
                const el = this.sentinel()?.nativeElement;
                this.observer?.disconnect();
                this.observer = null;
                if (!el)
                    return;
                // A generous margin starts the fetch while the sentinel is still well
                // below the fold, so the next screen of products is usually already
                // there by the time scrolling reaches where they would have been.
                this.observer = new IntersectionObserver(entries => { if (entries[0]?.isIntersecting)
                    this.loadMore(); }, { rootMargin: '600px' });
                this.observer.observe(el);
            });
            inject(DestroyRef).onDestroy(() => this.observer?.disconnect());
        }
    }
    changeSort(event) {
        this.sort.set(event.target.value);
    }
    /**
     * Ticks or unticks one facet value.
     *
     * <p>Always returns to page 0: keeping the offset after narrowing the results
     * lands the customer past the end of a list that just got shorter, which reads
     * as "no products" for a filter that in fact matched several.
     */
    toggleFacet(attributeCode, valueCode) {
        const current = this.filters()[attributeCode] ?? [];
        const next = current.includes(valueCode)
            ? current.filter(v => v !== valueCode)
            : [...current, valueCode];
        const updated = { ...this.filters() };
        if (next.length)
            updated[attributeCode] = next;
        else
            delete updated[attributeCode];
        this.filters.set(updated);
    }
    clearFilters() {
        this.filters.set({});
        this.priceMin.set(null);
        this.priceMax.set(null);
        this.minDiscountPercent.set(null);
    }
    activeFilterCount = computed(() => Object.values(this.filters()).reduce((total, values) => total + values.length, 0)
        + (this.priceMin() != null || this.priceMax() != null ? 1 : 0)
        + (this.minDiscountPercent() != null ? 1 : 0), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeFilterCount" }] : /* istanbul ignore next */ []));
    applyPrice(minInput, maxInput) {
        const min = minInput.value.trim();
        const max = maxInput.value.trim();
        this.priceMin.set(min ? Number(min) : null);
        this.priceMax.set(max ? Number(max) : null);
    }
    setDiscount(percent) {
        // Picking the same band again clears it — a radio group with no way to
        // deselect traps a shopper who only meant to see what it looked like.
        this.minDiscountPercent.set(this.minDiscountPercent() === percent ? null : percent);
    }
    /** Fetches the next screen of products; the sentinel's observer is the only caller. */
    loadMore() {
        if (this.loading() || this.loadingMore() || !this.hasMore())
            return;
        void this.load(this.code(), false);
    }
    setLayout(layout) {
        this.layout.set(layout);
    }
    async load(code, replace) {
        // The category and breadcrumb are the page's own identity, not the
        // result page's — they only need fetching on a genuinely new category,
        // never on a scroll-triggered fetch of more of the same one.
        const isNewCategory = replace && code !== this.category()?.code;
        if (replace) {
            this.loading.set(true);
            this.nextPage = 0;
        }
        else
            this.loadingMore.set(true);
        try {
            if (isNewCategory) {
                const [category, trail] = await Promise.all([
                    this.api.category(code), this.api.breadcrumb(code),
                ]);
                this.category.set(category);
                this.breadcrumb.set(trail);
            }
            const result = await this.api.products(code, {
                sort: this.sort(), page: this.nextPage, size: PAGE_SIZE, filters: this.filters(),
                priceMin: this.priceMin() ?? undefined, priceMax: this.priceMax() ?? undefined,
                minDiscountPercent: this.minDiscountPercent() ?? undefined,
            });
            const tiles = result.items.map(item => this.toTile(item));
            this.products.set(replace ? tiles : [...this.products(), ...tiles]);
            this.total.set(result.totalItems);
            this.facets.set(result.facets);
            this.nextPage = result.page + 1;
        }
        finally {
            if (replace)
                this.loading.set(false);
            else
                this.loadingMore.set(false);
        }
    }
    /** Maps the API's listing item onto the tile the card renders. */
    toTile(item) {
        return {
            code: item.code,
            name: item.name,
            brand: item.brandName,
            imageUrl: item.imageUrl ?? '',
            price: {
                from: item.priceFrom, to: item.priceTo, highestMrp: item.highestMrp,
                currency: this.context.currency(), varies: item.priceVaries,
            },
            swatches: item.swatches,
            badge: null,
            rating: item.averageRating,
            reviewCount: item.reviewCount,
        };
    }
    categoryHref(node) {
        return this.context.path('c', node.code);
    }
    static ɵfac = function CategoryPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CategoryPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: CategoryPageComponent, selectors: [["app-category-page"]], viewQuery: function CategoryPageComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.sentinel, _c0, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance();
        } }, inputs: { code: [1, "code"] }, decls: 11, vars: 5, consts: [["priceMinInput", ""], ["priceMaxInput", ""], ["sentinel", ""], ["id", "main", 1, "container"], ["aria-label", "Breadcrumb", 1, "crumbs"], [1, "head"], [1, "count"], [1, "subcats"], ["aria-busy", "true", 1, "grid"], [1, "shelf"], [3, "href"], ["aria-current", "page"], [1, "skeleton"], ["aria-labelledby", "filters-h", 1, "filters"], [1, "filters-head"], ["id", "filters-h"], ["type", "button", 1, "clear"], [1, "results"], [1, "toolbar"], ["role", "group", "aria-label", "Layout", 1, "view-toggle"], ["type", "button", "aria-label", "Grid view", 3, "click"], ["type", "button", "aria-label", "List view", 3, "click"], ["for", "sort"], ["id", "sort", 3, "change", "value"], ["value", "newest"], ["value", "price_asc"], ["value", "price_desc"], ["value", "name"], [1, "empty"], ["type", "button", 1, "clear", 3, "click"], [1, "filter-section"], [1, "filter-body"], [1, "value"], ["type", "checkbox", 3, "change", "checked"], [1, "value-label"], [1, "value-count"], [1, "filter-body", "price-body"], [1, "price-inputs"], ["for", "price-min", 1, "visually-hidden"], ["id", "price-min", "type", "number", "min", "0", "placeholder", "Min", 3, "value"], ["aria-hidden", "true"], ["for", "price-max", 1, "visually-hidden"], ["id", "price-max", "type", "number", "min", "0", "placeholder", "Max", 3, "value"], ["type", "button", 1, "apply", 3, "click"], ["type", "radio", "name", "discount", 3, "change", "checked"], ["type", "button", 1, "link", 3, "click"], [1, "grid"], [3, "product", "layout"], ["aria-hidden", "true", 1, "sentinel"], ["role", "status", 1, "loading-more"]], template: function CategoryPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 3);
            i0.ɵɵconditionalCreate(2, CategoryPageComponent_Conditional_2_Template, 7, 1, "nav", 4);
            i0.ɵɵelementStart(3, "header", 5)(4, "h1");
            i0.ɵɵtext(5);
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(6, CategoryPageComponent_Conditional_6_Template, 2, 2, "p", 6);
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(7, CategoryPageComponent_Conditional_7_Template, 3, 0, "ul", 7);
            i0.ɵɵconditionalCreate(8, CategoryPageComponent_Conditional_8_Template, 3, 0, "ul", 8)(9, CategoryPageComponent_Conditional_9_Template, 29, 10, "div", 9);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(10, "app-site-footer");
        } if (rf & 2) {
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.breadcrumb().length ? 2 : -1);
            i0.ɵɵadvance(3);
            i0.ɵɵtextInterpolate(ctx.category()?.name ?? "\u2026");
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.total() !== null ? 6 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.subcategories().length ? 7 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.loading() ? 8 : 9);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.crumbs[_ngcontent-%COMP%] { padding-block: var(--%NS%s-4); }\n.crumbs[_ngcontent-%COMP%]   ol[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); font-size: var(--%NS%t-xs);\n             color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before { content: \"/\"; margin-inline-end: var(--%NS%s-2); opacity: 0.5; }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n.head[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-4);\n        padding-block: var(--%NS%s-2) var(--%NS%s-6); }\n.head[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-3xl);\n           font-weight: var(--%NS%w-regular); }\n.count[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n\n.subcats[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); margin-bottom: var(--%NS%s-8); }\n.subcats[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { display: inline-block; padding: var(--%NS%s-2) var(--%NS%s-4);\n             border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius-pill);\n             font-size: var(--%NS%t-sm); background: var(--%NS%c-surface); }\n.subcats[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent); }\n\n.toolbar[_ngcontent-%COMP%] { display: flex; justify-content: flex-end; align-items: center; gap: var(--%NS%s-3);\n           margin-bottom: var(--%NS%s-5); }\n.toolbar[_ngcontent-%COMP%]   label[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.toolbar[_ngcontent-%COMP%]   select[_ngcontent-%COMP%] { padding: var(--%NS%s-2) var(--%NS%s-3); font-size: var(--%NS%t-sm);\n                  border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n                  background: var(--%NS%c-surface); }\n\n.view-toggle[_ngcontent-%COMP%] { display: flex; border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { width: 32px; height: 32px; display: grid; place-items: center;\n                       background: var(--%NS%c-surface); border: 0; cursor: pointer;\n                       font-size: var(--%NS%t-base); line-height: 1; color: var(--%NS%c-ink-muted); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]    + button[_ngcontent-%COMP%] { border-inline-start: 1px solid var(--%NS%c-border-strong); }\n.view-toggle[_ngcontent-%COMP%]   button.on[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); color: var(--%NS%c-ink); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { color: var(--%NS%c-ink); }\n\n.grid[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5);\n        grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); }\n@media (min-width: 900px) {\n  .grid[_ngcontent-%COMP%] { grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); }\n}\n.grid.list[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr; gap: var(--%NS%s-3); }\n.skeleton[_ngcontent-%COMP%] { aspect-ratio: 3 / 4.6; background: var(--%NS%c-surface-deep);\n            border-radius: var(--%NS%radius); }\n\n.empty[_ngcontent-%COMP%] { padding-block: var(--%NS%s-16); text-align: center; color: var(--%NS%c-ink-muted); }\n\n.sentinel[_ngcontent-%COMP%] { height: 1px; }\n.loading-more[_ngcontent-%COMP%] { text-align: center; padding-block: var(--%NS%s-6); font-size: var(--%NS%t-xs);\n                color: var(--%NS%c-ink-muted); text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n\n//[_ngcontent-%COMP%]   ---------------------------------------------------------------[_ngcontent-%COMP%]   filters\n.shelf[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-6); align-items: start; }\n@media (min-width: 900px) { .shelf[_ngcontent-%COMP%] { grid-template-columns: 15rem 1fr; } }\n\n.filters[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); padding: var(--%NS%s-4) var(--%NS%s-5);\n           border-radius: var(--%NS%radius); align-self: start; }\n.filters-head[_ngcontent-%COMP%] { display: flex; align-items: baseline; justify-content: space-between;\n                gap: var(--%NS%s-3); padding-bottom: var(--%NS%s-3); }\n.filters-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n                   font-weight: var(--%NS%w-regular); color: var(--%NS%c-ink); }\n.clear[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font: inherit;\n         font-size: var(--%NS%t-xs); color: var(--%NS%c-accent); padding: 0; }\n.clear[_ngcontent-%COMP%]:hover { text-decoration: underline; }\n\n//[_ngcontent-%COMP%]   Collapsed[_ngcontent-%COMP%]   by[_ngcontent-%COMP%]   default[_ngcontent-%COMP%]   \u2014[_ngcontent-%COMP%]   <details[_ngcontent-%COMP%] > gives[_ngcontent-%COMP%]   that[_ngcontent-%COMP%]   for[_ngcontent-%COMP%]   free[_ngcontent-%COMP%], and[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   native\n//[_ngcontent-%COMP%]   disclosure[_ngcontent-%COMP%]   control[_ngcontent-%COMP%]   keeps[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   panel[_ngcontent-%COMP%]   keyboard-[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   screen-reader-usable\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   any[_ngcontent-%COMP%]   open/close[_ngcontent-%COMP%]   state[_ngcontent-%COMP%]   of[_ngcontent-%COMP%]   our[_ngcontent-%COMP%]   own[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   track.\n.filter-section[_ngcontent-%COMP%] { border-top: 1px solid var(--%NS%c-border); }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n                          padding-block: var(--%NS%s-3); cursor: pointer; list-style: none;\n                          font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium); color: var(--%NS%c-ink); }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::-webkit-details-marker { display: none; }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::after { content: \"\u2304\"; color: var(--%NS%c-accent); font-size: var(--%NS%t-base);\n                                 transition: transform 160ms var(--%NS%ease); }\n.filter-section[open][_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::after { transform: rotate(180deg); }\n.filter-body[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); padding-bottom: var(--%NS%s-4);\n               max-height: 260px; overflow-y: auto; }\n\n.value[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr auto; gap: var(--%NS%s-3);\n         align-items: center; font-size: var(--%NS%t-sm); cursor: pointer;\n         color: var(--%NS%c-ink-soft); }\n.value[_ngcontent-%COMP%]:hover { color: var(--%NS%c-ink); }\n.value[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { accent-color: var(--%NS%c-accent); }\n.value[_ngcontent-%COMP%]:has(input:checked)   .value-label[_ngcontent-%COMP%] { color: var(--%NS%c-ink); font-weight: var(--%NS%w-medium); }\n.value-count[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted);\n               font-variant-numeric: tabular-nums; }\n\n.price-body[_ngcontent-%COMP%] { padding-bottom: var(--%NS%s-4); display: grid; gap: var(--%NS%s-3); }\n.price-inputs[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); }\n.price-inputs[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { width: 0; flex: 1; padding: var(--%NS%s-2); font-size: var(--%NS%t-sm);\n                       border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n                       background: var(--%NS%c-surface); }\n.price-inputs[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n.apply[_ngcontent-%COMP%] { align-self: start; background: var(--%NS%c-ink); color: #fff; border: 0; cursor: pointer;\n         padding: var(--%NS%s-2) var(--%NS%s-4); font-size: var(--%NS%t-xs); text-transform: uppercase;\n         letter-spacing: var(--%NS%track-wide); }\n.apply[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent); }\n\n.toolbar[_ngcontent-%COMP%]   .count[_ngcontent-%COMP%] { margin-inline-end: auto; font-size: var(--%NS%t-sm);\n                  color: var(--%NS%c-ink-soft); }\n.empty[_ngcontent-%COMP%]   .link[_ngcontent-%COMP%] { background: none; border: 0; padding: 0; cursor: pointer;\n               font: inherit; color: var(--%NS%c-accent); text-decoration: underline; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CategoryPageComponent, [{
        type: Component,
        args: [{ selector: 'app-category-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  @if (breadcrumb().length) {\n    <nav class=\"crumbs\" aria-label=\"Breadcrumb\">\n      <ol>\n        <li><a [href]=\"context.path()\">Home</a></li>\n        @for (crumb of breadcrumb(); track crumb.code; let last = $last) {\n          <li>\n            @if (last) {\n              <span aria-current=\"page\">{{ crumb.name }}</span>\n            } @else {\n              <a [href]=\"categoryHref(crumb)\">{{ crumb.name }}</a>\n            }\n          </li>\n        }\n      </ol>\n    </nav>\n  }\n\n  <header class=\"head\">\n    <h1>{{ category()?.name ?? '\u2026' }}</h1>\n    @if (total() !== null) {\n      <p class=\"count\">{{ total() }} {{ total() === 1 ? 'product' : 'products' }}</p>\n    }\n  </header>\n\n  @if (subcategories().length) {\n    <ul class=\"subcats\">\n      @for (child of subcategories(); track child.code) {\n        <li><a [href]=\"categoryHref(child)\">{{ child.name }}</a></li>\n      }\n    </ul>\n  }\n\n  @if (loading()) {\n    <!-- Skeletons sized like the real tiles, so the grid does not jump when\n         products arrive. A spinner would reserve no space and reflow. -->\n    <ul class=\"grid\" aria-busy=\"true\">\n      @for (slot of skeletons; track slot) { <li class=\"skeleton\"></li> }\n    </ul>\n  } @else {\n    <div class=\"shelf\">\n      <aside class=\"filters\" aria-labelledby=\"filters-h\">\n        <div class=\"filters-head\">\n          <h2 id=\"filters-h\">Filters</h2>\n          @if (activeFilterCount() > 0) {\n            <button type=\"button\" class=\"clear\" (click)=\"clearFilters()\">\n              Clear {{ activeFilterCount() }}\n            </button>\n          }\n        </div>\n\n        @for (section of filterSections(); track section.kind === 'facet' ? section.facet.code : section.kind) {\n          @switch (section.kind) {\n            @case ('facet') {\n              <details class=\"filter-section\">\n                <summary>{{ section.facet.name }}</summary>\n                <div class=\"filter-body\">\n                  @for (value of section.facet.values; track value.code) {\n                    <label class=\"value\">\n                      <input type=\"checkbox\" [checked]=\"value.selected\"\n                             (change)=\"toggleFacet(section.facet.code, value.code)\">\n                      <span class=\"value-label\">{{ value.label }}</span>\n                      <!-- The count is the point: it tells the customer whether\n                           ticking this is worth doing before they tick it. -->\n                      <span class=\"value-count\">{{ value.count }}</span>\n                    </label>\n                  }\n                </div>\n              </details>\n            }\n            @case ('price') {\n              <details class=\"filter-section\">\n                <summary>Price</summary>\n                <div class=\"filter-body price-body\">\n                  <div class=\"price-inputs\">\n                    <label class=\"visually-hidden\" for=\"price-min\">Minimum price</label>\n                    <input #priceMinInput id=\"price-min\" type=\"number\" min=\"0\" placeholder=\"Min\"\n                           [value]=\"priceMin() ?? ''\">\n                    <span aria-hidden=\"true\">\u2013</span>\n                    <label class=\"visually-hidden\" for=\"price-max\">Maximum price</label>\n                    <input #priceMaxInput id=\"price-max\" type=\"number\" min=\"0\" placeholder=\"Max\"\n                           [value]=\"priceMax() ?? ''\">\n                  </div>\n                  <button type=\"button\" class=\"apply\"\n                          (click)=\"applyPrice(priceMinInput, priceMaxInput)\">Apply</button>\n                </div>\n              </details>\n            }\n            @case ('discount') {\n              <details class=\"filter-section\">\n                <summary>Discount</summary>\n                <div class=\"filter-body\">\n                  @for (preset of discountPresets; track preset) {\n                    <label class=\"value\">\n                      <input type=\"radio\" name=\"discount\" [checked]=\"minDiscountPercent() === preset\"\n                             (change)=\"setDiscount(preset)\">\n                      <span class=\"value-label\">{{ preset }}% and above</span>\n                    </label>\n                  }\n                </div>\n              </details>\n            }\n          }\n        }\n      </aside>\n\n      <div class=\"results\">\n        <div class=\"toolbar\">\n          @if (total() !== null) {\n            <p class=\"count\">{{ total() }} {{ total() === 1 ? 'product' : 'products' }}</p>\n          }\n          <div class=\"view-toggle\" role=\"group\" aria-label=\"Layout\">\n            <button type=\"button\" [class.on]=\"layout() === 'grid'\" aria-label=\"Grid view\"\n                    [attr.aria-pressed]=\"layout() === 'grid'\" (click)=\"setLayout('grid')\">\u25A6</button>\n            <button type=\"button\" [class.on]=\"layout() === 'list'\" aria-label=\"List view\"\n                    [attr.aria-pressed]=\"layout() === 'list'\" (click)=\"setLayout('list')\">\u2630</button>\n          </div>\n          <label for=\"sort\">Sort</label>\n          <select id=\"sort\" [value]=\"sort()\" (change)=\"changeSort($event)\">\n            <option value=\"newest\">Newest first</option>\n            <option value=\"price_asc\">Price: low to high</option>\n            <option value=\"price_desc\">Price: high to low</option>\n            <option value=\"name\">Name</option>\n          </select>\n        </div>\n\n        @if (products().length === 0) {\n          <p class=\"empty\">\n            @if (activeFilterCount() > 0) {\n              Nothing matches those filters.\n              <button type=\"button\" class=\"link\" (click)=\"clearFilters()\">Clear them</button>\n              to see everything in this category.\n            } @else {\n              Nothing here yet. Try a different category.\n            }\n          </p>\n        } @else {\n          <ul class=\"grid\" [class.list]=\"layout() === 'list'\">\n            @for (product of products(); track product.code) {\n              <li><app-product-card [product]=\"product\" [layout]=\"layout()\" /></li>\n            }\n          </ul>\n\n          @if (hasMore()) {\n            <!-- Scrolling this into view is what loads the next screen \u2014 see\n                 the IntersectionObserver set up in the component. -->\n            <div #sentinel class=\"sentinel\" aria-hidden=\"true\"></div>\n            @if (loadingMore()) {\n              <p class=\"loading-more\" role=\"status\">Loading more\u2026</p>\n            }\n          }\n        }\n      </div>\n    </div>\n  }\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.crumbs { padding-block: var(--s-4); }\n.crumbs ol { display: flex; flex-wrap: wrap; gap: var(--s-2); font-size: var(--t-xs);\n             color: var(--c-ink-muted); }\n.crumbs li + li::before { content: \"/\"; margin-inline-end: var(--s-2); opacity: 0.5; }\n.crumbs a:hover { color: var(--c-accent); }\n\n.head { display: flex; align-items: baseline; gap: var(--s-4);\n        padding-block: var(--s-2) var(--s-6); }\n.head h1 { font-family: var(--f-display); font-size: var(--t-3xl);\n           font-weight: var(--w-regular); }\n.count { font-size: var(--t-sm); color: var(--c-ink-muted); }\n\n.subcats { display: flex; flex-wrap: wrap; gap: var(--s-2); margin-bottom: var(--s-8); }\n.subcats a { display: inline-block; padding: var(--s-2) var(--s-4);\n             border: 1px solid var(--c-border-strong); border-radius: var(--radius-pill);\n             font-size: var(--t-sm); background: var(--c-surface); }\n.subcats a:hover { border-color: var(--c-accent); color: var(--c-accent); }\n\n.toolbar { display: flex; justify-content: flex-end; align-items: center; gap: var(--s-3);\n           margin-bottom: var(--s-5); }\n.toolbar label { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.toolbar select { padding: var(--s-2) var(--s-3); font-size: var(--t-sm);\n                  border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n                  background: var(--c-surface); }\n\n.view-toggle { display: flex; border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.view-toggle button { width: 32px; height: 32px; display: grid; place-items: center;\n                       background: var(--c-surface); border: 0; cursor: pointer;\n                       font-size: var(--t-base); line-height: 1; color: var(--c-ink-muted); }\n.view-toggle button + button { border-inline-start: 1px solid var(--c-border-strong); }\n.view-toggle button.on { background: var(--c-surface-sunk); color: var(--c-ink); }\n.view-toggle button:hover { color: var(--c-ink); }\n\n.grid { display: grid; gap: var(--s-5);\n        grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); }\n@media (min-width: 900px) {\n  .grid { grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); }\n}\n.grid.list { display: grid; grid-template-columns: 1fr; gap: var(--s-3); }\n.skeleton { aspect-ratio: 3 / 4.6; background: var(--c-surface-deep);\n            border-radius: var(--radius); }\n\n.empty { padding-block: var(--s-16); text-align: center; color: var(--c-ink-muted); }\n\n.sentinel { height: 1px; }\n.loading-more { text-align: center; padding-block: var(--s-6); font-size: var(--t-xs);\n                color: var(--c-ink-muted); text-transform: uppercase; letter-spacing: var(--track-wide); }\n\n// --------------------------------------------------------------- filters\n.shelf { display: grid; gap: var(--s-6); align-items: start; }\n@media (min-width: 900px) { .shelf { grid-template-columns: 15rem 1fr; } }\n\n.filters { background: var(--c-surface-sunk); padding: var(--s-4) var(--s-5);\n           border-radius: var(--radius); align-self: start; }\n.filters-head { display: flex; align-items: baseline; justify-content: space-between;\n                gap: var(--s-3); padding-bottom: var(--s-3); }\n.filters-head h2 { font-family: var(--f-display); font-size: var(--t-lg);\n                   font-weight: var(--w-regular); color: var(--c-ink); }\n.clear { background: none; border: 0; cursor: pointer; font: inherit;\n         font-size: var(--t-xs); color: var(--c-accent); padding: 0; }\n.clear:hover { text-decoration: underline; }\n\n// Collapsed by default \u2014 <details> gives that for free, and a native\n// disclosure control keeps the panel keyboard- and screen-reader-usable\n// without any open/close state of our own to track.\n.filter-section { border-top: 1px solid var(--c-border); }\n.filter-section summary { display: flex; align-items: center; justify-content: space-between;\n                          padding-block: var(--s-3); cursor: pointer; list-style: none;\n                          font-size: var(--t-sm); font-weight: var(--w-medium); color: var(--c-ink); }\n.filter-section summary::-webkit-details-marker { display: none; }\n.filter-section summary::after { content: \"\u2304\"; color: var(--c-accent); font-size: var(--t-base);\n                                 transition: transform 160ms var(--ease); }\n.filter-section[open] summary::after { transform: rotate(180deg); }\n.filter-body { display: grid; gap: var(--s-2); padding-bottom: var(--s-4);\n               max-height: 260px; overflow-y: auto; }\n\n.value { display: grid; grid-template-columns: auto 1fr auto; gap: var(--s-3);\n         align-items: center; font-size: var(--t-sm); cursor: pointer;\n         color: var(--c-ink-soft); }\n.value:hover { color: var(--c-ink); }\n.value input { accent-color: var(--c-accent); }\n.value:has(input:checked) .value-label { color: var(--c-ink); font-weight: var(--w-medium); }\n.value-count { font-size: var(--t-xs); color: var(--c-ink-muted);\n               font-variant-numeric: tabular-nums; }\n\n.price-body { padding-bottom: var(--s-4); display: grid; gap: var(--s-3); }\n.price-inputs { display: flex; align-items: center; gap: var(--s-2); }\n.price-inputs input { width: 0; flex: 1; padding: var(--s-2); font-size: var(--t-sm);\n                       border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n                       background: var(--c-surface); }\n.price-inputs span { color: var(--c-ink-muted); }\n.apply { align-self: start; background: var(--c-ink); color: #fff; border: 0; cursor: pointer;\n         padding: var(--s-2) var(--s-4); font-size: var(--t-xs); text-transform: uppercase;\n         letter-spacing: var(--track-wide); }\n.apply:hover { background: var(--c-accent); }\n\n.toolbar .count { margin-inline-end: auto; font-size: var(--t-sm);\n                  color: var(--c-ink-soft); }\n.empty .link { background: none; border: 0; padding: 0; cursor: pointer;\n               font: inherit; color: var(--c-accent); text-decoration: underline; }\n"] }]
    }], () => [], { code: [{ type: i0.Input, args: [{ isSignal: true, alias: "code", required: true }] }], sentinel: [{ type: i0.ViewChild, args: ['sentinel', { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(CategoryPageComponent, { className: "CategoryPageComponent", filePath: "src/app/features/category/category.page.ts", lineNumber: 33 }); })();
