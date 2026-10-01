import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect, DestroyRef, REQUEST, HostListener } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Title, Meta } from '@angular/platform-browser';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductRailComponent } from '../../shared/product-rail/product-rail';
import { StoreContextService } from '../../core/store-context';
import { formatMoney, discountPercent } from '../../core/money';
import { RecentlyViewedService } from '../../core/recently-viewed';
import { ProductApi } from './product.api';
import { SearchApi, hitToTile } from '../search/search.api';
import { WishlistStore } from '../wishlist/wishlist.store';
import { AuthStore } from '../user/auth.store';
import { CartStore } from '../cart/cart.store';
import { ProductReviewsComponent } from '../review/product-reviews';
import { ResponsiveMediaComponent } from '../../shared/responsive-media/responsive-media';
import * as i0 from "@angular/core";
import * as i1 from "@angular/forms";
const _forTrack0 = ($index, $item) => $item.code;
const _forTrack1 = ($index, $item) => $item.mediaId;
const _forTrack2 = ($index, $item) => $item.value;
const _forTrack3 = ($index, $item) => $item.id;
function ProductDetailPageComponent_Conditional_2_Conditional_0_For_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li")(1, "a", 27);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const node_r2 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r2.categoryHref(node_r2.code), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(node_r2.name);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "nav", 3)(1, "ol");
    i0.ɵɵrepeaterCreate(2, ProductDetailPageComponent_Conditional_2_Conditional_0_For_3_Template, 3, 2, "li", null, _forTrack0);
    i0.ɵɵelementStart(4, "li", 26);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const view_r4 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(view_r4.breadcrumb);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(view_r4.copy?.name ?? view_r4.product.name);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_3_Conditional_0_For_2_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "li")(1, "button", 33);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_3_Conditional_0_For_2_Template_button_click_1_listener() { const ɵ$index_28_r7 = i0.ɵɵrestoreView(_r6).$index; const ctx_r2 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r2.show(ɵ$index_28_r7)); });
    i0.ɵɵelement(2, "img", 34);
    i0.ɵɵelementStart(3, "span", 35);
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const shot_r8 = ctx.$implicit;
    const ɵ$index_28_r7 = ctx.$index;
    const ctx_r2 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵclassProp("on", ɵ$index_28_r7 === ctx_r2.activeImage());
    i0.ɵɵattribute("aria-current", ɵ$index_28_r7 === ctx_r2.activeImage() ? "true" : null);
    i0.ɵɵadvance();
    i0.ɵɵproperty("src", shot_r8.url, i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Show image ", ɵ$index_28_r7 + 1);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_3_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 28);
    i0.ɵɵrepeaterCreate(1, ProductDetailPageComponent_Conditional_2_Conditional_3_Conditional_0_For_2_Template, 5, 5, "li", null, _forTrack1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r2.gallery());
} }
function ProductDetailPageComponent_Conditional_2_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵconditionalCreate(0, ProductDetailPageComponent_Conditional_2_Conditional_3_Conditional_0_Template, 3, 0, "ul", 28);
    i0.ɵɵelementStart(1, "figure", 29)(2, "button", 30);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_3_Template_button_click_2_listener() { i0.ɵɵrestoreView(_r5); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.openZoom()); });
    i0.ɵɵelement(3, "app-responsive-media", 31);
    i0.ɵɵelementStart(4, "span", 32);
    i0.ɵɵtext(5, "\u2295");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const image_r9 = ctx;
    const view_r4 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵconditional(ctx_r2.gallery().length > 1 ? 0 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵattribute("aria-label", "View larger image of " + (view_r4.copy?.name ?? view_r4.product.name));
    i0.ɵɵadvance();
    i0.ɵɵproperty("variantUrls", image_r9.variantUrls)("alt", view_r4.copy?.name ?? view_r4.product.name)("width", image_r9.width ?? 720)("height", image_r9.height ?? 960);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "div", 5);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r11 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 41);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_3_Template_button_click_0_listener($event) { i0.ɵɵrestoreView(_r11); const ctx_r2 = i0.ɵɵnextContext(3); $event.stopPropagation(); return i0.ɵɵresetView(ctx_r2.show((ctx_r2.activeImage() - 1 + ctx_r2.gallery().length) % ctx_r2.gallery().length)); });
    i0.ɵɵtext(1, "\u2039");
    i0.ɵɵelementEnd();
} }
function ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    const _r12 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 42);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_5_Template_button_click_0_listener($event) { i0.ɵɵrestoreView(_r12); const ctx_r2 = i0.ɵɵnextContext(3); $event.stopPropagation(); return i0.ɵɵresetView(ctx_r2.show((ctx_r2.activeImage() + 1) % ctx_r2.gallery().length)); });
    i0.ɵɵtext(1, "\u203A");
    i0.ɵɵelementEnd();
} }
function ProductDetailPageComponent_Conditional_2_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    const _r10 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 36);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_5_Template_div_click_0_listener() { i0.ɵɵrestoreView(_r10); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.closeZoom()); });
    i0.ɵɵelementStart(1, "button", 37);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_5_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r10); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.closeZoom()); });
    i0.ɵɵtext(2, "\u2715");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(3, ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_3_Template, 2, 0, "button", 38);
    i0.ɵɵelementStart(4, "img", 39);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_5_Template_img_click_4_listener($event) { return $event.stopPropagation(); });
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, ProductDetailPageComponent_Conditional_2_Conditional_5_Conditional_5_Template, 2, 0, "button", 40);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const view_r4 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵattribute("aria-label", (view_r4.copy?.name ?? view_r4.product.name) + ", full size");
    i0.ɵɵadvance(3);
    i0.ɵɵconditional(ctx_r2.gallery().length > 1 ? 3 : -1);
    i0.ɵɵadvance();
    i0.ɵɵproperty("src", ctx.url, i0.ɵɵsanitizeUrl)("alt", view_r4.copy?.name ?? view_r4.product.name);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r2.gallery().length > 1 ? 5 : -1);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 8);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_10_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 46);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    const _r13 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 43);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_10_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r13); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.scrollToReviews()); });
    i0.ɵɵelementStart(1, "span", 44);
    i0.ɵɵtext(2, "\u2605");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "strong");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "span", 45);
    i0.ɵɵtext(6);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(7, ProductDetailPageComponent_Conditional_2_Conditional_10_Conditional_7_Template, 2, 1, "span", 46);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_5_0;
    const view_r4 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(view_r4.rating.average);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate2("", view_r4.rating.reviewCount, " ", view_r4.rating.reviewCount === 1 ? "review" : "reviews");
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_5_0 = ctx_r2.fitLabel(view_r4.rating.fitVerdict)) ? 7 : -1, tmp_5_0);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_11_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 50);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 51);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const price_r14 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r2.money(ctx));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", ctx_r2.saving(price_r14), "% off");
} }
function ProductDetailPageComponent_Conditional_2_Conditional_11_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 47)(1, "span", 48);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(3, ProductDetailPageComponent_Conditional_2_Conditional_11_Conditional_3_Template, 4, 2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "p", 49);
    i0.ɵɵtext(5, "Inclusive of all taxes");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_5_0;
    const price_r14 = ctx;
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r2.money(price_r14.from));
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_5_0 = ctx_r2.highestMrp(price_r14)) ? 3 : -1, tmp_5_0);
} }
function ProductDetailPageComponent_Conditional_2_For_13_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    const _r15 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 56);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_For_13_Conditional_4_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r15); const ctx_r2 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r2.openSizeGuide()); });
    i0.ɵɵtext(1, "Size guide");
    i0.ɵɵelementEnd();
} }
function ProductDetailPageComponent_Conditional_2_For_13_For_7_Template(rf, ctx) { if (rf & 1) {
    const _r16 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 57)(1, "input", 58);
    i0.ɵɵlistener("change", function ProductDetailPageComponent_Conditional_2_For_13_For_7_Template_input_change_1_listener() { const option_r17 = i0.ɵɵrestoreView(_r16).$implicit; const axis_r18 = i0.ɵɵnextContext().$implicit; const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.choose(axis_r18.code, option_r17.value)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const option_r17 = ctx.$implicit;
    const axis_r18 = i0.ɵɵnextContext().$implicit;
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵclassProp("selected", ctx_r2.chosen()[axis_r18.code] === option_r17.value)("out", !option_r17.inStock);
    i0.ɵɵadvance();
    i0.ɵɵproperty("name", axis_r18.code)("value", option_r17.value)("disabled", !option_r17.inStock)("checked", ctx_r2.chosen()[axis_r18.code] === option_r17.value);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r2.label(option_r17.value));
} }
function ProductDetailPageComponent_Conditional_2_For_13_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "fieldset", 10)(1, "div", 52)(2, "legend");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(4, ProductDetailPageComponent_Conditional_2_For_13_Conditional_4_Template, 2, 0, "button", 53);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "div", 54);
    i0.ɵɵrepeaterCreate(6, ProductDetailPageComponent_Conditional_2_For_13_For_7_Template, 4, 9, "label", 55, _forTrack2);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const axis_r18 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(ctx_r2.label(axis_r18.code));
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r2.showsSizeGuide(axis_r18.code, axis_r18.options) ? 4 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(axis_r18.options);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_14_Template(rf, ctx) { if (rf & 1) {
    const _r19 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 59);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_14_Template_div_click_0_listener() { i0.ɵɵrestoreView(_r19); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.closeSizeGuide()); });
    i0.ɵɵelementStart(1, "button", 37);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_14_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r19); const ctx_r2 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r2.closeSizeGuide()); });
    i0.ɵɵtext(2, "\u2715");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 60);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_14_Template_div_click_3_listener($event) { return $event.stopPropagation(); });
    i0.ɵɵelementStart(4, "h2");
    i0.ɵɵtext(5, "Size guide");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(6, "p", 61);
    i0.ɵɵtext(7, "Measurements in inches, taken flat and doubled. When between two sizes, size up for a relaxed fit.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(8, "div", 62)(9, "table", 63)(10, "thead")(11, "tr")(12, "th", 64);
    i0.ɵɵtext(13, "Size");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(14, "th", 64);
    i0.ɵɵtext(15, "Chest");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(16, "th", 64);
    i0.ɵɵtext(17, "Waist");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(18, "th", 64);
    i0.ɵɵtext(19, "Hip");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(20, "th", 64);
    i0.ɵɵtext(21, "Length");
    i0.ɵɵelementEnd()()();
    i0.ɵɵelementStart(22, "tbody")(23, "tr")(24, "th", 65);
    i0.ɵɵtext(25, "S");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(26, "td");
    i0.ɵɵtext(27, "36");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(28, "td");
    i0.ɵɵtext(29, "30");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(30, "td");
    i0.ɵɵtext(31, "38");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(32, "td");
    i0.ɵɵtext(33, "42");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(34, "tr")(35, "th", 65);
    i0.ɵɵtext(36, "M");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(37, "td");
    i0.ɵɵtext(38, "38");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(39, "td");
    i0.ɵɵtext(40, "32");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(41, "td");
    i0.ɵɵtext(42, "40");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(43, "td");
    i0.ɵɵtext(44, "43");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(45, "tr")(46, "th", 65);
    i0.ɵɵtext(47, "L");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(48, "td");
    i0.ɵɵtext(49, "40");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(50, "td");
    i0.ɵɵtext(51, "34");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(52, "td");
    i0.ɵɵtext(53, "42");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(54, "td");
    i0.ɵɵtext(55, "44");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(56, "tr")(57, "th", 65);
    i0.ɵɵtext(58, "XL");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(59, "td");
    i0.ɵɵtext(60, "42");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(61, "td");
    i0.ɵɵtext(62, "36");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(63, "td");
    i0.ɵɵtext(64, "44");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(65, "td");
    i0.ɵɵtext(66, "45");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(67, "tr")(68, "th", 65);
    i0.ɵɵtext(69, "XXL");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(70, "td");
    i0.ɵɵtext(71, "44");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(72, "td");
    i0.ɵɵtext(73, "38");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(74, "td");
    i0.ɵɵtext(75, "46");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(76, "td");
    i0.ɵɵtext(77, "46");
    i0.ɵɵelementEnd()()()()()()();
} }
function ProductDetailPageComponent_Conditional_2_Conditional_15_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 66);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const variant_r20 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Only ", variant_r20.available, " left");
} }
function ProductDetailPageComponent_Conditional_2_Conditional_15_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, ProductDetailPageComponent_Conditional_2_Conditional_15_Conditional_0_Template, 2, 1, "p", 66);
} if (rf & 2) {
    const variant_r20 = ctx;
    i0.ɵɵconditional(variant_r20.available > 0 && variant_r20.available <= 3 ? 0 : -1);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_16_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 12);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r2.prompt());
} }
function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_For_4_Template(rf, ctx) { if (rf & 1) {
    const _r22 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "li")(1, "button", 71);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_For_4_Template_button_click_1_listener() { const list_r23 = i0.ɵɵrestoreView(_r22).$implicit; const view_r4 = i0.ɵɵnextContext(3); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.saveTo(view_r4, list_r23)); });
    i0.ɵɵelementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "span", 45);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const list_r23 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵproperty("disabled", ctx_r2.savingToList() === list_r23.id);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(list_r23.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(list_r23.itemCount);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r21 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 68);
    i0.ɵɵtext(1, "Save to\u2026");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "ul");
    i0.ɵɵrepeaterCreate(3, ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_For_4_Template, 6, 3, "li", null, _forTrack3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "button", 69);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_Template_button_click_5_listener() { i0.ɵɵrestoreView(_r21); const ctx_r2 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r2.startCreateList()); });
    i0.ɵɵelementStart(6, "span", 70);
    i0.ɵɵtext(7, "+");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(8, " Create new list ");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵrepeater(ctx_r2.wishlists());
} }
function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r24 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "form", 72);
    i0.ɵɵlistener("ngSubmit", function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_2_Template_form_ngSubmit_0_listener() { i0.ɵɵrestoreView(_r24); const view_r4 = i0.ɵɵnextContext(2); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.submitCreateList(view_r4)); });
    i0.ɵɵelementStart(1, "label", 73);
    i0.ɵɵtext(2, "New list name");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "input", 74);
    i0.ɵɵtwoWayListener("ngModelChange", function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_2_Template_input_ngModelChange_3_listener($event) { i0.ɵɵrestoreView(_r24); const ctx_r2 = i0.ɵɵnextContext(3); i0.ɵɵtwoWayBindingSet(ctx_r2.newListName, $event) || (ctx_r2.newListName = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementStart(4, "div", 75)(5, "button", 76);
    i0.ɵɵtext(6, "Save here");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "button", 77);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_2_Template_button_click_7_listener() { i0.ɵɵrestoreView(_r24); const ctx_r2 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r2.creatingList.set(false)); });
    i0.ɵɵtext(8, "Back");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r2.newListName);
    i0.ɵɵcontrol();
} }
function ProductDetailPageComponent_Conditional_2_Conditional_23_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 17);
    i0.ɵɵconditionalCreate(1, ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_1_Template, 9, 0)(2, ProductDetailPageComponent_Conditional_2_Conditional_23_Conditional_2_Template, 9, 1, "form", 67);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵconditional(!ctx_r2.creatingList() ? 1 : 2);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_24_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 18);
    i0.ɵɵtext(1, " Added to your bag. ");
    i0.ɵɵelementStart(2, "a", 27);
    i0.ɵɵtext(3, "View bag");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("href", ctx_r2.cartHref(), i0.ɵɵsanitizeUrl);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_25_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 19);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_26_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 20)(1, "h2", 78);
    i0.ɵɵtext(2, "About this piece");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "p");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_27_For_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "dt");
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "dd");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const attribute_r25 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(attribute_r25.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate2("", attribute_r25.values.join(", "), "", attribute_r25.unit ? " " + attribute_r25.unit : "");
} }
function ProductDetailPageComponent_Conditional_2_Conditional_27_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 21)(1, "h2", 79);
    i0.ɵɵtext(2, "Product details");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "dl");
    i0.ɵɵrepeaterCreate(4, ProductDetailPageComponent_Conditional_2_Conditional_27_For_5_Template, 4, 3, null, null, _forTrack0);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const view_r4 = i0.ɵɵnextContext();
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(view_r4.attributes);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_28_For_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li")(1, "a", 27);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const item_r26 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r2.productHref(item_r26.code), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(item_r26.name);
} }
function ProductDetailPageComponent_Conditional_2_Conditional_28_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 22)(1, "h2", 80);
    i0.ɵɵtext(2, "Complete the look");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "ul");
    i0.ɵɵrepeaterCreate(4, ProductDetailPageComponent_Conditional_2_Conditional_28_For_5_Template, 3, 2, "li", null, _forTrack0);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const view_r4 = i0.ɵɵnextContext();
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(view_r4.completeTheLook);
} }
function ProductDetailPageComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵconditionalCreate(0, ProductDetailPageComponent_Conditional_2_Conditional_0_Template, 6, 1, "nav", 3);
    i0.ɵɵelementStart(1, "div", 2)(2, "section", 4);
    i0.ɵɵconditionalCreate(3, ProductDetailPageComponent_Conditional_2_Conditional_3_Template, 6, 6)(4, ProductDetailPageComponent_Conditional_2_Conditional_4_Template, 1, 0, "div", 5);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, ProductDetailPageComponent_Conditional_2_Conditional_5_Template, 6, 5, "div", 6);
    i0.ɵɵelementStart(6, "section", 7)(7, "h1");
    i0.ɵɵtext(8);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(9, ProductDetailPageComponent_Conditional_2_Conditional_9_Template, 2, 1, "p", 8);
    i0.ɵɵconditionalCreate(10, ProductDetailPageComponent_Conditional_2_Conditional_10_Template, 8, 4, "button", 9);
    i0.ɵɵconditionalCreate(11, ProductDetailPageComponent_Conditional_2_Conditional_11_Template, 6, 2);
    i0.ɵɵrepeaterCreate(12, ProductDetailPageComponent_Conditional_2_For_13_Template, 8, 2, "fieldset", 10, _forTrack0);
    i0.ɵɵconditionalCreate(14, ProductDetailPageComponent_Conditional_2_Conditional_14_Template, 78, 0, "div", 11);
    i0.ɵɵconditionalCreate(15, ProductDetailPageComponent_Conditional_2_Conditional_15_Template, 1, 1)(16, ProductDetailPageComponent_Conditional_2_Conditional_16_Template, 2, 1, "p", 12);
    i0.ɵɵelementStart(17, "div", 13)(18, "button", 14);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Template_button_click_18_listener() { i0.ɵɵrestoreView(_r1); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.addToBag()); });
    i0.ɵɵtext(19);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(20, "div", 15)(21, "button", 16);
    i0.ɵɵlistener("click", function ProductDetailPageComponent_Conditional_2_Template_button_click_21_listener() { i0.ɵɵrestoreView(_r1); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.openSaveMenu()); });
    i0.ɵɵtext(22);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(23, ProductDetailPageComponent_Conditional_2_Conditional_23_Template, 3, 1, "div", 17);
    i0.ɵɵelementEnd()();
    i0.ɵɵconditionalCreate(24, ProductDetailPageComponent_Conditional_2_Conditional_24_Template, 4, 1, "p", 18);
    i0.ɵɵconditionalCreate(25, ProductDetailPageComponent_Conditional_2_Conditional_25_Template, 2, 1, "p", 19);
    i0.ɵɵconditionalCreate(26, ProductDetailPageComponent_Conditional_2_Conditional_26_Template, 5, 1, "section", 20);
    i0.ɵɵconditionalCreate(27, ProductDetailPageComponent_Conditional_2_Conditional_27_Template, 6, 0, "section", 21);
    i0.ɵɵconditionalCreate(28, ProductDetailPageComponent_Conditional_2_Conditional_28_Template, 6, 0, "section", 22);
    i0.ɵɵelementEnd()();
    i0.ɵɵelement(29, "app-product-rail", 23)(30, "app-product-rail", 24)(31, "app-product-reviews", 25);
} if (rf & 2) {
    let tmp_3_0;
    let tmp_4_0;
    let tmp_6_0;
    let tmp_8_0;
    let tmp_11_0;
    let tmp_18_0;
    let tmp_19_0;
    const view_r4 = ctx;
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵconditional(view_r4.breadcrumb.length ? 0 : -1);
    i0.ɵɵadvance(3);
    i0.ɵɵconditional((tmp_3_0 = ctx_r2.activeMedia()) ? 3 : 4, tmp_3_0);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional((tmp_4_0 = ctx_r2.zoomOpen() && ctx_r2.activeMedia()) ? 5 : -1, tmp_4_0);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(view_r4.copy?.name ?? view_r4.product.name);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_6_0 = view_r4.copy?.summary) ? 9 : -1, tmp_6_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(view_r4.rating.reviewCount > 0 ? 10 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_8_0 = ctx_r2.displayPrice()) ? 11 : -1, tmp_8_0);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r2.axes());
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r2.sizeGuideOpen() ? 14 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_11_0 = ctx_r2.selected()) ? 15 : ctx_r2.axes().length ? 16 : -1, tmp_11_0);
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("disabled", !ctx_r2.selected()?.inStock || !ctx_r2.selectedPrice() || ctx_r2.adding());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r2.buttonLabel(), " ");
    i0.ɵɵadvance(2);
    i0.ɵɵattribute("aria-expanded", ctx_r2.saveMenuOpen());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r2.saved(view_r4) ? "\u2665 Saved" : "\u2661 Save", " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r2.saveMenuOpen() ? 23 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r2.added() ? 24 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_18_0 = ctx_r2.addFailed()) ? 25 : -1, tmp_18_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_19_0 = view_r4.copy?.description) ? 26 : -1, tmp_19_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(view_r4.attributes.length ? 27 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(view_r4.completeTheLook.length ? 28 : -1);
    i0.ɵɵadvance();
    i0.ɵɵproperty("products", ctx_r2.similar());
    i0.ɵɵadvance();
    i0.ɵɵproperty("products", ctx_r2.recentlyViewed());
    i0.ɵɵadvance();
    i0.ɵɵproperty("code", view_r4.product.code)("summary", view_r4.rating)("variantId", ctx_r2.selected()?.id ?? null);
} }
function ProductDetailPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 1);
    i0.ɵɵtext(1, "We could not find that product.");
    i0.ɵɵelementEnd();
} }
function ProductDetailPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 2);
    i0.ɵɵelement(1, "div", 81);
    i0.ɵɵelementStart(2, "div", 82);
    i0.ɵɵelement(3, "span")(4, "span")(5, "span", 83);
    i0.ɵɵelementEnd()();
} }
/**
 * The product page.
 *
 * <p>Server-rendered: this is where organic search lands, and the content —
 * name, price, description, attributes — is exactly what needs to be crawlable.
 *
 * <p>The size picker is the part that earns its complexity. A sold-out size is
 * shown and disabled rather than hidden, because a customer who cannot find
 * their size assumes the shop does not carry it; one who sees it greyed out
 * knows it exists and may come back.
 */
