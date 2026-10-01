import { Component, ChangeDetectionStrategy, inject, signal, afterNextRender } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { AuthStore } from '../user/auth.store';
import { WishlistStore } from './wishlist.store';
import { formatMoney } from '../../core/money';
import * as i0 from "@angular/core";
import * as i1 from "@angular/forms";
const _forTrack0 = ($index, $item) => $item.entryId;
const _forTrack1 = ($index, $item) => $item.id;
function WishlistPageComponent_Conditional_3_Conditional_5_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 4);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const list_r3 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("", list_r3.items.length, " saved");
} }
function WishlistPageComponent_Conditional_3_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, WishlistPageComponent_Conditional_3_Conditional_5_Conditional_0_Template, 2, 1, "p", 4);
} if (rf & 2) {
    i0.ɵɵconditional(ctx.items.length ? 0 : -1);
} }
function WishlistPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div")(1, "button", 3);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_3_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.backToLists()); });
    i0.ɵɵtext(2, "\u2190 All wishlists");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "h1");
    i0.ɵɵtext(4);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, WishlistPageComponent_Conditional_3_Conditional_5_Template, 1, 1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_2_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(ctx_r1.store.active()?.name ?? "Wishlist");
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_2_0 = ctx_r1.store.active()) ? 5 : -1, tmp_2_0);
} }
function WishlistPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "h1");
    i0.ɵɵtext(1, "Wishlists");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 2)(1, "p");
    i0.ɵɵtext(2, "Sign in to see the pieces you have saved.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "a", 5);
    i0.ɵɵtext(4, "Sign in");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.context.path("sign-in"), i0.ɵɵsanitizeUrl);
} }
function WishlistPageComponent_Conditional_6_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function WishlistPageComponent_Conditional_6_Conditional_1_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "li", 8);
} }
function WishlistPageComponent_Conditional_6_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 7);
    i0.ɵɵrepeaterCreate(1, WishlistPageComponent_Conditional_6_Conditional_1_For_2_Template, 1, 0, "li", 8, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.skeletons);
} }
function WishlistPageComponent_Conditional_6_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 2)(1, "p");
    i0.ɵɵtext(2, "We could not load this list just now.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "button", 9);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_6_Conditional_2_Template_button_click_3_listener() { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.retryOpen()); });
    i0.ɵɵtext(4, "Try again");
    i0.ɵɵelementEnd()();
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 2)(1, "p");
    i0.ɵɵtext(2, "Nothing saved here yet. Tap the heart on anything you like the look of.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "a", 5);
    i0.ɵɵtext(4, "Start browsing");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.context.path("c", "women"), i0.ɵɵsanitizeUrl);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "img", 14);
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵproperty("src", ctx, i0.ɵɵsanitizeUrl)("alt", item_r6.productName);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "span", 15);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 16);
    i0.ɵɵtext(1, "Unavailable");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 19);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(item_r6.variantSku);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 20);
    i0.ɵɵtext(1, "Size not chosen");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_11_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 28);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 29);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext(2).$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r1.money(item_r6.mrp));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", item_r6.discountPercent, "% off");
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_11_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 21)(1, "span", 27);
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(3, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_11_Conditional_3_Template, 4, 2);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.money(item_r6.price));
    i0.ɵɵadvance();
    i0.ɵɵconditional(item_r6.mrp && item_r6.discountPercent ? 3 : -1);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_13_Template(rf, ctx) { if (rf & 1) {
    const _r7 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 30);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_13_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r7); const item_r6 = i0.ɵɵnextContext().$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.moveToCart(item_r6)); });
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵproperty("disabled", ctx_r1.movingToCartId() === item_r6.entryId);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.movingToCartId() === item_r6.entryId ? "Moving\u2026" : "Move to bag", " ");
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_14_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "a", 24);
    i0.ɵɵtext(1, "Choose size");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const item_r6 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵproperty("href", ctx_r1.productHref(item_r6), i0.ɵɵsanitizeUrl);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_For_2_Template(rf, ctx) { if (rf & 1) {
    const _r8 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 33);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_For_2_Template_button_click_0_listener() { const other_r9 = i0.ɵɵrestoreView(_r8).$implicit; const item_r6 = i0.ɵɵnextContext(2).$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.moveTo(item_r6, other_r9.id)); });
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const other_r9 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(other_r9.name);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_ForEmpty_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 32);
    i0.ɵɵtext(1, "Create another list to move this into.");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 26);
    i0.ɵɵrepeaterCreate(1, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_For_2_Template, 2, 1, "button", 31, _forTrack1, false, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_ForEmpty_3_Template, 2, 0, "p", 32);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(5);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.otherLists());
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "li", 12)(1, "a", 13);
    i0.ɵɵconditionalCreate(2, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_2_Template, 1, 2, "img", 14)(3, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_3_Template, 1, 0, "span", 15);
    i0.ɵɵconditionalCreate(4, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_4_Template, 2, 0, "span", 16);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "div", 17)(6, "h2")(7, "a", 18);
    i0.ɵɵtext(8);
    i0.ɵɵelementEnd()();
    i0.ɵɵconditionalCreate(9, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_9_Template, 2, 1, "p", 19)(10, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_10_Template, 2, 0, "p", 20);
    i0.ɵɵconditionalCreate(11, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_11_Template, 4, 2, "p", 21);
    i0.ɵɵelementStart(12, "div", 22);
    i0.ɵɵconditionalCreate(13, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_13_Template, 2, 2, "button", 23)(14, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_14_Template, 2, 1, "a", 24);
    i0.ɵɵelementStart(15, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Template_button_click_15_listener() { const item_r6 = i0.ɵɵrestoreView(_r5).$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.startMove(item_r6)); });
    i0.ɵɵtext(16, "Move to\u2026");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(17, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Template_button_click_17_listener() { const item_r6 = i0.ɵɵrestoreView(_r5).$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.remove(item_r6)); });
    i0.ɵɵtext(18, "Remove");
    i0.ɵɵelementEnd()();
    i0.ɵɵconditionalCreate(19, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Conditional_19_Template, 4, 1, "div", 26);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    let tmp_16_0;
    const item_r6 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵclassProp("unavailable", !item_r6.available);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r1.productHref(item_r6), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_16_0 = item_r6.imageUrl) ? 2 : 3, tmp_16_0);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(!item_r6.available ? 4 : -1);
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.productHref(item_r6), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(item_r6.productName);
    i0.ɵɵadvance();
    i0.ɵɵconditional(item_r6.variantSku ? 9 : 10);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(item_r6.price !== null ? 11 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(item_r6.variantId && item_r6.available ? 13 : item_r6.available ? 14 : -1);
    i0.ɵɵadvance(6);
    i0.ɵɵconditional(ctx_r1.movingEntryId() === item_r6.entryId ? 19 : -1);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 10);
    i0.ɵɵrepeaterCreate(1, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_For_2_Template, 20, 11, "li", 11, _forTrack0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const list_r10 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(list_r10.items);
} }
function WishlistPageComponent_Conditional_6_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_0_Template, 5, 1, "div", 2)(1, WishlistPageComponent_Conditional_6_Conditional_3_Conditional_1_Template, 3, 0, "ul", 10);
} if (rf & 2) {
    i0.ɵɵconditional(ctx.items.length === 0 ? 0 : 1);
} }
function WishlistPageComponent_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, WishlistPageComponent_Conditional_6_Conditional_0_Template, 2, 1, "p", 6);
    i0.ɵɵconditionalCreate(1, WishlistPageComponent_Conditional_6_Conditional_1_Template, 3, 0, "ul", 7)(2, WishlistPageComponent_Conditional_6_Conditional_2_Template, 5, 0, "div", 2)(3, WishlistPageComponent_Conditional_6_Conditional_3_Template, 2, 1);
} if (rf & 2) {
    let tmp_1_0;
    let tmp_2_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵconditional((tmp_1_0 = ctx_r1.store.error()) ? 0 : -1, tmp_1_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.store.activeStatus() === "loading" ? 1 : ctx_r1.store.activeStatus() === "error" ? 2 : (tmp_2_0 = ctx_r1.store.active()) ? 3 : -1, tmp_2_0);
} }
function WishlistPageComponent_Conditional_7_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function WishlistPageComponent_Conditional_7_Conditional_1_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "div", 36);
} }
function WishlistPageComponent_Conditional_7_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 34);
    i0.ɵɵrepeaterCreate(1, WishlistPageComponent_Conditional_7_Conditional_1_For_2_Template, 1, 0, "div", 36, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.skeletons);
} }
function WishlistPageComponent_Conditional_7_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r11 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 2)(1, "p");
    i0.ɵɵtext(2, "We could not load your wishlists just now.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "button", 9);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_2_Template_button_click_3_listener() { i0.ɵɵrestoreView(_r11); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.reload()); });
    i0.ɵɵtext(4, "Try again");
    i0.ɵɵelementEnd()();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r14 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "form", 41);
    i0.ɵɵlistener("submit", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template_form_submit_0_listener($event) { i0.ɵɵrestoreView(_r14); const list_r13 = i0.ɵɵnextContext().$implicit; const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.submitRename(list_r13, $event)); })("click", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template_form_click_0_listener($event) { return $event.stopPropagation(); });
    i0.ɵɵelementStart(1, "input", 42);
    i0.ɵɵtwoWayListener("ngModelChange", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template_input_ngModelChange_1_listener($event) { i0.ɵɵrestoreView(_r14); const ctx_r1 = i0.ɵɵnextContext(4); i0.ɵɵtwoWayBindingSet(ctx_r1.renameValue, $event) || (ctx_r1.renameValue = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementStart(2, "div", 43)(3, "button", 44);
    i0.ɵɵtext(4, "Save");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template_button_click_5_listener($event) { i0.ɵɵrestoreView(_r14); const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.cancelRename($event)); });
    i0.ɵɵtext(6, "Cancel");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵtwoWayProperty("ngModel", ctx_r1.renameValue);
    i0.ɵɵcontrol();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "img", 45);
} if (rf & 2) {
    i0.ɵɵproperty("src", ctx, i0.ɵɵsanitizeUrl)("alt", "");
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "span", 15);
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 46);
    i0.ɵɵtext(1, "Default");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    const _r16 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_10_Template_button_click_0_listener($event) { i0.ɵɵrestoreView(_r16); const list_r13 = i0.ɵɵnextContext(2).$implicit; const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.deleteList(list_r13, $event)); });
    i0.ɵɵtext(1, "Delete");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r15 = i0.ɵɵgetCurrentView();
    i0.ɵɵconditionalCreate(0, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_0_Template, 1, 2, "img", 45)(1, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_1_Template, 1, 0, "span", 15);
    i0.ɵɵelementStart(2, "h2");
    i0.ɵɵtext(3);
    i0.ɵɵconditionalCreate(4, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_4_Template, 2, 0, "span", 46);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "p", 4);
    i0.ɵɵtext(6);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "div", 47)(8, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Template_button_click_8_listener($event) { i0.ɵɵrestoreView(_r15); const list_r13 = i0.ɵɵnextContext().$implicit; const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.startRename(list_r13, $event)); });
    i0.ɵɵtext(9, "Rename");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(10, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Conditional_10_Template, 2, 0, "button", 48);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_13_0;
    const list_r13 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵconditional((tmp_13_0 = list_r13.coverImageUrl) ? 0 : 1, tmp_13_0);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1(" ", list_r13.name, " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(list_r13.defaultList ? 4 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate2("", list_r13.itemCount, " ", list_r13.itemCount === 1 ? "item" : "items");
    i0.ɵɵadvance(4);
    i0.ɵɵconditional(!list_r13.defaultList ? 10 : -1);
} }
function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Template(rf, ctx) { if (rf & 1) {
    const _r12 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 40);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_For_2_Template_div_click_0_listener() { const list_r13 = i0.ɵɵrestoreView(_r12).$implicit; const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.open(list_r13)); });
    i0.ɵɵconditionalCreate(1, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_1_Template, 7, 1, "form")(2, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Conditional_2_Template, 11, 6);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const list_r13 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.renamingId() === list_r13.id ? 1 : 2);
} }
function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r17 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "form", 49);
    i0.ɵɵlistener("submit", function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_3_Template_form_submit_0_listener() { i0.ɵɵrestoreView(_r17); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.submitCreate()); });
    i0.ɵɵelementStart(1, "label", 50);
    i0.ɵɵtext(2, "List name");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "input", 51);
    i0.ɵɵtwoWayListener("ngModelChange", function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_3_Template_input_ngModelChange_3_listener($event) { i0.ɵɵrestoreView(_r17); const ctx_r1 = i0.ɵɵnextContext(3); i0.ɵɵtwoWayBindingSet(ctx_r1.newListName, $event) || (ctx_r1.newListName = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementStart(4, "div", 43)(5, "button", 44);
    i0.ɵɵtext(6, "Create");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "button", 25);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_3_Template_button_click_7_listener() { i0.ɵɵrestoreView(_r17); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.cancelCreate()); });
    i0.ɵɵtext(8, "Cancel");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r1.newListName);
    i0.ɵɵcontrol();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    const _r18 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 52);
    i0.ɵɵlistener("click", function WishlistPageComponent_Conditional_7_Conditional_3_Conditional_4_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r18); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.startCreate()); });
    i0.ɵɵelementStart(1, "span", 53);
    i0.ɵɵtext(2, "+");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3, " Create a new wishlist ");
    i0.ɵɵelementEnd();
} }
function WishlistPageComponent_Conditional_7_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 35);
    i0.ɵɵrepeaterCreate(1, WishlistPageComponent_Conditional_7_Conditional_3_For_2_Template, 3, 1, "div", 37, _forTrack1);
    i0.ɵɵconditionalCreate(3, WishlistPageComponent_Conditional_7_Conditional_3_Conditional_3_Template, 9, 1, "form", 38)(4, WishlistPageComponent_Conditional_7_Conditional_3_Conditional_4_Template, 4, 0, "button", 39);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.store.lists());
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.creating() ? 3 : 4);
} }
function WishlistPageComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, WishlistPageComponent_Conditional_7_Conditional_0_Template, 2, 1, "p", 6);
    i0.ɵɵconditionalCreate(1, WishlistPageComponent_Conditional_7_Conditional_1_Template, 3, 0, "div", 34)(2, WishlistPageComponent_Conditional_7_Conditional_2_Template, 5, 0, "div", 2)(3, WishlistPageComponent_Conditional_7_Conditional_3_Template, 5, 1, "div", 35);
} if (rf & 2) {
    let tmp_1_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵconditional((tmp_1_0 = ctx_r1.store.error()) ? 0 : -1, tmp_1_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.store.listsStatus() === "loading" ? 1 : ctx_r1.store.listsStatus() === "error" ? 2 : 3);
} }
/**
 * Saved products, organized into named lists.
 *
 * <p>Loads only in the browser: everything here is per-customer, so it is
 * neither prerenderable nor useful to a crawler, and the bearer token lives in
 * `localStorage` which does not exist on the server.
 *
 * <p>Two views in one page rather than two routes — cards, then one list's
 * items — because a customer moving items between lists needs both close at
 * hand, and a route change would lose the "move to…" picker's context for no
 * benefit a crawler could use anyway.
 */