export class ProductDetailPageComponent {
    code = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "code" }] : /* istanbul ignore next */ []));
    api = inject(ProductApi);
    search = inject(SearchApi);
    context = inject(StoreContextService);
    wishlist = inject(WishlistStore);
    auth = inject(AuthStore);
    cart = inject(CartStore);
    recentlyViewedStore = inject(RecentlyViewedService);
    title = inject(Title);
    meta = inject(Meta);
    document = inject(DOCUMENT);
    /** Present only on the server; it is how a render learns its own origin. */
    request = inject(REQUEST, { optional: true });
    detail = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "detail" }] : /* istanbul ignore next */ []));
    error = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "error" }] : /* istanbul ignore next */ []));
    selectedPrice = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "selectedPrice" }] : /* istanbul ignore next */ []));
    /** What the customer has picked so far, keyed by axis code. */
    chosen = signal({}, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "chosen" }] : /* istanbul ignore next */ []));
    /**
     * The axes this product actually varies by, each with its selectable values.
     *
     * <p>Derived from the data rather than assumed. Axes are per category — a
     * kurta has colour and size, a saree may have neither — and hard-coding "size"
     * silently hid the picker entirely on every colour-only product.
     *
     * <p>A value is offered when some variant carrying it is in stock *given the
     * other choices already made*, so picking navy correctly greys out the sizes
     * that navy is sold out in.
     */
    axes = computed(() => {
        const variants = this.detail()?.variants ?? [];
        const codes = [];
        for (const variant of variants) {
            for (const code of Object.keys(variant.axes)) {
                if (!codes.includes(code))
                    codes.push(code);
            }
        }
        return codes.map(code => {
            const seen = [];
            for (const variant of variants) {
                const value = variant.axes[code];
                if (value && !seen.includes(value))
                    seen.push(value);
            }
            return {
                code,
                options: seen.map(value => ({
                    value,
                    inStock: variants.some(variant => variant.axes[code] === value && variant.inStock
                        && this.matchesOtherAxes(variant, code)),
                })),
            };
        });
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "axes" }] : /* istanbul ignore next */ []));
    /**
     * The one variant matching every chosen axis value, once all are chosen.
     *
     * <p>A product with no axes at all — a free-size saree — resolves to its
     * single variant rather than to nothing. Treating "no axes" as "nothing
     * chosen" left the button permanently disabled on every such product: the
     * picker correctly showed no chips, and the page was quietly unbuyable.
     */
    selected = computed(() => {
        const variants = this.detail()?.variants ?? [];
        const picked = this.chosen();
        const codes = this.axes().map(a => a.code);
        if (codes.length === 0)
            return variants.length === 1 ? variants[0] : null;
        if (codes.some(code => !picked[code]))
            return null;
        return variants.find(variant => codes.every(code => variant.axes[code] === picked[code])) ?? null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "selected" }] : /* istanbul ignore next */ []));
    /** Exact authoritative SKU price once a variant is selected; otherwise the style range. */
    displayPrice = computed(() => {
        const selected = this.selected();
        if (!selected)
            return this.detail()?.price ?? null;
        const exact = this.selectedPrice();
        if (!exact || exact.variantId !== selected.id)
            return null;
        return {
            from: exact.sellingPrice,
            to: exact.sellingPrice,
            highestMrp: exact.listPrice,
            currency: exact.currency,
            varies: false,
        };
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "displayPrice" }] : /* istanbul ignore next */ []));
    prompt() {
        const missing = this.axes().filter(a => !this.chosen()[a.code]).map(a => this.label(a.code));
        return missing.length ? `Select ${missing.join(' and ').toLowerCase()}` : 'Add to bag';
    }
    matchesOtherAxes(variant, exceptCode) {
        const picked = this.chosen();
        return Object.entries(picked).every(([code, value]) => code === exceptCode || variant.axes[code] === value);
    }
    constructor() {
        effect(() => { void this.load(this.code()); });
        // Photography follows the chosen colourway; see loadGallery.
        effect(() => { void this.loadGallery(this.selected()?.id ?? null); });
        // Title, description and the Product record a crawler reads.
        effect(() => { this.describe(this.detail()); });
        // The heart button's filled state, and the save-to-list picker's options,
        // depend on these; nothing else on the site currently loads them, and a
        // signed-out visitor has nothing to load.
        if (this.auth.isSignedIn()) {
            void this.wishlist.loadDefault();
            void this.wishlist.loadLists();
        }
        inject(DestroyRef).onDestroy(() => this.linkedData()?.remove());
    }
    async load(code) {
        this.detail.set(null);
        this.error.set(false);
        this.chosen.set({});
        this.selectedPrice.set(null);
        this.similar.set([]);
        this.zoomOpen.set(false);
        this.sizeGuideOpen.set(false);
        this.galleries.clear();
        this.variantPrices.clear();
        try {
            const view = await this.api.detail(code);
            this.detail.set(view);
            this.galleries.set('', view.gallery);
            this.showGallery(view.gallery);
            // Preselect when only one variant can be bought — asking someone to choose
            // from a list of one is a step that exists only to be clicked.
            const sellable = view.variants.filter(v => v.inStock);
            if (sellable.length === 1)
                this.chosen.set({ ...sellable[0].axes });
            // Read before recording: a shopper should not see the page they are on
            // reflected back at them in their own "recently viewed" rail.
            this.recentlyViewed.set(this.recentlyViewedStore.list(view.product.code));
            const ownTile = this.toOwnTile(view);
            if (ownTile)
                this.recentlyViewedStore.record(ownTile);
            void this.loadSimilar(view);
        }
        catch {
            this.error.set(true);
        }
    }
    // ------------------------------------------------------------- discovery
    /** Other products in the same leaf category — how a "similar" rail is built
     * without a merchandiser having to curate one by hand for every SKU. */
    similar = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "similar" }] : /* istanbul ignore next */ []));
    /** What this shopper looked at before landing here, most recent first. */
    recentlyViewed = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "recentlyViewed" }] : /* istanbul ignore next */ []));
    async loadSimilar(view) {
        // The breadcrumb is the trail from root to this product's own category, so
        // its last entry is that category — see DefaultCatalogNavigationService.
        const category = view.breadcrumb.at(-1)?.code;
        if (!category)
            return;
        try {
            const results = await this.search.search({
                q: '', sort: 'relevance', page: 0, filters: {}, category, size: 9,
            });
            this.similar.set(results.hits
                .filter(hit => hit.code !== view.product.code)
                .slice(0, 8)
                .map(hit => hitToTile(hit, this.context.currency())));
        }
        catch {
            // A missing rail is not worth alarming a shopper who came here to buy.
            this.similar.set([]);
        }
    }
    /** The current product, shaped as the tile a rail needs — for recording it
     * as a future "recently viewed" entry on some other page. */
    toOwnTile(view) {
        const image = this.gallery()[0]?.url;
        if (!image || !view.price)
            return null;
        return {
            code: view.product.code,
            name: view.copy?.name ?? view.product.name,
            brand: null,
            imageUrl: image,
            price: view.price,
            swatches: [],
            badge: null,
            rating: view.rating.average,
            reviewCount: view.rating.reviewCount,
        };
    }
    // ---------------------------------------------------------------- gallery
    gallery = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "gallery" }] : /* istanbul ignore next */ []));
    /** Which image the main frame is showing; the thumbnails set it. */
    activeImage = signal(0, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeImage" }] : /* istanbul ignore next */ []));
    /** The image in the main frame, never out of range of the current gallery. */
    activeMedia = computed(() => this.gallery()[this.activeImage()] ?? this.gallery()[0] ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeMedia" }] : /* istanbul ignore next */ []));
    /** Per-variant galleries already fetched, keyed by variant id ('' = product). */
    galleries = new Map();
    variantPrices = new Map();
    /** Guards against a slow response for a colourway the customer left behind. */
    galleryRequest = 0;
    /**
     * Swaps the photography to match the chosen variant.
     *
     * <p>Merchandising attaches images per variant — the teal kurti is
     * photographed in teal — and showing the maroon shot next to a teal chip is
     * how a return gets started. The server resolves this: asking for a variant
     * returns its images, falling back to the product-level set when it has none
     * of its own.
     *
     * <p>Only the gallery is taken from the response. Price, stock and copy on the
     * page are already correct for the whole style, and replacing the view
     * wholesale would flicker the page on every swatch tap.
     */
    async loadGallery(variantId) {
        const view = this.detail();
        if (!view)
            return;
        if (!variantId) {
            this.selectedPrice.set(null);
            const base = this.galleries.get('');
            if (base)
                this.showGallery(base);
            return;
        }
        const cached = this.galleries.get(variantId);
        if (cached && this.variantPrices.has(variantId)) {
            this.showGallery(cached);
            this.selectedPrice.set(this.variantPrices.get(variantId) ?? null);
            return;
        }
        // Clear the previous SKU's amount while the authoritative price is loading;
        // showing it beside a newly selected size would be a cross-SKU pricing bug.
        this.selectedPrice.set(null);
        const token = ++this.galleryRequest;
        try {
            const fresh = await this.api.detail(view.product.code, variantId);
            this.galleries.set(variantId, fresh.gallery);
            this.variantPrices.set(variantId, fresh.selectedPrice);
            // A colour picked while this was in flight owns the gallery now.
            if (token === this.galleryRequest) {
                this.showGallery(fresh.gallery);
                this.selectedPrice.set(fresh.selectedPrice);
            }
        }
        catch {
            // Keep the photography already on screen: a blank frame is worse than a
            // generic one, and nothing here is worth an error message to a shopper.
        }
    }
    showGallery(images) {
        this.gallery.set(images);
        this.activeImage.set(0);
    }
    show(index) {
        this.activeImage.set(index);
    }
    // -------------------------------------------------------------- zoom
    /**
     * Whether the full-size lightbox is open.
     *
     * <p>The frame already shows the 'zoom' rendition — the same one this reuses
     * — but forced into the page's 3:4 box with `object-fit: cover`, which crops
     * most of it away. The lightbox is the only place a shopper can actually see
     * the whole image, which matters most for exactly the detail (an embroidery
     * pattern, a print) that made them want to look closer in the first place.
     */
    zoomOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "zoomOpen" }] : /* istanbul ignore next */ []));
    openZoom() {
        if (this.gallery().length)
            this.zoomOpen.set(true);
    }
    closeZoom() {
        this.zoomOpen.set(false);
    }
    /** Escape closes regardless of what has focus — a shopper who just tapped
     * the image has not necessarily tabbed to a control inside the lightbox. */
    onEscapeKey() {
        this.zoomOpen.set(false);
        this.sizeGuideOpen.set(false);
        this.closeSaveMenu();
    }
    /** A popover closes on an outside click, the same as any menu would. */
    onDocumentClick(event) {
        if (!this.saveMenuOpen())
            return;
        if (!event.target.closest('.save-wrap'))
            this.closeSaveMenu();
    }
    // -------------------------------------------------------------- sizing
    sizeGuideOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "sizeGuideOpen" }] : /* istanbul ignore next */ []));
    /**
     * Whether a size chart means anything for this product.
     *
     * <p>A saree's only size is FREE-SIZE — there is nothing to measure against,
     * and a "Size guide" link on an unstitched length of fabric would send a
     * shopper to a chest-and-waist table that does not apply to what they are
     * looking at.
     */
    showsSizeGuide(axisCode, options) {
        return axisCode === 'size' && !options.every(o => o.value === 'FREE-SIZE');
    }
    openSizeGuide() {
        this.sizeGuideOpen.set(true);
    }
    closeSizeGuide() {
        this.sizeGuideOpen.set(false);
    }
    // ------------------------------------------------------------------- bag
    adding = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "adding" }] : /* istanbul ignore next */ []));
    added = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "added" }] : /* istanbul ignore next */ []));
    addFailed = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "addFailed" }] : /* istanbul ignore next */ []));
    /**
     * Adds the chosen variant to the bag.
     *
     * <p>Confirms in place rather than navigating away. Bouncing a customer to the
     * cart after every add is the single most reliable way to end a browsing
     * session early.
     */
    async addToBag() {
        const variant = this.selected();
        if (!variant?.inStock || this.adding())
            return;
        this.adding.set(true);
        this.addFailed.set(null);
        const ok = await this.cart.add(variant.id, 1);
        this.adding.set(false);
        if (ok) {
            this.added.set(true);
            setTimeout(() => this.added.set(false), 2500);
        }
        else {
            // The store knows why — a sold-out variant reads differently from a
            // network failure, and "something went wrong" tells a customer neither.
            this.addFailed.set(this.cart.error() ?? 'We could not add that to your bag.');
        }
    }
    /** Reads the state the button is in, so the template holds no logic. */
    buttonLabel() {
        if (this.adding())
            return 'Adding\u2026';
        return this.selected() ? 'Add to bag' : this.prompt();
    }
    choose(axisCode, value) {
        this.chosen.update(current => ({ ...current, [axisCode]: value }));
        this.addFailed.set(null);
    }
    // -------------------------------------------------------------- metadata
    /**
     * What a crawler and a shared link see.
     *
     * <p>This page renders on the server so its content can be indexed, which only
     * pays off if the title and description describe the product rather than the
     * application. The JSON-LD is what puts price, availability and rating into a
     * search result — the fields a shopper compares before clicking.
     */
    describe(view) {
        if (!view)
            return;
        const name = view.copy?.name ?? view.product.name;
        const description = view.copy?.summary ?? view.copy?.description ?? name;
        this.title.setTitle(`${name} — Kalā`);
        this.meta.updateTag({ name: 'description', content: description.slice(0, 300) });
        this.meta.updateTag({ property: 'og:title', content: name });
        this.meta.updateTag({ property: 'og:description', content: description.slice(0, 300) });
        this.meta.updateTag({ property: 'og:type', content: 'product' });
        const image = this.gallery()[0]?.url;
        if (image)
            this.meta.updateTag({ property: 'og:image', content: this.absolute(image) });
        this.writeLinkedData(view, name);
    }
    writeLinkedData(view, name) {
        const offer = view.price && {
            '@type': 'Offer',
            price: view.price.from,
            priceCurrency: view.price.currency,
            availability: view.variants.some(v => v.inStock)
                ? 'https://schema.org/InStock'
                : 'https://schema.org/OutOfStock',
        };
        const rating = view.rating.average !== null && view.rating.reviewCount > 0 && {
            '@type': 'AggregateRating',
            ratingValue: view.rating.average,
            reviewCount: view.rating.reviewCount,
        };
        const data = {
            '@context': 'https://schema.org',
            '@type': 'Product',
            name,
            sku: view.product.code,
            ...(view.copy?.description ? { description: view.copy.description } : {}),
            ...(this.gallery().length
                ? { image: this.gallery().map(m => this.absolute(m.url)) } : {}),
            ...(offer ? { offers: offer } : {}),
            ...(rating ? { aggregateRating: rating } : {}),
        };
        // Reuse the element the server rendered rather than appending a second one
        // when the browser takes over.
        let script = this.linkedData();
        if (!script) {
            script = this.document.createElement('script');
            script.id = 'product-ld';
            script.type = 'application/ld+json';
            this.document.head.appendChild(script);
        }
        script.textContent = JSON.stringify(data);
    }
    /**
     * Resolves a media path against the origin serving this page.
     *
     * <p>The rest of the storefront uses the server's relative URLs as they are,
     * and a browser resolves them correctly. A link-preview scraper and a
     * rich-result parser do not: they read the value literally, and `/media/...`
     * points at nothing once it leaves this host. The request carries the origin
     * on the server; `location` does in the browser.
     */
    absolute(url) {
        if (!url.startsWith('/'))
            return url;
        const base = this.request?.url ?? this.document.defaultView?.location.href;
        return base ? new URL(url, base).href : url;
    }
    linkedData() {
        return this.document.getElementById('product-ld');
    }
    // ------------------------------------------------------------------ copy
    /** Fit verdicts are stable codes; the words are ours to change. */
    fitLabel(verdict) {
        switch (verdict) {
            case 'RUNS_SMALL': return 'Most say it runs small';
            case 'RUNS_LARGE': return 'Most say it runs large';
            case 'TRUE_TO_SIZE': return 'Most say it is true to size';
            default: return null;
        }
    }
    /**
     * Jumps to the reviews section without leaving the page.
     *
     * <p>`scrollIntoView` rather than a `#reviews` anchor link: an anchor
     * changes the URL fragment, which puts a stop in the back-button history a
     * shopper never asked for just to glance at what people said about the fit.
     */
    scrollToReviews() {
        this.document.getElementById('reviews')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
    categoryHref(code) {
        return this.context.path('c', code);
    }
    productHref(code) {
        return this.context.path('p', code);
    }
    cartHref() {
        return this.context.path('cart');
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    highestMrp(price) {
        return price.highestMrp && price.highestMrp > price.from ? price.highestMrp : null;
    }
    saving(price) {
        return discountPercent(price.from, price.highestMrp);
    }
    saved(view) {
        return this.wishlist.saved()(view.product.code, this.selected()?.id ?? null);
    }
    // -------------------------------------------------------- save to a list
    saveMenuOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saveMenuOpen" }] : /* istanbul ignore next */ []));
    savingToList = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "savingToList" }] : /* istanbul ignore next */ []));
    creatingList = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "creatingList" }] : /* istanbul ignore next */ []));
    newListName = '';
    wishlists = this.wishlist.lists;
    /** Opens the "save to…" picker rather than saving straight to the default list. */
    openSaveMenu() {
        if (!this.auth.isSignedIn()) {
            location.href = this.context.path('sign-in');
            return;
        }
        this.creatingList.set(false);
        this.saveMenuOpen.set(!this.saveMenuOpen());
    }
    closeSaveMenu() {
        this.saveMenuOpen.set(false);
        this.creatingList.set(false);
    }
    async saveTo(view, list) {
        if (this.savingToList())
            return;
        this.savingToList.set(list.id);
        const variantId = this.selected()?.id ?? null;
        // The default list keeps its own signal (`add`) so the heart button's
        // filled state — checked against that signal, not the picker's list —
        // updates immediately when that is where the customer chose to save.
        if (list.defaultList)
            await this.wishlist.add(view.product.code, variantId);
        else
            await this.wishlist.addToList(list.id, view.product.code, variantId);
        this.savingToList.set(null);
        this.closeSaveMenu();
    }
    startCreateList() {
        this.newListName = '';
        this.creatingList.set(true);
    }
    async submitCreateList(view) {
        const name = this.newListName.trim();
        if (!name)
            return;
        const created = await this.wishlist.createList(name);
        if (created)
            await this.saveTo(view, created);
    }
    /**
     * Turns an internal code into something a customer should read.
     *
     * <p>The overrides exist because the seed vocabulary is American (`color`)
     * while the rest of the storefront copy is British, and because
     * `bottom-wear` capitalised naively reads "Bottom-wear". Codes are data;
     * labels are copy, and they are allowed to differ.
     */
    label(code) {
        const overrides = {
            color: 'Colour',
            size: 'Size',
            'navy-blue': 'Navy blue',
            'off-white': 'Off white',
            // Stored shouty-kebab (unlike the lowercase colour vocabulary) because it
            // came from the size axis's pre-existing seed data — the fallback below
            // would otherwise print "FREE SIZE" in full caps.
            'FREE-SIZE': 'Free Size',
        };
        return overrides[code]
            ?? code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
    }
    static ɵfac = function ProductDetailPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ProductDetailPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: ProductDetailPageComponent, selectors: [["app-product-detail-page"]], hostBindings: function ProductDetailPageComponent_HostBindings(rf, ctx) { if (rf & 1) {
            i0.ɵɵlistener("keydown.escape", function ProductDetailPageComponent_keydown_escape_HostBindingHandler() { return ctx.onEscapeKey(); }, i0.ɵɵresolveDocument)("click", function ProductDetailPageComponent_click_HostBindingHandler($event) { return ctx.onDocumentClick($event); }, i0.ɵɵresolveDocument);
        } }, inputs: { code: [1, "code"] }, decls: 6, vars: 1, consts: [["id", "main", 1, "container"], [1, "missing"], [1, "layout"], ["aria-label", "Breadcrumb", 1, "crumbs"], ["aria-label", "Product images", 1, "gallery"], ["role", "presentation", 1, "ph"], ["role", "dialog", "aria-modal", "true", 1, "lightbox"], [1, "info"], [1, "summary"], ["type", "button", 1, "stars"], [1, "picker"], ["role", "dialog", "aria-modal", "true", "aria-label", "Size guide", 1, "lightbox", "size-guide"], [1, "hint"], [1, "actions"], ["type", "button", 1, "btn", "primary", 3, "click", "disabled"], [1, "save-wrap"], ["type", "button", 1, "btn", "ghost", 3, "click"], ["role", "menu", "aria-label", "Save to a wishlist", 1, "save-menu"], ["role", "status", 1, "confirm"], ["role", "alert", 1, "failure"], ["aria-labelledby", "story-h", 1, "story"], ["aria-labelledby", "specs-h", 1, "specs"], ["aria-labelledby", "ctl-h", 1, "ctl"], ["title", "Similar products", 3, "products"], ["title", "Recently viewed", 3, "products"], [3, "code", "summary", "variantId"], ["aria-current", "page"], [3, "href"], [1, "thumbs"], [1, "frame"], ["type", "button", 1, "zoom-trigger", 3, "click"], ["loading", "eager", "fetchPriority", "high", 3, "variantUrls", "alt", "width", "height"], ["aria-hidden", "true", 1, "zoom-hint"], ["type", "button", 3, "click"], ["alt", "", "width", "80", "height", "107", "decoding", "async", "loading", "lazy", 3, "src"], [1, "visually-hidden"], ["role", "dialog", "aria-modal", "true", 1, "lightbox", 3, "click"], ["type", "button", "aria-label", "Close", 1, "lightbox-close", 3, "click"], ["type", "button", "aria-label", "Previous image", 1, "lightbox-nav", "prev"], [3, "click", "src", "alt"], ["type", "button", "aria-label", "Next image", 1, "lightbox-nav", "next"], ["type", "button", "aria-label", "Previous image", 1, "lightbox-nav", "prev", 3, "click"], ["type", "button", "aria-label", "Next image", 1, "lightbox-nav", "next", 3, "click"], ["type", "button", 1, "stars", 3, "click"], ["aria-hidden", "true"], [1, "count"], [1, "fit"], [1, "price"], [1, "now"], [1, "tax"], [1, "was"], [1, "off"], [1, "picker-head"], ["type", "button", 1, "size-guide-link"], [1, "chips"], [1, "chip", 3, "selected", "out"], ["type", "button", 1, "size-guide-link", 3, "click"], [1, "chip"], ["type", "radio", 3, "change", "name", "value", "disabled", "checked"], ["role", "dialog", "aria-modal", "true", "aria-label", "Size guide", 1, "lightbox", "size-guide", 3, "click"], [1, "guide-card", 3, "click"], [1, "guide-note"], [1, "guide-table-wrap"], [1, "guide-table"], ["scope", "col"], ["scope", "row"], [1, "scarce"], [1, "new-list-form"], [1, "save-menu-title"], ["type", "button", 1, "new-list", 3, "click"], ["aria-hidden", "true", 1, "plus"], ["type", "button", 3, "click", "disabled"], [1, "new-list-form", 3, "ngSubmit"], ["for", "newSaveListName", 1, "visually-hidden"], ["id", "newSaveListName", "type", "text", "name", "newListName", "placeholder", "e.g. Diwali shopping", "required", "", 3, "ngModelChange", "ngModel"], [1, "row"], ["type", "submit", 1, "btn", "btn-sm"], ["type", "button", 1, "link", 3, "click"], ["id", "story-h"], ["id", "specs-h"], ["id", "ctl-h"], [1, "ph", "skeleton"], [1, "lines"], [1, "short"]], template: function ProductDetailPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0);
            i0.ɵɵconditionalCreate(2, ProductDetailPageComponent_Conditional_2_Template, 32, 24)(3, ProductDetailPageComponent_Conditional_3_Template, 2, 0, "p", 1)(4, ProductDetailPageComponent_Conditional_4_Template, 6, 0, "div", 2);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(5, "app-site-footer");
        } if (rf & 2) {
            let tmp_0_0;
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_0_0 = ctx.detail()) ? 2 : ctx.error() ? 3 : 4, tmp_0_0);
        } }, dependencies: [FormsModule, i1.ɵNgNoValidate, i1.DefaultValueAccessor, i1.NgControlStatus, i1.NgControlStatusGroup, i1.RequiredValidator, i1.NgModel, i1.NgForm, SiteHeaderComponent, SiteFooterComponent, ProductReviewsComponent,
            ProductRailComponent, ResponsiveMediaComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-8); padding-block: var(--%NS%s-8);\n          grid-template-columns: 1fr; }\n@media (min-width: 900px) { .layout[_ngcontent-%COMP%] { grid-template-columns: 1.1fr 1fr; gap: var(--%NS%s-12); } }\n\n\n\n\n\n.gallery[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); align-content: start; }\n@media (min-width: 600px) {\n  .gallery[_ngcontent-%COMP%] { grid-template-columns: 88px 1fr; align-items: start; }\n}\n.frame[_ngcontent-%COMP%] { margin: 0; }\n.zoom-trigger[_ngcontent-%COMP%] { position: relative; display: block; width: 100%; padding: 0;\n                border: 0; background: none; cursor: zoom-in; }\n.zoom-trigger[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { width: 100%; height: auto; aspect-ratio: 3 / 4; object-fit: cover;\n                     background: var(--%NS%c-surface-deep); display: block; }\n\n\n.zoom-hint[_ngcontent-%COMP%] { position: absolute; right: var(--%NS%s-3); bottom: var(--%NS%s-3);\n             width: 36px; height: 36px; display: grid; place-items: center;\n             font-size: 1.2rem; color: #fff; background: rgba(0, 0, 0, 0.45);\n             border-radius: 50%; pointer-events: none; }\n.zoom-trigger[_ngcontent-%COMP%]:hover   .zoom-hint[_ngcontent-%COMP%], \n.zoom-trigger[_ngcontent-%COMP%]:focus-visible   .zoom-hint[_ngcontent-%COMP%] { background: var(--%NS%c-accent); }\n.zoom-trigger[_ngcontent-%COMP%]:focus-visible { outline: 2px solid var(--%NS%c-accent); outline-offset: 2px; }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   lightbox\n.lightbox[_ngcontent-%COMP%] {\n  position: fixed; inset: 0; z-index: 100;\n  display: flex; align-items: center; justify-content: center;\n  background: rgba(20, 16, 14, 0.92);\n  padding: var(--%NS%s-6);\n}\n.lightbox[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] {\n  max-width: min(92vw, 1100px); max-height: 88vh;\n  width: auto; height: auto;\n  object-fit: contain;\n  cursor: default;\n}\n.lightbox-close[_ngcontent-%COMP%] {\n  position: absolute; top: var(--%NS%s-4); right: var(--%NS%s-4);\n  width: 40px; height: 40px; display: grid; place-items: center;\n  font-size: 1.1rem; color: #fff; background: rgba(255, 255, 255, 0.12);\n  border: 0; border-radius: 50%; cursor: pointer;\n}\n.lightbox-close[_ngcontent-%COMP%]:hover { background: rgba(255, 255, 255, 0.24); }\n.lightbox-nav[_ngcontent-%COMP%] {\n  position: absolute; top: 50%; transform: translateY(-50%);\n  width: 48px; height: 48px; display: grid; place-items: center;\n  font-size: 2rem; line-height: 1; color: #fff;\n  background: rgba(255, 255, 255, 0.12); border: 0; border-radius: 50%;\n  cursor: pointer;\n}\n.lightbox-nav[_ngcontent-%COMP%]:hover { background: rgba(255, 255, 255, 0.24); }\n.lightbox-nav.prev[_ngcontent-%COMP%] { left: var(--%NS%s-4); }\n.lightbox-nav.next[_ngcontent-%COMP%] { right: var(--%NS%s-4); }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------[_ngcontent-%COMP%]   size[_ngcontent-%COMP%]   guide\n//[_ngcontent-%COMP%]   Shares[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   dark[_ngcontent-%COMP%]   backdrop[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   close[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]   with[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   image[_ngcontent-%COMP%]   lightbox[_ngcontent-%COMP%], but[_ngcontent-%COMP%]   the\n//[_ngcontent-%COMP%]   content[_ngcontent-%COMP%]   itself[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   light[_ngcontent-%COMP%]   card[_ngcontent-%COMP%]   \u2014[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   measurement[_ngcontent-%COMP%]   table[_ngcontent-%COMP%]   read[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   length[_ngcontent-%COMP%]   wants\n//[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   page's[_ngcontent-%COMP%]   own[_ngcontent-%COMP%]   contrast,[_ngcontent-%COMP%]   not[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   photo[_ngcontent-%COMP%]   viewer's.\n.guide-card[_ngcontent-%COMP%] {\n  background: var(--%NS%c-surface); color: var(--%NS%c-ink);\n  padding: var(--%NS%s-8); border-radius: var(--%NS%radius);\n  max-width: min(92vw, 560px); max-height: 88vh; overflow-y: auto;\n  cursor: default;\n}\n.guide-card[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-xl);\n                 font-weight: var(--%NS%w-regular); margin-bottom: var(--%NS%s-2); }\n.guide-note[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); max-width: 42ch;\n              margin-bottom: var(--%NS%s-6); }\n.guide-table-wrap[_ngcontent-%COMP%] { overflow-x: auto; }\n.guide-table[_ngcontent-%COMP%] { width: 100%; border-collapse: collapse; font-size: var(--%NS%t-sm);\n               font-variant-numeric: tabular-nums; }\n.guide-table[_ngcontent-%COMP%]   th[_ngcontent-%COMP%], .guide-table[_ngcontent-%COMP%]   td[_ngcontent-%COMP%] { padding: var(--%NS%s-3) var(--%NS%s-4); text-align: end;\n                                    border-bottom: 1px solid var(--%NS%c-border); }\n.guide-table[_ngcontent-%COMP%]   th[scope='row'][_ngcontent-%COMP%] { text-align: start; font-weight: var(--%NS%w-semibold); }\n.guide-table[_ngcontent-%COMP%]   thead[_ngcontent-%COMP%]   th[_ngcontent-%COMP%] { text-align: end; font-size: var(--%NS%t-xs); text-transform: uppercase;\n                         letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n                         font-weight: var(--%NS%w-regular); }\n.guide-table[_ngcontent-%COMP%]   thead[_ngcontent-%COMP%]   th[_ngcontent-%COMP%]:first-child { text-align: start; }\n@media (prefers-reduced-motion: no-preference) {\n  .lightbox[_ngcontent-%COMP%] { animation: _ngcontent-%COMP%_lightbox-in 0.15s ease-out; }\n}\n@keyframes _ngcontent-%COMP%_lightbox-in {\n  from { opacity: 0; }\n  to { opacity: 1; }\n}\n\n.thumbs[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); list-style: none;\n          margin: 0; padding: 0; }\n.thumbs[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { padding: 0; border: 1px solid transparent; background: none;\n                 cursor: pointer; display: block; line-height: 0; }\n.thumbs[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { width: 64px; height: auto; aspect-ratio: 3 / 4; object-fit: cover;\n              background: var(--%NS%c-surface-deep); }\n.thumbs[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-border-strong); }\n.thumbs[_ngcontent-%COMP%]   button.on[_ngcontent-%COMP%] { border-color: var(--%NS%c-accent); }\n.thumbs[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:focus-visible { outline: 2px solid var(--%NS%c-accent); outline-offset: 2px; }\n@media (min-width: 600px) {\n  \n  .thumbs[_ngcontent-%COMP%] { flex-direction: column; }\n  .thumbs[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { width: 100%; }\n}\n.ph[_ngcontent-%COMP%] { aspect-ratio: 3 / 4; background: var(--%NS%c-surface-deep); }\n.skeleton[_ngcontent-%COMP%] { animation: none; }\n.lines[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); align-content: start; padding-top: var(--%NS%s-4); }\n.lines[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { height: 14px; background: var(--%NS%c-surface-deep); }\n.lines[_ngcontent-%COMP%]   .short[_ngcontent-%COMP%] { width: 40%; }\n\n.info[_ngcontent-%COMP%] { align-content: start; display: grid; gap: var(--%NS%s-4); }\nh1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl); font-weight: var(--%NS%w-regular);\n     line-height: 1.2; }\n\n.price[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-3); flex-wrap: wrap; }\n.now[_ngcontent-%COMP%] { font-size: var(--%NS%t-xl); font-weight: var(--%NS%w-semibold); }\n.was[_ngcontent-%COMP%] { color: var(--%NS%c-price-was); text-decoration: line-through; }\n.off[_ngcontent-%COMP%] { color: var(--%NS%c-discount); font-weight: var(--%NS%w-medium); }\n.tax[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: calc(var(--%NS%s-3) * -1); }\n\n.picker[_ngcontent-%COMP%] { border: 0; padding: 0; margin: 0; }\n.picker-head[_ngcontent-%COMP%] { display: flex; align-items: baseline; justify-content: space-between;\n               margin-bottom: var(--%NS%s-3); }\nlegend[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n         letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n         padding: 0; }\n.size-guide-link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; padding: 0;\n                    font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft);\n                    text-decoration: underline; text-underline-offset: 3px; }\n.size-guide-link[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.chips[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); }\n.chip[_ngcontent-%COMP%] { position: relative; cursor: pointer; }\n.chip[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { position: absolute; opacity: 0; inset: 0; cursor: pointer; }\n.chip[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { display: grid; place-items: center; min-width: 46px; padding: var(--%NS%s-3);\n             border: 1px solid var(--%NS%c-border-strong); font-size: var(--%NS%t-sm); }\n.chip[_ngcontent-%COMP%]:hover   span[_ngcontent-%COMP%] { border-color: var(--%NS%c-ink); }\n.chip.selected[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent);\n                      box-shadow: inset 0 0 0 1px var(--%NS%c-accent); }\n\n.chip.out[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); border-style: dashed;\n                 background: repeating-linear-gradient(135deg, transparent 0 6px,\n                             var(--%NS%c-surface-deep) 6px 7px); cursor: not-allowed; }\n.chip[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:focus-visible    + span[_ngcontent-%COMP%] { outline: 2px solid var(--%NS%c-accent); outline-offset: 2px; }\n.scarce[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-urgent); margin-top: var(--%NS%s-3); }\n.hint[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-3); }\n\n.actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); flex-wrap: wrap; margin-top: var(--%NS%s-2); }\n.btn[_ngcontent-%COMP%] { flex: 1; min-width: 150px; border: 0; cursor: pointer; padding: var(--%NS%s-4);\n       font-size: var(--%NS%t-xs); text-transform: uppercase;\n       letter-spacing: var(--%NS%track-wide); }\n.primary[_ngcontent-%COMP%] { background: var(--%NS%c-accent); color: #fff; }\n.primary[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.primary[_ngcontent-%COMP%]:disabled { opacity: 0.5; cursor: default; }\n.ghost[_ngcontent-%COMP%] { background: transparent; color: var(--%NS%c-ink);\n         border: 1px solid var(--%NS%c-border-strong); }\n.ghost[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-sunk); }\n\n.confirm[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }\n.confirm[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }\n.failure[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-urgent); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------[_ngcontent-%COMP%]   save-to-list[_ngcontent-%COMP%]   menu\n.save-wrap[_ngcontent-%COMP%] { position: relative; flex: 1; min-width: 150px; }\n.save-wrap[_ngcontent-%COMP%]   .btn[_ngcontent-%COMP%] { width: 100%; min-width: 0; }\n\n.save-menu[_ngcontent-%COMP%] { position: absolute; top: calc(100% + var(--%NS%s-2)); inset-inline-end: 0; z-index: 20;\n             background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n             box-shadow: var(--%NS%shadow); min-width: 220px; padding: var(--%NS%s-3); }\n.save-menu-title[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n                    color: var(--%NS%c-ink-muted); margin: 0 0 var(--%NS%s-2); padding: 0 var(--%NS%s-2); }\n.save-menu[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; max-height: 220px; overflow-y: auto; }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n                        gap: var(--%NS%s-3); width: 100%; text-align: start; background: none; border: 0;\n                        cursor: pointer; font: inherit; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink);\n                        padding: var(--%NS%s-2); text-transform: none; letter-spacing: normal; }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-surface-warm); }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.save-menu[_ngcontent-%COMP%]   .count[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.new-list[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); width: 100%; background: none;\n            border: 0; border-top: 1px solid var(--%NS%c-border); cursor: pointer; font: inherit;\n            font-size: var(--%NS%t-sm); color: var(--%NS%c-accent); padding: var(--%NS%s-3) var(--%NS%s-2) 0;\n            margin-top: var(--%NS%s-2); text-transform: none; letter-spacing: normal; }\n.new-list[_ngcontent-%COMP%]   .plus[_ngcontent-%COMP%] { font-size: var(--%NS%t-lg); line-height: 1; }\n\n.new-list-form[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); padding: var(--%NS%s-1); }\n.new-list-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-sm); padding: var(--%NS%s-2) var(--%NS%s-3);\n                        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n                        text-transform: none; letter-spacing: normal; }\n.new-list-form[_ngcontent-%COMP%]   .row[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); }\n.new-list-form[_ngcontent-%COMP%]   .btn-sm[_ngcontent-%COMP%] { flex: none; min-width: 0; padding: var(--%NS%s-2) var(--%NS%s-4);\n                          background: var(--%NS%c-accent); color: #fff; }\n.new-list-form[_ngcontent-%COMP%]   .link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font-size: var(--%NS%t-xs);\n                        color: var(--%NS%c-ink-muted); text-decoration: underline;\n                        text-underline-offset: 2px; padding: 0; text-transform: none; }\n\n.specs[_ngcontent-%COMP%] { margin-top: var(--%NS%s-6); padding-top: var(--%NS%s-6);\n         border-top: 1px solid var(--%NS%c-border); }\n.specs[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n            letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n            margin-bottom: var(--%NS%s-4); }\ndl[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr; gap: var(--%NS%s-2) var(--%NS%s-6);\n     font-size: var(--%NS%t-sm); }\ndt[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\ndd[_ngcontent-%COMP%] { margin: 0; }\n.missing[_ngcontent-%COMP%] { padding-block: var(--%NS%s-16); text-align: center; color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   breadcrumb\n.crumbs[_ngcontent-%COMP%] { padding-block: var(--%NS%s-5) var(--%NS%s-2); }\n.crumbs[_ngcontent-%COMP%]   ol[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); list-style: none;\n             margin: 0; padding: 0; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before { content: '\u203A'; margin-inline-end: var(--%NS%s-2);\n                          color: var(--%NS%c-border-strong); }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); text-decoration: none; }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); text-decoration: underline; }\n.crumbs[_ngcontent-%COMP%]   [aria-current][_ngcontent-%COMP%] { color: var(--%NS%c-ink); }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   copy\n.summary[_ngcontent-%COMP%] { margin-top: var(--%NS%s-3); font-size: var(--%NS%t-base); color: var(--%NS%c-ink-soft);\n           max-width: 52ch; }\n.story[_ngcontent-%COMP%] { margin-top: var(--%NS%s-8); padding-top: var(--%NS%s-6);\n         border-top: 1px solid var(--%NS%c-border); }\n.story[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n            letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n            margin-bottom: var(--%NS%s-3); }\n.story[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); line-height: 1.75; color: var(--%NS%c-ink-soft);\n           max-width: 62ch; }\n\n//[_ngcontent-%COMP%]   ----------------------------------------------------------------[_ngcontent-%COMP%]   rating\n.stars[_ngcontent-%COMP%] { display: flex; align-items: baseline; flex-wrap: wrap; gap: var(--%NS%s-2);\n         margin-top: var(--%NS%s-3); font-size: var(--%NS%t-sm); font-family: inherit;\n         color: inherit; background: none; border: 0; padding: 0; cursor: pointer; }\n.stars[_ngcontent-%COMP%]   .count[_ngcontent-%COMP%] { text-decoration: underline; text-underline-offset: 3px;\n                text-decoration-color: transparent; transition: text-decoration-color 0.15s; }\n.stars[_ngcontent-%COMP%]:hover   .count[_ngcontent-%COMP%], .stars[_ngcontent-%COMP%]:focus-visible   .count[_ngcontent-%COMP%] { text-decoration-color: currentColor; }\n.stars[_ngcontent-%COMP%]:focus-visible { outline: 2px solid var(--%NS%c-accent); outline-offset: 2px; }\n.stars[_ngcontent-%COMP%]   span[aria-hidden][_ngcontent-%COMP%] { color: var(--%NS%c-gold); }\n.stars[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); }\n.stars[_ngcontent-%COMP%]   .count[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n.stars[_ngcontent-%COMP%]   .fit[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); border-inline-start: 1px solid var(--%NS%c-border);\n              padding-inline-start: var(--%NS%s-3); margin-inline-start: var(--%NS%s-1); }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------[_ngcontent-%COMP%]   complete[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   look\n.ctl[_ngcontent-%COMP%] { margin-top: var(--%NS%s-6); padding-top: var(--%NS%s-6);\n       border-top: 1px solid var(--%NS%c-border); }\n.ctl[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n          letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n          margin-bottom: var(--%NS%s-3); }\n.ctl[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-3); list-style: none;\n          margin: 0; padding: 0; font-size: var(--%NS%t-sm); }\n.ctl[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); }\n.ctl[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ProductDetailPageComponent, [{
        type: Component,
        args: [{ selector: 'app-product-detail-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent, ProductReviewsComponent,
                    ProductRailComponent, ResponsiveMediaComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  @if (detail(); as view) {\n    @if (view.breadcrumb.length) {\n      <nav class=\"crumbs\" aria-label=\"Breadcrumb\">\n        <ol>\n          @for (node of view.breadcrumb; track node.code) {\n            <li><a [href]=\"categoryHref(node.code)\">{{ node.name }}</a></li>\n          }\n          <li aria-current=\"page\">{{ view.copy?.name ?? view.product.name }}</li>\n        </ol>\n      </nav>\n    }\n\n    <div class=\"layout\">\n      <section class=\"gallery\" aria-label=\"Product images\">\n        @if (activeMedia(); as image) {\n          @if (gallery().length > 1) {\n            <ul class=\"thumbs\">\n              @for (shot of gallery(); track shot.mediaId; let i = $index) {\n                <li>\n                  <button type=\"button\" [class.on]=\"i === activeImage()\"\n                          [attr.aria-current]=\"i === activeImage() ? 'true' : null\"\n                          (click)=\"show(i)\">\n                    <img [src]=\"shot.url\" alt=\"\" width=\"80\" height=\"107\"\n                         decoding=\"async\" loading=\"lazy\">\n                    <span class=\"visually-hidden\">Show image {{ i + 1 }}</span>\n                  </button>\n                </li>\n              }\n            </ul>\n          }\n\n          <figure class=\"frame\">\n            <!-- The hero loads eagerly: it is this page's largest paint, and\n                 deferring the one image the customer came to see costs more than\n                 it saves. -->\n            <button type=\"button\" class=\"zoom-trigger\" (click)=\"openZoom()\"\n                    [attr.aria-label]=\"'View larger image of ' + (view.copy?.name ?? view.product.name)\">\n              <app-responsive-media [variantUrls]=\"image.variantUrls\"\n                   [alt]=\"view.copy?.name ?? view.product.name\"\n                   [width]=\"image.width ?? 720\" [height]=\"image.height ?? 960\"\n                   loading=\"eager\" fetchPriority=\"high\" />\n              <span class=\"zoom-hint\" aria-hidden=\"true\">\u2295</span>\n            </button>\n          </figure>\n        } @else {\n          <div class=\"ph\" role=\"presentation\"></div>\n        }\n      </section>\n\n      @if (zoomOpen() && activeMedia(); as zoomed) {\n        <div class=\"lightbox\" role=\"dialog\" aria-modal=\"true\"\n             [attr.aria-label]=\"(view.copy?.name ?? view.product.name) + ', full size'\"\n             (click)=\"closeZoom()\">\n          <button type=\"button\" class=\"lightbox-close\" (click)=\"closeZoom()\" aria-label=\"Close\">\u2715</button>\n\n          @if (gallery().length > 1) {\n            <button type=\"button\" class=\"lightbox-nav prev\" aria-label=\"Previous image\"\n                    (click)=\"$event.stopPropagation(); show((activeImage() - 1 + gallery().length) % gallery().length)\">\u2039</button>\n          }\n\n          <img [src]=\"zoomed.url\" [alt]=\"view.copy?.name ?? view.product.name\"\n               (click)=\"$event.stopPropagation()\">\n\n          @if (gallery().length > 1) {\n            <button type=\"button\" class=\"lightbox-nav next\" aria-label=\"Next image\"\n                    (click)=\"$event.stopPropagation(); show((activeImage() + 1) % gallery().length)\">\u203A</button>\n          }\n        </div>\n      }\n\n      <section class=\"info\">\n        <h1>{{ view.copy?.name ?? view.product.name }}</h1>\n\n        @if (view.copy?.summary; as summary) {\n          <p class=\"summary\">{{ summary }}</p>\n        }\n\n        @if (view.rating.reviewCount > 0) {\n          <!-- A button, not a link: it jumps within this same page rather\n               than navigating anywhere, which is what a shopper expects when\n               they tap a rating to see what people actually said. -->\n          <button type=\"button\" class=\"stars\" (click)=\"scrollToReviews()\">\n            <span aria-hidden=\"true\">\u2605</span>\n            <strong>{{ view.rating.average }}</strong>\n            <span class=\"count\">{{ view.rating.reviewCount }}\n              {{ view.rating.reviewCount === 1 ? 'review' : 'reviews' }}</span>\n            @if (fitLabel(view.rating.fitVerdict); as fit) {\n              <!-- The single most useful line on an apparel page: it tells the\n                   next shopper which size to order. -->\n              <span class=\"fit\">{{ fit }}</span>\n            }\n          </button>\n        }\n\n        @if (displayPrice(); as price) {\n          <p class=\"price\">\n            <span class=\"now\">{{ money(price.from) }}</span>\n            @if (highestMrp(price); as mrp) {\n              <span class=\"was\">{{ money(mrp) }}</span>\n              <span class=\"off\">{{ saving(price) }}% off</span>\n            }\n          </p>\n          <p class=\"tax\">Inclusive of all taxes</p>\n        }\n\n        @for (axis of axes(); track axis.code) {\n          <fieldset class=\"picker\">\n            <div class=\"picker-head\">\n              <legend>{{ label(axis.code) }}</legend>\n              @if (showsSizeGuide(axis.code, axis.options)) {\n                <button type=\"button\" class=\"size-guide-link\" (click)=\"openSizeGuide()\">Size guide</button>\n              }\n            </div>\n            <div class=\"chips\">\n              @for (option of axis.options; track option.value) {\n                <label class=\"chip\"\n                       [class.selected]=\"chosen()[axis.code] === option.value\"\n                       [class.out]=\"!option.inStock\">\n                  <input type=\"radio\" [name]=\"axis.code\" [value]=\"option.value\"\n                         [disabled]=\"!option.inStock\"\n                         [checked]=\"chosen()[axis.code] === option.value\"\n                         (change)=\"choose(axis.code, option.value)\">\n                  <span>{{ label(option.value) }}</span>\n                </label>\n              }\n            </div>\n          </fieldset>\n        }\n\n        @if (sizeGuideOpen()) {\n          <div class=\"lightbox size-guide\" role=\"dialog\" aria-modal=\"true\"\n               aria-label=\"Size guide\" (click)=\"closeSizeGuide()\">\n            <button type=\"button\" class=\"lightbox-close\" (click)=\"closeSizeGuide()\" aria-label=\"Close\">\u2715</button>\n            <div class=\"guide-card\" (click)=\"$event.stopPropagation()\">\n              <h2>Size guide</h2>\n              <p class=\"guide-note\">Measurements in inches, taken flat and doubled. When between two sizes, size up for a relaxed fit.</p>\n              <div class=\"guide-table-wrap\">\n                <table class=\"guide-table\">\n                  <thead>\n                    <tr>\n                      <th scope=\"col\">Size</th>\n                      <th scope=\"col\">Chest</th>\n                      <th scope=\"col\">Waist</th>\n                      <th scope=\"col\">Hip</th>\n                      <th scope=\"col\">Length</th>\n                    </tr>\n                  </thead>\n                  <tbody>\n                    <tr><th scope=\"row\">S</th><td>36</td><td>30</td><td>38</td><td>42</td></tr>\n                    <tr><th scope=\"row\">M</th><td>38</td><td>32</td><td>40</td><td>43</td></tr>\n                    <tr><th scope=\"row\">L</th><td>40</td><td>34</td><td>42</td><td>44</td></tr>\n                    <tr><th scope=\"row\">XL</th><td>42</td><td>36</td><td>44</td><td>45</td></tr>\n                    <tr><th scope=\"row\">XXL</th><td>44</td><td>38</td><td>46</td><td>46</td></tr>\n                  </tbody>\n                </table>\n              </div>\n            </div>\n          </div>\n        }\n\n        @if (selected(); as variant) {\n          @if (variant.available > 0 && variant.available <= 3) {\n            <!-- A real number, not a vague \"hurry\": it is true, and it is the\n                 only version a customer can act on. -->\n            <p class=\"scarce\">Only {{ variant.available }} left</p>\n          }\n        } @else if (axes().length) {\n          <p class=\"hint\">{{ prompt() }}</p>\n        }\n\n        <div class=\"actions\">\n          <button type=\"button\" class=\"btn primary\" (click)=\"addToBag()\"\n                  [disabled]=\"!selected()?.inStock || !selectedPrice() || adding()\">\n            {{ buttonLabel() }}\n          </button>\n\n          <div class=\"save-wrap\">\n            <button type=\"button\" class=\"btn ghost\" [attr.aria-expanded]=\"saveMenuOpen()\"\n                    (click)=\"openSaveMenu()\">\n              {{ saved(view) ? '\u2665 Saved' : '\u2661 Save' }}\n            </button>\n\n            @if (saveMenuOpen()) {\n              <div class=\"save-menu\" role=\"menu\" aria-label=\"Save to a wishlist\">\n                @if (!creatingList()) {\n                  <p class=\"save-menu-title\">Save to&hellip;</p>\n                  <ul>\n                    @for (list of wishlists(); track list.id) {\n                      <li>\n                        <button type=\"button\" [disabled]=\"savingToList() === list.id\"\n                                (click)=\"saveTo(view, list)\">\n                          <span>{{ list.name }}</span>\n                          <span class=\"count\">{{ list.itemCount }}</span>\n                        </button>\n                      </li>\n                    }\n                  </ul>\n                  <button type=\"button\" class=\"new-list\" (click)=\"startCreateList()\">\n                    <span class=\"plus\" aria-hidden=\"true\">+</span> Create new list\n                  </button>\n                } @else {\n                  <form class=\"new-list-form\" (ngSubmit)=\"submitCreateList(view)\">\n                    <label class=\"visually-hidden\" for=\"newSaveListName\">New list name</label>\n                    <input id=\"newSaveListName\" type=\"text\" [(ngModel)]=\"newListName\"\n                           name=\"newListName\" placeholder=\"e.g. Diwali shopping\" required>\n                    <div class=\"row\">\n                      <button type=\"submit\" class=\"btn btn-sm\">Save here</button>\n                      <button type=\"button\" class=\"link\" (click)=\"creatingList.set(false)\">Back</button>\n                    </div>\n                  </form>\n                }\n              </div>\n            }\n          </div>\n        </div>\n\n        <!-- Confirmed here rather than by navigating to the bag: a customer who\n             is still choosing should not be moved off the page. -->\n        @if (added()) {\n          <p class=\"confirm\" role=\"status\">\n            Added to your bag. <a [href]=\"cartHref()\">View bag</a>\n          </p>\n        }\n        @if (addFailed(); as failure) {\n          <p class=\"failure\" role=\"alert\">{{ failure }}</p>\n        }\n\n        @if (view.copy?.description; as description) {\n          <section class=\"story\" aria-labelledby=\"story-h\">\n            <h2 id=\"story-h\">About this piece</h2>\n            <p>{{ description }}</p>\n          </section>\n        }\n\n        @if (view.attributes.length) {\n          <section class=\"specs\" aria-labelledby=\"specs-h\">\n            <h2 id=\"specs-h\">Product details</h2>\n            <dl>\n              @for (attribute of view.attributes; track attribute.code) {\n                <!-- The server's label, not a prettified code: it is translated,\n                     and a merchandiser can change it without a deploy. -->\n                <dt>{{ attribute.name }}</dt>\n                <dd>{{ attribute.values.join(', ') }}{{ attribute.unit ? ' ' + attribute.unit : '' }}</dd>\n              }\n            </dl>\n          </section>\n        }\n\n        @if (view.completeTheLook.length) {\n          <section class=\"ctl\" aria-labelledby=\"ctl-h\">\n            <h2 id=\"ctl-h\">Complete the look</h2>\n            <ul>\n              @for (item of view.completeTheLook; track item.code) {\n                <li><a [href]=\"productHref(item.code)\">{{ item.name }}</a></li>\n              }\n            </ul>\n          </section>\n        }\n      </section>\n    </div>\n\n    <app-product-rail title=\"Similar products\" [products]=\"similar()\" />\n    <app-product-rail title=\"Recently viewed\" [products]=\"recentlyViewed()\" />\n\n    <!-- Full width, below the fold: the buying decision is made in the column\n         above, and the reviews are what settles it when it is not. -->\n    <app-product-reviews [code]=\"view.product.code\" [summary]=\"view.rating\"\n                         [variantId]=\"selected()?.id ?? null\" />\n  } @else if (error()) {\n    <p class=\"missing\">We could not find that product.</p>\n  } @else {\n    <div class=\"layout\">\n      <div class=\"ph skeleton\"></div>\n      <div class=\"lines\">\n        <span></span><span></span><span class=\"short\"></span>\n      </div>\n    </div>\n  }\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.layout { display: grid; gap: var(--s-8); padding-block: var(--s-8);\n          grid-template-columns: 1fr; }\n@media (min-width: 900px) { .layout { grid-template-columns: 1.1fr 1fr; gap: var(--s-12); } }\n\n/* Mobile-first: hero on top, alternates as a scrolling row beneath it \u2014 a\n   vertical rail would eat too much width on a phone. From 600px there is\n   room to run the rail down the left of the hero instead, which is what a\n   shopper on a larger screen expects. */\n.gallery { display: grid; gap: var(--s-3); align-content: start; }\n@media (min-width: 600px) {\n  .gallery { grid-template-columns: 88px 1fr; align-items: start; }\n}\n.frame { margin: 0; }\n.zoom-trigger { position: relative; display: block; width: 100%; padding: 0;\n                border: 0; background: none; cursor: zoom-in; }\n.zoom-trigger img { width: 100%; height: auto; aspect-ratio: 3 / 4; object-fit: cover;\n                     background: var(--c-surface-deep); display: block; }\n/* A visible affordance, not a hover-only one \u2014 the primary shopper on this\n   storefront is on a touchscreen, which has no hover to reveal it. */\n.zoom-hint { position: absolute; right: var(--s-3); bottom: var(--s-3);\n             width: 36px; height: 36px; display: grid; place-items: center;\n             font-size: 1.2rem; color: #fff; background: rgba(0, 0, 0, 0.45);\n             border-radius: 50%; pointer-events: none; }\n.zoom-trigger:hover .zoom-hint,\n.zoom-trigger:focus-visible .zoom-hint { background: var(--c-accent); }\n.zoom-trigger:focus-visible { outline: 2px solid var(--c-accent); outline-offset: 2px; }\n\n// ------------------------------------------------------------- lightbox\n.lightbox {\n  position: fixed; inset: 0; z-index: 100;\n  display: flex; align-items: center; justify-content: center;\n  background: rgba(20, 16, 14, 0.92);\n  padding: var(--s-6);\n}\n.lightbox img {\n  max-width: min(92vw, 1100px); max-height: 88vh;\n  width: auto; height: auto;\n  object-fit: contain;\n  cursor: default;\n}\n.lightbox-close {\n  position: absolute; top: var(--s-4); right: var(--s-4);\n  width: 40px; height: 40px; display: grid; place-items: center;\n  font-size: 1.1rem; color: #fff; background: rgba(255, 255, 255, 0.12);\n  border: 0; border-radius: 50%; cursor: pointer;\n}\n.lightbox-close:hover { background: rgba(255, 255, 255, 0.24); }\n.lightbox-nav {\n  position: absolute; top: 50%; transform: translateY(-50%);\n  width: 48px; height: 48px; display: grid; place-items: center;\n  font-size: 2rem; line-height: 1; color: #fff;\n  background: rgba(255, 255, 255, 0.12); border: 0; border-radius: 50%;\n  cursor: pointer;\n}\n.lightbox-nav:hover { background: rgba(255, 255, 255, 0.24); }\n.lightbox-nav.prev { left: var(--s-4); }\n.lightbox-nav.next { right: var(--s-4); }\n\n// ------------------------------------------------------------ size guide\n// Shares the dark backdrop and close button with the image lightbox, but the\n// content itself is a light card \u2014 a measurement table read at length wants\n// the page's own contrast, not a photo viewer's.\n.guide-card {\n  background: var(--c-surface); color: var(--c-ink);\n  padding: var(--s-8); border-radius: var(--radius);\n  max-width: min(92vw, 560px); max-height: 88vh; overflow-y: auto;\n  cursor: default;\n}\n.guide-card h2 { font-family: var(--f-display); font-size: var(--t-xl);\n                 font-weight: var(--w-regular); margin-bottom: var(--s-2); }\n.guide-note { font-size: var(--t-sm); color: var(--c-ink-soft); max-width: 42ch;\n              margin-bottom: var(--s-6); }\n.guide-table-wrap { overflow-x: auto; }\n.guide-table { width: 100%; border-collapse: collapse; font-size: var(--t-sm);\n               font-variant-numeric: tabular-nums; }\n.guide-table th, .guide-table td { padding: var(--s-3) var(--s-4); text-align: end;\n                                    border-bottom: 1px solid var(--c-border); }\n.guide-table th[scope='row'] { text-align: start; font-weight: var(--w-semibold); }\n.guide-table thead th { text-align: end; font-size: var(--t-xs); text-transform: uppercase;\n                         letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n                         font-weight: var(--w-regular); }\n.guide-table thead th:first-child { text-align: start; }\n@media (prefers-reduced-motion: no-preference) {\n  .lightbox { animation: lightbox-in 0.15s ease-out; }\n}\n@keyframes lightbox-in {\n  from { opacity: 0; }\n  to { opacity: 1; }\n}\n\n.thumbs { display: flex; flex-wrap: wrap; gap: var(--s-2); list-style: none;\n          margin: 0; padding: 0; }\n.thumbs button { padding: 0; border: 1px solid transparent; background: none;\n                 cursor: pointer; display: block; line-height: 0; }\n.thumbs img { width: 64px; height: auto; aspect-ratio: 3 / 4; object-fit: cover;\n              background: var(--c-surface-deep); }\n.thumbs button:hover { border-color: var(--c-border-strong); }\n.thumbs button.on { border-color: var(--c-accent); }\n.thumbs button:focus-visible { outline: 2px solid var(--c-accent); outline-offset: 2px; }\n@media (min-width: 600px) {\n  /* A column instead of a wrapping row, and full-width thumbs to fill the rail. */\n  .thumbs { flex-direction: column; }\n  .thumbs img { width: 100%; }\n}\n.ph { aspect-ratio: 3 / 4; background: var(--c-surface-deep); }\n.skeleton { animation: none; }\n.lines { display: grid; gap: var(--s-3); align-content: start; padding-top: var(--s-4); }\n.lines span { height: 14px; background: var(--c-surface-deep); }\n.lines .short { width: 40%; }\n\n.info { align-content: start; display: grid; gap: var(--s-4); }\nh1 { font-family: var(--f-display); font-size: var(--t-2xl); font-weight: var(--w-regular);\n     line-height: 1.2; }\n\n.price { display: flex; align-items: baseline; gap: var(--s-3); flex-wrap: wrap; }\n.now { font-size: var(--t-xl); font-weight: var(--w-semibold); }\n.was { color: var(--c-price-was); text-decoration: line-through; }\n.off { color: var(--c-discount); font-weight: var(--w-medium); }\n.tax { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: calc(var(--s-3) * -1); }\n\n.picker { border: 0; padding: 0; margin: 0; }\n.picker-head { display: flex; align-items: baseline; justify-content: space-between;\n               margin-bottom: var(--s-3); }\nlegend { font-size: var(--t-xs); text-transform: uppercase;\n         letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n         padding: 0; }\n.size-guide-link { background: none; border: 0; cursor: pointer; padding: 0;\n                    font-size: var(--t-xs); color: var(--c-ink-soft);\n                    text-decoration: underline; text-underline-offset: 3px; }\n.size-guide-link:hover { color: var(--c-accent); }\n.chips { display: flex; flex-wrap: wrap; gap: var(--s-2); }\n.chip { position: relative; cursor: pointer; }\n.chip input { position: absolute; opacity: 0; inset: 0; cursor: pointer; }\n.chip span { display: grid; place-items: center; min-width: 46px; padding: var(--s-3);\n             border: 1px solid var(--c-border-strong); font-size: var(--t-sm); }\n.chip:hover span { border-color: var(--c-ink); }\n.chip.selected span { border-color: var(--c-accent); color: var(--c-accent);\n                      box-shadow: inset 0 0 0 1px var(--c-accent); }\n/* Shown, not hidden: a missing size reads as \"not stocked at all\". */\n.chip.out span { color: var(--c-ink-muted); border-style: dashed;\n                 background: repeating-linear-gradient(135deg, transparent 0 6px,\n                             var(--c-surface-deep) 6px 7px); cursor: not-allowed; }\n.chip input:focus-visible + span { outline: 2px solid var(--c-accent); outline-offset: 2px; }\n.scarce { font-size: var(--t-xs); color: var(--c-urgent); margin-top: var(--s-3); }\n.hint { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-3); }\n\n.actions { display: flex; gap: var(--s-3); flex-wrap: wrap; margin-top: var(--s-2); }\n.btn { flex: 1; min-width: 150px; border: 0; cursor: pointer; padding: var(--s-4);\n       font-size: var(--t-xs); text-transform: uppercase;\n       letter-spacing: var(--track-wide); }\n.primary { background: var(--c-accent); color: #fff; }\n.primary:hover:not(:disabled) { background: var(--c-accent-hover); }\n.primary:disabled { opacity: 0.5; cursor: default; }\n.ghost { background: transparent; color: var(--c-ink);\n         border: 1px solid var(--c-border-strong); }\n.ghost:hover { background: var(--c-surface-sunk); }\n\n.confirm { font-size: var(--t-xs); color: var(--c-ink-soft); }\n.confirm a { color: var(--c-accent); }\n.failure { font-size: var(--t-xs); color: var(--c-urgent); }\n\n// ------------------------------------------------------- save-to-list menu\n.save-wrap { position: relative; flex: 1; min-width: 150px; }\n.save-wrap .btn { width: 100%; min-width: 0; }\n\n.save-menu { position: absolute; top: calc(100% + var(--s-2)); inset-inline-end: 0; z-index: 20;\n             background: var(--c-surface); border: 1px solid var(--c-border);\n             box-shadow: var(--shadow); min-width: 220px; padding: var(--s-3); }\n.save-menu-title { font-size: var(--t-xs); text-transform: uppercase; letter-spacing: var(--track-wide);\n                    color: var(--c-ink-muted); margin: 0 0 var(--s-2); padding: 0 var(--s-2); }\n.save-menu ul { list-style: none; margin: 0; padding: 0; max-height: 220px; overflow-y: auto; }\n.save-menu li button { display: flex; align-items: center; justify-content: space-between;\n                        gap: var(--s-3); width: 100%; text-align: start; background: none; border: 0;\n                        cursor: pointer; font: inherit; font-size: var(--t-sm); color: var(--c-ink);\n                        padding: var(--s-2); text-transform: none; letter-spacing: normal; }\n.save-menu li button:hover:not(:disabled) { background: var(--c-surface-warm); }\n.save-menu li button:disabled { opacity: 0.6; cursor: default; }\n.save-menu .count { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.new-list { display: flex; align-items: center; gap: var(--s-2); width: 100%; background: none;\n            border: 0; border-top: 1px solid var(--c-border); cursor: pointer; font: inherit;\n            font-size: var(--t-sm); color: var(--c-accent); padding: var(--s-3) var(--s-2) 0;\n            margin-top: var(--s-2); text-transform: none; letter-spacing: normal; }\n.new-list .plus { font-size: var(--t-lg); line-height: 1; }\n\n.new-list-form { display: grid; gap: var(--s-3); padding: var(--s-1); }\n.new-list-form input { font: inherit; font-size: var(--t-sm); padding: var(--s-2) var(--s-3);\n                        border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n                        text-transform: none; letter-spacing: normal; }\n.new-list-form .row { display: flex; align-items: center; gap: var(--s-3); }\n.new-list-form .btn-sm { flex: none; min-width: 0; padding: var(--s-2) var(--s-4);\n                          background: var(--c-accent); color: #fff; }\n.new-list-form .link { background: none; border: 0; cursor: pointer; font-size: var(--t-xs);\n                        color: var(--c-ink-muted); text-decoration: underline;\n                        text-underline-offset: 2px; padding: 0; text-transform: none; }\n\n.specs { margin-top: var(--s-6); padding-top: var(--s-6);\n         border-top: 1px solid var(--c-border); }\n.specs h2 { font-size: var(--t-xs); text-transform: uppercase;\n            letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n            margin-bottom: var(--s-4); }\ndl { display: grid; grid-template-columns: auto 1fr; gap: var(--s-2) var(--s-6);\n     font-size: var(--t-sm); }\ndt { color: var(--c-ink-muted); }\ndd { margin: 0; }\n.missing { padding-block: var(--s-16); text-align: center; color: var(--c-ink-muted); }\n\n// ------------------------------------------------------------- breadcrumb\n.crumbs { padding-block: var(--s-5) var(--s-2); }\n.crumbs ol { display: flex; flex-wrap: wrap; gap: var(--s-2); list-style: none;\n             margin: 0; padding: 0; font-size: var(--t-xs); color: var(--c-ink-muted); }\n.crumbs li + li::before { content: '\u203A'; margin-inline-end: var(--s-2);\n                          color: var(--c-border-strong); }\n.crumbs a { color: var(--c-ink-soft); text-decoration: none; }\n.crumbs a:hover { color: var(--c-accent); text-decoration: underline; }\n.crumbs [aria-current] { color: var(--c-ink); }\n\n// ----------------------------------------------------------------- copy\n.summary { margin-top: var(--s-3); font-size: var(--t-base); color: var(--c-ink-soft);\n           max-width: 52ch; }\n.story { margin-top: var(--s-8); padding-top: var(--s-6);\n         border-top: 1px solid var(--c-border); }\n.story h2 { font-size: var(--t-xs); text-transform: uppercase;\n            letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n            margin-bottom: var(--s-3); }\n.story p { font-size: var(--t-sm); line-height: 1.75; color: var(--c-ink-soft);\n           max-width: 62ch; }\n\n// ---------------------------------------------------------------- rating\n.stars { display: flex; align-items: baseline; flex-wrap: wrap; gap: var(--s-2);\n         margin-top: var(--s-3); font-size: var(--t-sm); font-family: inherit;\n         color: inherit; background: none; border: 0; padding: 0; cursor: pointer; }\n.stars .count { text-decoration: underline; text-underline-offset: 3px;\n                text-decoration-color: transparent; transition: text-decoration-color 0.15s; }\n.stars:hover .count, .stars:focus-visible .count { text-decoration-color: currentColor; }\n.stars:focus-visible { outline: 2px solid var(--c-accent); outline-offset: 2px; }\n.stars span[aria-hidden] { color: var(--c-gold); }\n.stars strong { font-weight: var(--w-semibold); }\n.stars .count { color: var(--c-ink-muted); }\n.stars .fit { color: var(--c-ink-soft); border-inline-start: 1px solid var(--c-border);\n              padding-inline-start: var(--s-3); margin-inline-start: var(--s-1); }\n\n// -------------------------------------------------------- complete the look\n.ctl { margin-top: var(--s-6); padding-top: var(--s-6);\n       border-top: 1px solid var(--c-border); }\n.ctl h2 { font-size: var(--t-xs); text-transform: uppercase;\n          letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n          margin-bottom: var(--s-3); }\n.ctl ul { display: flex; flex-wrap: wrap; gap: var(--s-3); list-style: none;\n          margin: 0; padding: 0; font-size: var(--t-sm); }\n.ctl a { color: var(--c-ink-soft); }\n.ctl a:hover { color: var(--c-accent); }\n"] }]
    }], () => [], { code: [{ type: i0.Input, args: [{ isSignal: true, alias: "code", required: true }] }], onEscapeKey: [{
            type: HostListener,
            args: ['document:keydown.escape']
        }], onDocumentClick: [{
            type: HostListener,
            args: ['document:click', ['$event']]
        }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(ProductDetailPageComponent, { className: "ProductDetailPageComponent", filePath: "src/app/features/product/product-detail.page.ts", lineNumber: 40 }); })();