export class WishlistPageComponent {
    store = inject(WishlistStore);
    auth = inject(AuthStore);
    context = inject(StoreContextService);
    skeletons = Array.from({ length: 4 }, (_, i) => i);
    creating = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "creating" }] : /* istanbul ignore next */ []));
    newListName = '';
    renamingId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "renamingId" }] : /* istanbul ignore next */ []));
    renameValue = '';
    // The item currently choosing a destination list, if any.
    movingEntryId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "movingEntryId" }] : /* istanbul ignore next */ []));
    // The item currently being moved to the bag, so its button can show it's busy.
    movingToCartId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "movingToCartId" }] : /* istanbul ignore next */ []));
    constructor() {
        afterNextRender(() => { if (this.auth.isSignedIn())
            void this.store.loadLists(); });
    }
    reload() { void this.store.loadLists(); }
    retryOpen() { void this.store.retryOpen(); }
    open(list) {
        void this.store.open(list.id);
    }
    backToLists() {
        this.store.closeActive();
    }
    startCreate() {
        this.newListName = '';
        this.creating.set(true);
    }
    cancelCreate() {
        this.creating.set(false);
    }
    async submitCreate() {
        const name = this.newListName.trim();
        if (!name)
            return;
        if (await this.store.createList(name))
            this.creating.set(false);
    }
    startRename(list, event) {
        event.stopPropagation();
        this.renameValue = list.name;
        this.renamingId.set(list.id);
    }
    cancelRename(event) {
        event?.stopPropagation();
        this.renamingId.set(null);
    }
    async submitRename(list, event) {
        event.stopPropagation();
        const name = this.renameValue.trim();
        if (!name)
            return;
        if (await this.store.renameList(list.id, name))
            this.renamingId.set(null);
    }
    async deleteList(list, event) {
        event.stopPropagation();
        if (!confirm(`Delete "${list.name}"? This removes everything saved to it.`))
            return;
        void this.store.deleteList(list.id);
    }
    remove(item) {
        void this.store.remove(item.entryId);
    }
    startMove(item) {
        this.movingEntryId.set(this.movingEntryId() === item.entryId ? null : item.entryId);
    }
    async moveTo(item, targetWishlistId) {
        if (await this.store.moveEntry(item.entryId, targetWishlistId))
            this.movingEntryId.set(null);
    }
    async moveToCart(item) {
        if (this.movingToCartId())
            return;
        this.movingToCartId.set(item.entryId);
        await this.store.moveToCart(item.entryId);
        this.movingToCartId.set(null);
    }
    /** Every other list an item on the open list could move to. */
    otherLists() {
        const activeId = this.store.active()?.id;
        return this.store.lists().filter(l => l.id !== activeId);
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    productHref(item) {
        return this.context.path('p', item.productCode);
    }
    static ɵfac = function WishlistPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || WishlistPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: WishlistPageComponent, selectors: [["app-wishlist-page"]], decls: 9, vars: 2, consts: [["id", "main", 1, "container"], [1, "head"], [1, "prompt"], ["type", "button", 1, "back", 3, "click"], [1, "count"], [1, "btn", 3, "href"], ["role", "alert", 1, "error"], ["aria-busy", "true", 1, "grid"], [1, "skeleton"], ["type", "button", 1, "btn", 3, "click"], [1, "grid"], [1, "card", 3, "unavailable"], [1, "card"], [1, "media", 3, "href"], ["width", "240", "height", "320", "loading", "lazy", "decoding", "async", 3, "src", "alt"], ["aria-hidden", "true", 1, "ph"], [1, "oos"], [1, "body"], [3, "href"], [1, "size"], [1, "size", "muted"], [1, "price"], [1, "actions"], ["type", "button", 1, "btn", "btn-sm", 3, "disabled"], [1, "btn", "btn-sm", "ghost", 3, "href"], ["type", "button", 1, "link", 3, "click"], [1, "move-picker"], [1, "now"], [1, "was"], [1, "off"], ["type", "button", 1, "btn", "btn-sm", 3, "click", "disabled"], ["type", "button"], [1, "muted"], ["type", "button", 3, "click"], ["aria-busy", "true", 1, "cards"], [1, "cards"], [1, "list-card", "skeleton-card"], [1, "list-card"], [1, "list-card", "new"], ["type", "button", 1, "list-card", "new-btn"], [1, "list-card", 3, "click"], [3, "submit", "click"], ["type", "text", "name", "renameValue", "required", "", 3, "ngModelChange", "ngModel"], [1, "row"], ["type", "submit", 1, "btn", "btn-sm"], ["width", "220", "height", "147", "loading", "lazy", "decoding", "async", 3, "src", "alt"], [1, "tag"], [1, "card-actions"], ["type", "button", 1, "link"], [1, "list-card", "new", 3, "submit"], ["for", "newListName", 1, "visually-hidden"], ["id", "newListName", "type", "text", "name", "newListName", "placeholder", "e.g. Diwali shopping", "required", "", 3, "ngModelChange", "ngModel"], ["type", "button", 1, "list-card", "new-btn", 3, "click"], ["aria-hidden", "true", 1, "plus"]], template: function WishlistPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0)(2, "header", 1);
            i0.ɵɵconditionalCreate(3, WishlistPageComponent_Conditional_3_Template, 6, 2, "div")(4, WishlistPageComponent_Conditional_4_Template, 2, 0, "h1");
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(5, WishlistPageComponent_Conditional_5_Template, 5, 1, "div", 2)(6, WishlistPageComponent_Conditional_6_Template, 4, 2)(7, WishlistPageComponent_Conditional_7_Template, 4, 2);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(8, "app-site-footer");
        } if (rf & 2) {
            i0.ɵɵadvance(3);
            i0.ɵɵconditional(ctx.store.openId() ? 3 : 4);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(!ctx.auth.isSignedIn() ? 5 : ctx.store.openId() ? 6 : 7);
        } }, dependencies: [FormsModule, i1.ɵNgNoValidate, i1.DefaultValueAccessor, i1.NgControlStatus, i1.NgControlStatusGroup, i1.RequiredValidator, i1.NgModel, i1.NgForm, SiteHeaderComponent, SiteFooterComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.head[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-4);\n        padding-block: var(--%NS%s-8) var(--%NS%s-6); }\n.head[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-3xl);\n           font-weight: var(--%NS%w-regular); }\n.count[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n\n.back[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; padding: 0; font-size: var(--%NS%t-xs);\n        color: var(--%NS%c-ink-muted); display: block; margin-bottom: var(--%NS%s-2); }\n.back[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3); margin-bottom: var(--%NS%s-4); }\n\n.prompt[_ngcontent-%COMP%] { display: grid; justify-items: center; gap: var(--%NS%s-5);\n          padding-block: var(--%NS%s-16); text-align: center; color: var(--%NS%c-ink-soft); }\n\n.grid[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5);\n        grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); }\n@media (min-width: 900px) {\n  .grid[_ngcontent-%COMP%] { grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); }\n}\n.skeleton[_ngcontent-%COMP%] { aspect-ratio: 3 / 4.8; background: var(--%NS%c-surface-deep); }\n\n.card[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border); }\n.card.unavailable[_ngcontent-%COMP%] { opacity: 0.72; }\n.media[_ngcontent-%COMP%] { position: relative; display: block; }\n.media[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { display: block; width: 100%; aspect-ratio: 3 / 4; object-fit: cover; }\n.ph[_ngcontent-%COMP%] { display: block; aspect-ratio: 3 / 4; background: var(--%NS%c-surface-deep); }\n.oos[_ngcontent-%COMP%] { position: absolute; inset-block-end: var(--%NS%s-3); inset-inline-start: var(--%NS%s-3);\n       background: var(--%NS%c-ink); color: #fff; font-size: var(--%NS%t-xs);\n       padding: 2px var(--%NS%s-2); }\n\n.body[_ngcontent-%COMP%] { padding: var(--%NS%s-4); display: grid; gap: var(--%NS%s-2); }\n.body[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-regular); }\n.size[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }\n.muted[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); font-style: italic; }\n\n.price[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-2); flex-wrap: wrap; }\n.now[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); }\n.was[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-price-was); text-decoration: line-through; }\n.off[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-discount); }\n\n.actions[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); margin-top: var(--%NS%s-2);\n           flex-wrap: wrap; }\n.btn[_ngcontent-%COMP%] { background: var(--%NS%c-ink); color: #fff; border: 0; cursor: pointer;\n       padding: var(--%NS%s-3) var(--%NS%s-6); font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       display: inline-block; }\n.btn[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.btn[_ngcontent-%COMP%]:disabled:hover { background: var(--%NS%c-ink); }\n.btn-sm[_ngcontent-%COMP%] { padding: var(--%NS%s-2) var(--%NS%s-4); }\n.ghost[_ngcontent-%COMP%] { background: transparent; color: var(--%NS%c-ink); border: 1px solid var(--%NS%c-border-strong); }\n.ghost[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-sunk); color: var(--%NS%c-ink); }\n.link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font-size: var(--%NS%t-xs);\n        color: var(--%NS%c-ink-muted); text-decoration: underline; text-underline-offset: 2px; }\n.link[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n.move-picker[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); margin-top: var(--%NS%s-2);\n               padding-top: var(--%NS%s-2); border-top: 1px solid var(--%NS%c-border); }\n.move-picker[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); border: 1px solid var(--%NS%c-border-strong);\n                       cursor: pointer; padding: var(--%NS%s-1) var(--%NS%s-3); font-size: var(--%NS%t-xs);\n                       font-family: inherit; }\n.move-picker[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent); }\n.move-picker[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin: 0; }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   list[_ngcontent-%COMP%]   cards\n.cards[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5);\n         grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); }\n\n.list-card[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n             padding: var(--%NS%s-5); display: grid; gap: var(--%NS%s-2); align-content: start;\n             cursor: pointer; }\n.list-card[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); box-shadow: var(--%NS%shadow-sm); }\n.list-card[_ngcontent-%COMP%]   .ph[_ngcontent-%COMP%] { aspect-ratio: 3 / 2; margin-bottom: var(--%NS%s-2); border-radius: var(--%NS%radius); }\n.list-card[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { display: block; width: 100%; aspect-ratio: 3 / 2; object-fit: cover;\n                  margin-bottom: var(--%NS%s-2); border-radius: var(--%NS%radius); }\n.list-card[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold);\n                display: flex; align-items: center; gap: var(--%NS%s-2); }\n.tag[_ngcontent-%COMP%] { font-size: 10px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       color: var(--%NS%c-ink-muted); border: 1px solid var(--%NS%c-border-strong); padding: 1px var(--%NS%s-2); }\n\n.card-actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-4); margin-top: var(--%NS%s-1); }\n\n.skeleton-card[_ngcontent-%COMP%] { aspect-ratio: 4 / 3; background: var(--%NS%c-surface-deep); border: 1px solid var(--%NS%c-border); }\n\n.list-card.new[_ngcontent-%COMP%], .list-card.new-btn[_ngcontent-%COMP%] {\n  display: grid; justify-items: center; align-content: center; gap: var(--%NS%s-2);\n  text-align: center; color: var(--%NS%c-ink-muted); border-style: dashed;\n  background: transparent; font: inherit;\n}\n.list-card.new-btn[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent); }\n.plus[_ngcontent-%COMP%] { font-size: var(--%NS%t-2xl); line-height: 1; color: var(--%NS%c-accent); }\n\n.list-card[_ngcontent-%COMP%]   form[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); }\n.list-card[_ngcontent-%COMP%]   form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-sm); padding: var(--%NS%s-2) var(--%NS%s-3);\n                         border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.list-card[_ngcontent-%COMP%]   .row[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(WishlistPageComponent, [{
        type: Component,
        args: [{ selector: 'app-wishlist-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  <header class=\"head\">\n    @if (store.openId()) {\n      <div>\n        <button type=\"button\" class=\"back\" (click)=\"backToLists()\">&larr; All wishlists</button>\n        <h1>{{ store.active()?.name ?? 'Wishlist' }}</h1>\n        @if (store.active(); as list) {\n          @if (list.items.length) { <p class=\"count\">{{ list.items.length }} saved</p> }\n        }\n      </div>\n    } @else {\n      <h1>Wishlists</h1>\n    }\n  </header>\n\n  @if (!auth.isSignedIn()) {\n    <div class=\"prompt\">\n      <p>Sign in to see the pieces you have saved.</p>\n      <a class=\"btn\" [href]=\"context.path('sign-in')\">Sign in</a>\n    </div>\n  } @else if (store.openId()) {\n\n    <!-- ==================================================== one list's items -->\n    @if (store.error(); as message) { <p class=\"error\" role=\"alert\">{{ message }}</p> }\n\n    @if (store.activeStatus() === 'loading') {\n      <ul class=\"grid\" aria-busy=\"true\">\n        @for (slot of skeletons; track slot) { <li class=\"skeleton\"></li> }\n      </ul>\n    } @else if (store.activeStatus() === 'error') {\n      <div class=\"prompt\">\n        <p>We could not load this list just now.</p>\n        <button type=\"button\" class=\"btn\" (click)=\"retryOpen()\">Try again</button>\n      </div>\n    } @else if (store.active(); as list) {\n      @if (list.items.length === 0) {\n        <div class=\"prompt\">\n          <p>Nothing saved here yet. Tap the heart on anything you like the look of.</p>\n          <a class=\"btn\" [href]=\"context.path('c', 'women')\">Start browsing</a>\n        </div>\n      } @else {\n      <ul class=\"grid\">\n        @for (item of list.items; track item.entryId) {\n          <li class=\"card\" [class.unavailable]=\"!item.available\">\n            <a class=\"media\" [href]=\"productHref(item)\">\n              @if (item.imageUrl; as image) {\n                <img [src]=\"image\" [alt]=\"item.productName\" width=\"240\" height=\"320\"\n                     loading=\"lazy\" decoding=\"async\">\n              } @else {\n                <span class=\"ph\" aria-hidden=\"true\"></span>\n              }\n              @if (!item.available) { <span class=\"oos\">Unavailable</span> }\n            </a>\n\n            <div class=\"body\">\n              <h2><a [href]=\"productHref(item)\">{{ item.productName }}</a></h2>\n\n              @if (item.variantSku) {\n                <p class=\"size\">{{ item.variantSku }}</p>\n              } @else {\n                <!-- Saved before a size was picked, which is allowed \u2014 but the\n                     customer has to choose one before it can be bought. -->\n                <p class=\"size muted\">Size not chosen</p>\n              }\n\n              @if (item.price !== null) {\n                <p class=\"price\">\n                  <span class=\"now\">{{ money(item.price) }}</span>\n                  @if (item.mrp && item.discountPercent) {\n                    <span class=\"was\">{{ money(item.mrp) }}</span>\n                    <span class=\"off\">{{ item.discountPercent }}% off</span>\n                  }\n                </p>\n              }\n\n              <div class=\"actions\">\n                @if (item.variantId && item.available) {\n                  <button type=\"button\" class=\"btn btn-sm\" [disabled]=\"movingToCartId() === item.entryId\"\n                          (click)=\"moveToCart(item)\">\n                    {{ movingToCartId() === item.entryId ? 'Moving\u2026' : 'Move to bag' }}\n                  </button>\n                } @else if (item.available) {\n                  <a class=\"btn btn-sm ghost\" [href]=\"productHref(item)\">Choose size</a>\n                }\n                <button type=\"button\" class=\"link\" (click)=\"startMove(item)\">Move to&hellip;</button>\n                <button type=\"button\" class=\"link\" (click)=\"remove(item)\">Remove</button>\n              </div>\n\n              @if (movingEntryId() === item.entryId) {\n                <div class=\"move-picker\">\n                  @for (other of otherLists(); track other.id) {\n                    <button type=\"button\" (click)=\"moveTo(item, other.id)\">{{ other.name }}</button>\n                  } @empty {\n                    <p class=\"muted\">Create another list to move this into.</p>\n                  }\n                </div>\n              }\n            </div>\n          </li>\n        }\n      </ul>\n      }\n    }\n\n  } @else {\n\n    <!-- ============================================================ cards -->\n    @if (store.error(); as message) { <p class=\"error\" role=\"alert\">{{ message }}</p> }\n\n    @if (store.listsStatus() === 'loading') {\n      <div class=\"cards\" aria-busy=\"true\">\n        @for (slot of skeletons; track slot) { <div class=\"list-card skeleton-card\"></div> }\n      </div>\n    } @else if (store.listsStatus() === 'error') {\n      <div class=\"prompt\">\n        <p>We could not load your wishlists just now.</p>\n        <button type=\"button\" class=\"btn\" (click)=\"reload()\">Try again</button>\n      </div>\n    } @else {\n      <div class=\"cards\">\n        @for (list of store.lists(); track list.id) {\n          <div class=\"list-card\" (click)=\"open(list)\">\n            @if (renamingId() === list.id) {\n              <form (submit)=\"submitRename(list, $event)\" (click)=\"$event.stopPropagation()\">\n                <input type=\"text\" [(ngModel)]=\"renameValue\" name=\"renameValue\" required>\n                <div class=\"row\">\n                  <button type=\"submit\" class=\"btn btn-sm\">Save</button>\n                  <button type=\"button\" class=\"link\" (click)=\"cancelRename($event)\">Cancel</button>\n                </div>\n              </form>\n            } @else {\n              @if (list.coverImageUrl; as image) {\n                <img [src]=\"image\" [alt]=\"''\" width=\"220\" height=\"147\"\n                     loading=\"lazy\" decoding=\"async\">\n              } @else {\n                <span class=\"ph\" aria-hidden=\"true\"></span>\n              }\n              <h2>\n                {{ list.name }}\n                @if (list.defaultList) { <span class=\"tag\">Default</span> }\n              </h2>\n              <p class=\"count\">{{ list.itemCount }} {{ list.itemCount === 1 ? 'item' : 'items' }}</p>\n              <div class=\"card-actions\">\n                <button type=\"button\" class=\"link\" (click)=\"startRename(list, $event)\">Rename</button>\n                @if (!list.defaultList) {\n                  <button type=\"button\" class=\"link\" (click)=\"deleteList(list, $event)\">Delete</button>\n                }\n              </div>\n            }\n          </div>\n        }\n\n        @if (creating()) {\n          <form class=\"list-card new\" (submit)=\"submitCreate()\">\n            <label class=\"visually-hidden\" for=\"newListName\">List name</label>\n            <input id=\"newListName\" type=\"text\" [(ngModel)]=\"newListName\" name=\"newListName\"\n                   placeholder=\"e.g. Diwali shopping\" required>\n            <div class=\"row\">\n              <button type=\"submit\" class=\"btn btn-sm\">Create</button>\n              <button type=\"button\" class=\"link\" (click)=\"cancelCreate()\">Cancel</button>\n            </div>\n          </form>\n        } @else {\n          <button type=\"button\" class=\"list-card new-btn\" (click)=\"startCreate()\">\n            <span class=\"plus\" aria-hidden=\"true\">+</span>\n            Create a new wishlist\n          </button>\n        }\n      </div>\n    }\n  }\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.head { display: flex; align-items: baseline; gap: var(--s-4);\n        padding-block: var(--s-8) var(--s-6); }\n.head h1 { font-family: var(--f-display); font-size: var(--t-3xl);\n           font-weight: var(--w-regular); }\n.count { font-size: var(--t-sm); color: var(--c-ink-muted); }\n\n.back { background: none; border: 0; cursor: pointer; padding: 0; font-size: var(--t-xs);\n        color: var(--c-ink-muted); display: block; margin-bottom: var(--s-2); }\n.back:hover { color: var(--c-accent); }\n\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3); margin-bottom: var(--s-4); }\n\n.prompt { display: grid; justify-items: center; gap: var(--s-5);\n          padding-block: var(--s-16); text-align: center; color: var(--c-ink-soft); }\n\n.grid { display: grid; gap: var(--s-5);\n        grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); }\n@media (min-width: 900px) {\n  .grid { grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); }\n}\n.skeleton { aspect-ratio: 3 / 4.8; background: var(--c-surface-deep); }\n\n.card { background: var(--c-surface); border: 1px solid var(--c-border); }\n.card.unavailable { opacity: 0.72; }\n.media { position: relative; display: block; }\n.media img { display: block; width: 100%; aspect-ratio: 3 / 4; object-fit: cover; }\n.ph { display: block; aspect-ratio: 3 / 4; background: var(--c-surface-deep); }\n.oos { position: absolute; inset-block-end: var(--s-3); inset-inline-start: var(--s-3);\n       background: var(--c-ink); color: #fff; font-size: var(--t-xs);\n       padding: 2px var(--s-2); }\n\n.body { padding: var(--s-4); display: grid; gap: var(--s-2); }\n.body h2 { font-size: var(--t-sm); font-weight: var(--w-regular); }\n.size { font-size: var(--t-xs); color: var(--c-ink-soft); }\n.muted { color: var(--c-ink-muted); font-style: italic; }\n\n.price { display: flex; align-items: baseline; gap: var(--s-2); flex-wrap: wrap; }\n.now { font-weight: var(--w-semibold); }\n.was { font-size: var(--t-sm); color: var(--c-price-was); text-decoration: line-through; }\n.off { font-size: var(--t-sm); color: var(--c-discount); }\n\n.actions { display: flex; align-items: center; gap: var(--s-3); margin-top: var(--s-2);\n           flex-wrap: wrap; }\n.btn { background: var(--c-ink); color: #fff; border: 0; cursor: pointer;\n       padding: var(--s-3) var(--s-6); font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide);\n       display: inline-block; }\n.btn:hover { background: var(--c-accent); }\n.btn:disabled { opacity: 0.6; cursor: default; }\n.btn:disabled:hover { background: var(--c-ink); }\n.btn-sm { padding: var(--s-2) var(--s-4); }\n.ghost { background: transparent; color: var(--c-ink); border: 1px solid var(--c-border-strong); }\n.ghost:hover { background: var(--c-surface-sunk); color: var(--c-ink); }\n.link { background: none; border: 0; cursor: pointer; font-size: var(--t-xs);\n        color: var(--c-ink-muted); text-decoration: underline; text-underline-offset: 2px; }\n.link:hover { color: var(--c-accent); }\n\n.move-picker { display: flex; flex-wrap: wrap; gap: var(--s-2); margin-top: var(--s-2);\n               padding-top: var(--s-2); border-top: 1px solid var(--c-border); }\n.move-picker button { background: var(--c-surface-sunk); border: 1px solid var(--c-border-strong);\n                       cursor: pointer; padding: var(--s-1) var(--s-3); font-size: var(--t-xs);\n                       font-family: inherit; }\n.move-picker button:hover { border-color: var(--c-accent); color: var(--c-accent); }\n.move-picker p { font-size: var(--t-xs); color: var(--c-ink-muted); margin: 0; }\n\n// ----------------------------------------------------------------- list cards\n.cards { display: grid; gap: var(--s-5);\n         grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); }\n\n.list-card { background: var(--c-surface); border: 1px solid var(--c-border);\n             padding: var(--s-5); display: grid; gap: var(--s-2); align-content: start;\n             cursor: pointer; }\n.list-card:hover { border-color: var(--c-accent); box-shadow: var(--shadow-sm); }\n.list-card .ph { aspect-ratio: 3 / 2; margin-bottom: var(--s-2); border-radius: var(--radius); }\n.list-card img { display: block; width: 100%; aspect-ratio: 3 / 2; object-fit: cover;\n                  margin-bottom: var(--s-2); border-radius: var(--radius); }\n.list-card h2 { font-size: var(--t-base); font-weight: var(--w-semibold);\n                display: flex; align-items: center; gap: var(--s-2); }\n.tag { font-size: 10px; text-transform: uppercase; letter-spacing: var(--track-wide);\n       color: var(--c-ink-muted); border: 1px solid var(--c-border-strong); padding: 1px var(--s-2); }\n\n.card-actions { display: flex; gap: var(--s-4); margin-top: var(--s-1); }\n\n.skeleton-card { aspect-ratio: 4 / 3; background: var(--c-surface-deep); border: 1px solid var(--c-border); }\n\n.list-card.new, .list-card.new-btn {\n  display: grid; justify-items: center; align-content: center; gap: var(--s-2);\n  text-align: center; color: var(--c-ink-muted); border-style: dashed;\n  background: transparent; font: inherit;\n}\n.list-card.new-btn:hover { border-color: var(--c-accent); color: var(--c-accent); }\n.plus { font-size: var(--t-2xl); line-height: 1; color: var(--c-accent); }\n\n.list-card form { display: grid; gap: var(--s-3); }\n.list-card form input { font: inherit; font-size: var(--t-sm); padding: var(--s-2) var(--s-3);\n                         border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.list-card .row { display: flex; align-items: center; gap: var(--s-3); }\n"] }]
    }], () => [], null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(WishlistPageComponent, { className: "WishlistPageComponent", filePath: "src/app/features/wishlist/wishlist.page.ts", lineNumber: 30 }); })();
