import { Component, ChangeDetectionStrategy, inject, signal, computed, afterNextRender, HostListener } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CheckoutHeaderComponent } from '../../shared/checkout-header/checkout-header';
import { TrustFooterComponent } from '../../shared/trust-footer/trust-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { CartStore } from './cart.store';
import { AuthStore } from '../user/auth.store';
import { WishlistStore } from '../wishlist/wishlist.store';
import * as i0 from "@angular/core";
import * as i1 from "@angular/forms";
const _forTrack0 = ($index, $item) => $item.entryId;
const _forTrack1 = ($index, $item) => $item.id;
const _forTrack2 = ($index, $item) => $item.code;
function CartPageComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 2);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function CartPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 3)(1, "h1");
    i0.ɵɵtext(2, "Your bag is empty");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "p");
    i0.ɵɵtext(4, "Nothing here yet. Everything you add stays in your bag on this device.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "a", 5);
    i0.ɵɵtext(6, "Start shopping");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵproperty("href", ctx_r0.path("c/women"), i0.ɵɵsanitizeUrl);
} }
function CartPageComponent_Conditional_4_For_5_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "img", 17);
} if (rf & 2) {
    const line_r3 = i0.ɵɵnextContext().$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵproperty("src", ctx, i0.ɵɵsanitizeUrl)("alt", ctx_r0.displayName(line_r3));
} }
function CartPageComponent_Conditional_4_For_5_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "span", 18);
} }
function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_For_4_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "li")(1, "button", 36);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_For_4_Template_button_click_1_listener() { const list_r6 = i0.ɵɵrestoreView(_r5).$implicit; const line_r3 = i0.ɵɵnextContext(3).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.saveToList(line_r3, list_r6)); });
    i0.ɵɵelementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "span", 37);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const list_r6 = ctx.$implicit;
    const line_r3 = i0.ɵɵnextContext(3).$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("disabled", ctx_r0.movingToWishlistId() === line_r3.entryId);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(list_r6.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(list_r6.itemCount);
} }
function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 33);
    i0.ɵɵtext(1, "Save to\u2026");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "ul");
    i0.ɵɵrepeaterCreate(3, CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_For_4_Template, 6, 3, "li", null, _forTrack1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "button", 34);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_Template_button_click_5_listener() { i0.ɵɵrestoreView(_r4); const line_r3 = i0.ɵɵnextContext(2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.startCreateList(line_r3)); });
    i0.ɵɵelementStart(6, "span", 35);
    i0.ɵɵtext(7, "+");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(8, " Create new list ");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance(3);
    i0.ɵɵrepeater(ctx_r0.wishlists());
} }
function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r7 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "form", 38);
    i0.ɵɵlistener("ngSubmit", function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_2_Template_form_ngSubmit_0_listener() { i0.ɵɵrestoreView(_r7); const line_r3 = i0.ɵɵnextContext(2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.submitCreateList(line_r3)); });
    i0.ɵɵelementStart(1, "label", 39);
    i0.ɵɵtext(2, "New list name");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "input", 40);
    i0.ɵɵtwoWayListener("ngModelChange", function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_2_Template_input_ngModelChange_3_listener($event) { i0.ɵɵrestoreView(_r7); const ctx_r0 = i0.ɵɵnextContext(4); i0.ɵɵtwoWayBindingSet(ctx_r0.newListName, $event) || (ctx_r0.newListName = $event); return i0.ɵɵresetView($event); });
    i0.ɵɵelementEnd();
    i0.ɵɵcontrolCreate();
    i0.ɵɵelementStart(4, "div", 41)(5, "button", 42);
    i0.ɵɵtext(6, "Save here");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "button", 43);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_2_Template_button_click_7_listener() { i0.ɵɵrestoreView(_r7); const ctx_r0 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r0.creatingListFor.set(null)); });
    i0.ɵɵtext(8, "Back");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const line_r3 = i0.ɵɵnextContext(2).$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("for", "newListName-" + line_r3.entryId);
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("id", "newListName-" + line_r3.entryId);
    i0.ɵɵtwoWayProperty("ngModel", ctx_r0.newListName);
    i0.ɵɵcontrol();
} }
function CartPageComponent_Conditional_4_For_5_Conditional_26_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 30);
    i0.ɵɵconditionalCreate(1, CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_1_Template, 9, 0)(2, CartPageComponent_Conditional_4_For_5_Conditional_26_Conditional_2_Template, 9, 3, "form", 32);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const line_r3 = i0.ɵɵnextContext().$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r0.creatingListFor() !== line_r3.entryId ? 1 : 2);
} }
function CartPageComponent_Conditional_4_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r2 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "article", 8)(1, "a", 16);
    i0.ɵɵconditionalCreate(2, CartPageComponent_Conditional_4_For_5_Conditional_2_Template, 1, 2, "img", 17)(3, CartPageComponent_Conditional_4_For_5_Conditional_3_Template, 1, 0, "span", 18);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "div", 19)(5, "h2")(6, "a", 20);
    i0.ɵɵtext(7);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(8, "p", 21);
    i0.ɵɵtext(9);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(10, "div", 22)(11, "div", 23)(12, "button", 24);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Template_button_click_12_listener() { const line_r3 = i0.ɵɵrestoreView(_r2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.decrease(line_r3)); });
    i0.ɵɵtext(13, "\u2212");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(14, "output");
    i0.ɵɵtext(15);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(16, "button", 24);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Template_button_click_16_listener() { const line_r3 = i0.ɵɵrestoreView(_r2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.increase(line_r3)); });
    i0.ɵɵtext(17, "+");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(18, "p", 25);
    i0.ɵɵtext(19);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(20, "p", 26);
    i0.ɵɵtext(21);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(22, "div", 27)(23, "div", 28)(24, "button", 29);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Template_button_click_24_listener() { const line_r3 = i0.ɵɵrestoreView(_r2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.toggleSaveMenu(line_r3)); });
    i0.ɵɵtext(25, "\u2661");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(26, CartPageComponent_Conditional_4_For_5_Conditional_26_Template, 3, 1, "div", 30);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(27, "button", 31);
    i0.ɵɵlistener("click", function CartPageComponent_Conditional_4_For_5_Template_button_click_27_listener() { const line_r3 = i0.ɵɵrestoreView(_r2).$implicit; const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.remove(line_r3)); });
    i0.ɵɵtext(28, "\u2715");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    let tmp_12_0;
    const line_r3 = ctx.$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r0.productHref(line_r3), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_12_0 = line_r3.imageUrl) ? 2 : 3, tmp_12_0);
    i0.ɵɵadvance(4);
    i0.ɵɵproperty("href", ctx_r0.productHref(line_r3), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r0.displayName(line_r3));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(line_r3.sku);
    i0.ɵɵadvance(3);
    i0.ɵɵattribute("aria-label", "Decrease quantity of " + ctx_r0.displayName(line_r3));
    i0.ɵɵadvance(2);
    i0.ɵɵattribute("id", "qty-" + line_r3.entryId);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(line_r3.quantity);
    i0.ɵɵadvance();
    i0.ɵɵattribute("aria-label", "Increase quantity of " + ctx_r0.displayName(line_r3));
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("", ctx_r0.money(line_r3.unitPrice), " each");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r0.money(line_r3.lineTotal));
    i0.ɵɵadvance(3);
    i0.ɵɵattribute("aria-expanded", ctx_r0.saveMenuOpenFor() === line_r3.entryId)("aria-label", "Save " + ctx_r0.displayName(line_r3) + " to a wishlist");
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r0.saveMenuOpenFor() === line_r3.entryId ? 26 : -1);
    i0.ɵɵadvance();
    i0.ɵɵattribute("aria-label", "Remove " + ctx_r0.displayName(line_r3) + " from your bag");
} }
function CartPageComponent_Conditional_4_Conditional_6_For_4_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 48);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Add ", ctx_r0.money(ctx), " more for free delivery");
} }
function CartPageComponent_Conditional_4_Conditional_6_For_4_Template(rf, ctx) { if (rf & 1) {
    const _r8 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 44)(1, "input", 45);
    i0.ɵɵlistener("change", function CartPageComponent_Conditional_4_Conditional_6_For_4_Template_input_change_1_listener() { const option_r9 = i0.ɵɵrestoreView(_r8).$implicit; const ctx_r0 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r0.chooseDelivery(option_r9.code)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 46);
    i0.ɵɵtext(3);
    i0.ɵɵelementStart(4, "em");
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(6, "span", 47);
    i0.ɵɵtext(7);
    i0.ɵɵelementEnd()();
    i0.ɵɵconditionalCreate(8, CartPageComponent_Conditional_4_Conditional_6_For_4_Conditional_8_Template, 2, 1, "p", 48);
} if (rf & 2) {
    let tmp_17_0;
    const option_r9 = ctx.$implicit;
    const ctx_r0 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵproperty("value", option_r9.code)("checked", ctx_r0.cart()?.deliveryModeCode === option_r9.code);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", ctx_r0.label(option_r9.code), " ");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Arrives by ", ctx_r0.arrivesOn(option_r9.estimatedDelivery));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(option_r9.free ? "Free" : ctx_r0.money(option_r9.cost));
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_17_0 = option_r9.amountToFreeShipping) ? 8 : -1, tmp_17_0);
} }
function CartPageComponent_Conditional_4_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "fieldset", 9)(1, "legend");
    i0.ɵɵtext(2, "Delivery speed");
    i0.ɵɵelementEnd();
    i0.ɵɵrepeaterCreate(3, CartPageComponent_Conditional_4_Conditional_6_For_4_Template, 9, 6, null, null, _forTrack2);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(3);
    i0.ɵɵrepeater(ctx_r0.store.deliveryOptions());
} }
function CartPageComponent_Conditional_4_Conditional_17_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "dt");
    i0.ɵɵtext(1, "Discount");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "dd", 49);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("\u2212", ctx_r0.money(ctx_r0.cart().discountTotal));
} }
function CartPageComponent_Conditional_4_Conditional_21_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "s");
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 50);
    i0.ɵɵtext(3, "FREE");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r0.money(ctx));
} }
function CartPageComponent_Conditional_4_Conditional_22_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵtextInterpolate1(" ", (ctx_r0.cart()?.deliveryCost ?? 0) === 0 ? "Free" : ctx_r0.money(ctx_r0.cart().deliveryCost), " ");
} }
function CartPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 4)(1, "section", 6)(2, "h1", 7);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵrepeaterCreate(4, CartPageComponent_Conditional_4_For_5_Template, 29, 15, "article", 8, _forTrack0);
    i0.ɵɵconditionalCreate(6, CartPageComponent_Conditional_4_Conditional_6_Template, 5, 0, "fieldset", 9);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(7, "aside", 10)(8, "h2", 11);
    i0.ɵɵtext(9, "Order summary ");
    i0.ɵɵelementStart(10, "span");
    i0.ɵɵtext(11);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(12, "dl")(13, "dt");
    i0.ɵɵtext(14, "Total MRP");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(15, "dd");
    i0.ɵɵtext(16);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(17, CartPageComponent_Conditional_4_Conditional_17_Template, 4, 1);
    i0.ɵɵelementStart(18, "dt");
    i0.ɵɵtext(19, "Delivery charges");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(20, "dd");
    i0.ɵɵconditionalCreate(21, CartPageComponent_Conditional_4_Conditional_21_Template, 4, 1)(22, CartPageComponent_Conditional_4_Conditional_22_Template, 1, 1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(23, "dt", 12);
    i0.ɵɵtext(24, "Amount payable");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(25, "dd", 12);
    i0.ɵɵtext(26);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(27, "p", 13);
    i0.ɵɵtext(28);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(29, "a", 14);
    i0.ɵɵtext(30, "Proceed to checkout");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(31, "p", 15);
    i0.ɵɵtext(32, " Cash on delivery, UPI, cards and net banking are all available at the next step. ");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    let tmp_7_0;
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate2(" ", ctx_r0.store.itemCount(), " ", ctx_r0.store.itemCount() === 1 ? "item" : "items", " ");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r0.store.lines());
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r0.store.deliveryOptions().length > 1 ? 6 : -1);
    i0.ɵɵadvance(5);
    i0.ɵɵtextInterpolate1("(", ctx_r0.store.itemCount(), " items)");
    i0.ɵɵadvance(5);
    i0.ɵɵtextInterpolate(ctx_r0.money(ctx_r0.cart()?.subtotal ?? 0));
    i0.ɵɵadvance();
    i0.ɵɵconditional((ctx_r0.cart()?.discountTotal ?? 0) > 0 ? 17 : -1);
    i0.ɵɵadvance(4);
    i0.ɵɵconditional((tmp_7_0 = ctx_r0.deliveryWas()) ? 21 : 22, tmp_7_0);
    i0.ɵɵadvance(5);
    i0.ɵɵtextInterpolate(ctx_r0.money(ctx_r0.cart()?.grandTotal ?? 0));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Inclusive of ", ctx_r0.money(ctx_r0.cart()?.taxTotal ?? 0), " GST");
    i0.ɵɵadvance();
    i0.ɵɵclassProp("disabled", !ctx_r0.cart()?.calculated);
    i0.ɵɵproperty("href", ctx_r0.path("checkout"), i0.ɵɵsanitizeUrl);
} }
/**
 * The shopping bag.
 *
 * <p>Client-rendered: a cart is per-browser, changes on every interaction, and
 * is of no use to a crawler.
 *
 * <p>It wears the checkout chrome rather than the site header. The bag is the
 * first step of the funnel, and a mega-menu at the top of it is an exit.
 *
 * <p>Nothing on this page adds up numbers. Every quantity change replaces the
 * cart with what the server returned, so the total shown is always the total
 * that would be charged — which is the same rule the backend enforces by
 * refusing client-supplied prices.
 */
export class CartPageComponent {
    store = inject(CartStore);
    auth = inject(AuthStore);
    wishlist = inject(WishlistStore);
    context = inject(StoreContextService);
    cart = this.store.cart;
    // Which line's "save to wishlist" popover is open, if any.
    saveMenuOpenFor = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saveMenuOpenFor" }] : /* istanbul ignore next */ []));
    creatingListFor = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "creatingListFor" }] : /* istanbul ignore next */ []));
    movingToWishlistId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "movingToWishlistId" }] : /* istanbul ignore next */ []));
    newListName = '';
    /** The quote for the chosen mode — where the arrival date comes from. */
    delivery = computed(() => {
        const code = this.store.cart()?.deliveryModeCode;
        const options = this.store.deliveryOptions();
        return options.find(o => o.code === code) ?? options[0] ?? null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "delivery" }] : /* istanbul ignore next */ []));
    /**
     * The struck-through "was" for delivery, and only when it is a real saving.
     * A mode that is free for every order has nothing to strike, and inventing a
     * crossed-out number there would be a fake discount.
     */
    deliveryWas = computed(() => {
        const quote = this.delivery();
        return quote && quote.free && quote.baseCost > 0 ? quote.baseCost : null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "deliveryWas" }] : /* istanbul ignore next */ []));
    constructor() {
        afterNextRender(async () => {
            await this.store.restore();
            await this.store.loadOptions();
            if (this.auth.isSignedIn())
                void this.wishlist.loadLists();
        });
    }
    /** Escape closes the save-to-wishlist popover, wherever focus is. */
    onEscapeKey() {
        this.closeSaveMenu();
    }
    /** A popover closes on an outside click, the same as any menu would. */
    onDocumentClick(event) {
        if (!this.saveMenuOpenFor())
            return;
        if (!event.target.closest('.save-wrap'))
            this.closeSaveMenu();
    }
    async increase(line) {
        if (await this.store.setQuantity(line.variantId, line.quantity + 1)) {
            // Delivery is banded by order value, so crossing a threshold changes the
            // options as well as the total.
            await this.store.loadOptions();
        }
    }
    async decrease(line) {
        // Zero removes the line, which is what the backend does with it too.
        if (await this.store.setQuantity(line.variantId, line.quantity - 1)) {
            await this.store.loadOptions();
        }
    }
    async remove(line) {
        if (await this.store.remove(line.variantId))
            await this.store.loadOptions();
    }
    // ------------------------------------------------------- save to wishlist
    wishlists = this.wishlist.lists;
    /** Opens the "save to…" picker rather than the sign-in-required action of adding straight to a default list. */
    toggleSaveMenu(line) {
        if (!this.auth.isSignedIn()) {
            location.href = this.context.path('sign-in');
            return;
        }
        this.creatingListFor.set(null);
        this.saveMenuOpenFor.set(this.saveMenuOpenFor() === line.entryId ? null : line.entryId);
    }
    closeSaveMenu() {
        this.saveMenuOpenFor.set(null);
        this.creatingListFor.set(null);
    }
    /**
     * Saves the line to a chosen list, then takes it out of the bag — the same
     * "move", not "copy", semantics the wishlist's own "Move to bag" uses in
     * the other direction.
     */
    async saveToList(line, list) {
        if (!line.productCode || this.movingToWishlistId())
            return;
        this.movingToWishlistId.set(line.entryId);
        const saved = await this.wishlist.addToList(list.id, line.productCode, line.variantId);
        if (saved)
            await this.remove(line);
        this.movingToWishlistId.set(null);
        this.closeSaveMenu();
    }
    startCreateList(line) {
        this.newListName = '';
        this.creatingListFor.set(line.entryId);
    }
    async submitCreateList(line) {
        const name = this.newListName.trim();
        if (!name)
            return;
        const created = await this.wishlist.createList(name);
        if (created)
            await this.saveToList(line, created);
    }
    async chooseDelivery(code) {
        await this.store.chooseDelivery(code);
    }
    async choosePayment(method) {
        await this.store.choosePayment(method);
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    label(code) {
        return code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
    }
    paymentLabel(method) {
        return method === 'COD' ? 'Cash on delivery' : 'Pay online';
    }
    arrivesOn(iso) {
        return new Date(iso + 'T00:00:00').toLocaleDateString(this.context.locale(), { day: 'numeric', month: 'short' });
    }
    /**
     * The name the server resolved for this line, or — for the rare variant the
     * catalogue can no longer find — a readable fallback built from the SKU
     * rather than a blank heading.
     */
    displayName(line) {
        return line.name
            ?? line.sku.replace(/-/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
    }
    path(page) {
        return this.context.path(page);
    }
    /**
     * The product page for this line.
     *
     * <p>Routed on the style code, not `line.sku` — a variant SKU carries the
     * colourway suffix (`SAREE-ZARI-063-RED`), which is a different string from
     * the style the product page resolves (`SAREE-ZARI-063`) and 404s. Falling
     * back to the SKU when the code is missing does not fix that case, but it is
     * the same failure the page already had rather than a new, worse one.
     */
    productHref(line) {
        return this.path('p/' + (line.productCode ?? line.sku));
    }
    static ɵfac = function CartPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CartPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: CartPageComponent, selectors: [["app-cart-page"]], hostBindings: function CartPageComponent_HostBindings(rf, ctx) { if (rf & 1) {
            i0.ɵɵlistener("keydown.escape", function CartPageComponent_keydown_escape_HostBindingHandler() { return ctx.onEscapeKey(); }, i0.ɵɵresolveDocument)("click", function CartPageComponent_click_HostBindingHandler($event) { return ctx.onDocumentClick($event); }, i0.ɵɵresolveDocument);
        } }, decls: 6, vars: 2, consts: [["stage", "cart"], ["id", "main", 1, "wrap"], ["role", "alert", 1, "error"], [1, "empty"], [1, "layout"], [1, "btn", 3, "href"], ["aria-labelledby", "bag-h", 1, "lines"], ["id", "bag-h"], [1, "line"], [1, "delivery"], ["aria-labelledby", "summary-h", 1, "rail"], ["id", "summary-h"], [1, "grand"], [1, "tax"], [1, "btn", "primary", 3, "href"], [1, "fine"], [1, "media", 3, "href"], ["width", "96", "height", "128", "loading", "lazy", "decoding", "async", 3, "src", "alt"], ["aria-hidden", "true", 1, "ph"], [1, "detail"], [3, "href"], [1, "sku"], [1, "qty"], [1, "stepper"], ["type", "button", 3, "click"], [1, "unit"], [1, "price"], [1, "line-actions"], [1, "save-wrap"], ["type", "button", 1, "save", 3, "click"], ["role", "menu", "aria-label", "Save to a wishlist", 1, "save-menu"], ["type", "button", 1, "remove", 3, "click"], [1, "new-list-form"], [1, "save-menu-title"], ["type", "button", 1, "new-list", 3, "click"], ["aria-hidden", "true", 1, "plus"], ["type", "button", 3, "click", "disabled"], [1, "count"], [1, "new-list-form", 3, "ngSubmit"], [1, "visually-hidden", 3, "for"], ["type", "text", "name", "newListName", "placeholder", "e.g. Diwali shopping", "required", "", 3, "ngModelChange", "id", "ngModel"], [1, "row"], ["type", "submit", 1, "btn-sm"], ["type", "button", 1, "link", 3, "click"], [1, "speed"], ["type", "radio", "name", "delivery", 3, "change", "value", "checked"], [1, "speed-name"], [1, "speed-cost"], [1, "nudge"], [1, "save"], [1, "free"]], template: function CartPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-checkout-header", 0);
            i0.ɵɵelementStart(1, "main", 1);
            i0.ɵɵconditionalCreate(2, CartPageComponent_Conditional_2_Template, 2, 1, "p", 2);
            i0.ɵɵconditionalCreate(3, CartPageComponent_Conditional_3_Template, 7, 1, "section", 3)(4, CartPageComponent_Conditional_4_Template, 33, 12, "div", 4);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(5, "app-trust-footer");
        } if (rf & 2) {
            let tmp_0_0;
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_0_0 = ctx.store.error()) ? 2 : -1, tmp_0_0);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.store.isEmpty() ? 3 : 4);
        } }, dependencies: [FormsModule, i1.ɵNgNoValidate, i1.DefaultValueAccessor, i1.NgControlStatus, i1.NgControlStatusGroup, i1.RequiredValidator, i1.NgModel, i1.NgForm, CheckoutHeaderComponent, TrustFooterComponent], styles: [".wrap[_ngcontent-%COMP%] { max-width: var(--%NS%container); margin-inline: auto;\n        padding: var(--%NS%s-6) var(--%NS%s-5) var(--%NS%s-12); }\n\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5); align-items: start; }\n@media (min-width: 1000px) { .layout[_ngcontent-%COMP%] { grid-template-columns: 1fr 23rem; } }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------------[_ngcontent-%COMP%]   items\n.lines[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n         padding: var(--%NS%s-6); }\n.lines[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-size: var(--%NS%t-lg); font-weight: var(--%NS%w-semibold);\n            padding-bottom: var(--%NS%s-4); border-bottom: 1px solid var(--%NS%c-border); }\n\n.line[_ngcontent-%COMP%] { display: grid; grid-template-columns: 84px 1fr auto; gap: var(--%NS%s-5);\n        padding: var(--%NS%s-5) 0; border-bottom: 1px solid var(--%NS%c-border);\n        align-items: start; }\n.line[_ngcontent-%COMP%]:last-of-type { border-bottom: 0; }\n\n.media[_ngcontent-%COMP%] { display: block; }\n.media[_ngcontent-%COMP%]   img[_ngcontent-%COMP%], .ph[_ngcontent-%COMP%] { display: block; width: 100%; aspect-ratio: 3 / 4;\n                  background: var(--%NS%c-surface-deep); border-radius: var(--%NS%radius); }\n.media[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { object-fit: cover; }\n\n.detail[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-medium); }\n.detail[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: inherit; text-decoration: none; }\n.detail[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.sku[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-1);\n       font-variant-numeric: tabular-nums; }\n\n.qty[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-4); margin-top: var(--%NS%s-4);\n       flex-wrap: wrap; }\n.stepper[_ngcontent-%COMP%] { display: inline-flex; align-items: center;\n           border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.stepper[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { width: 2rem; height: 2rem; background: none; border: 0;\n                  cursor: pointer; font-size: var(--%NS%t-base); color: var(--%NS%c-ink-soft);\n                  line-height: 1; }\n.stepper[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.stepper[_ngcontent-%COMP%]   output[_ngcontent-%COMP%] { min-width: 2rem; text-align: center; font-size: var(--%NS%t-sm);\n                  font-variant-numeric: tabular-nums; }\n.unit[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.price[_ngcontent-%COMP%] { margin-top: var(--%NS%s-4); font-size: var(--%NS%t-base);\n         font-weight: var(--%NS%w-semibold); font-variant-numeric: tabular-nums; }\n\n.line-actions[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); justify-items: center; }\n\n.remove[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font-size: var(--%NS%t-sm);\n          color: var(--%NS%c-ink-muted); padding: var(--%NS%s-1); line-height: 1; }\n.remove[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------[_ngcontent-%COMP%]   save-to-list[_ngcontent-%COMP%]   menu\n.save-wrap[_ngcontent-%COMP%] { position: relative; }\n.save[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font-size: var(--%NS%t-base);\n        color: var(--%NS%c-ink-muted); padding: var(--%NS%s-1); line-height: 1; }\n.save[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n\n.save-menu[_ngcontent-%COMP%] { position: absolute; top: calc(100% + var(--%NS%s-2)); inset-inline-end: 0; z-index: 20;\n             background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n             box-shadow: var(--%NS%shadow); min-width: 200px; padding: var(--%NS%s-3); text-align: start; }\n.save-menu-title[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n                    color: var(--%NS%c-ink-muted); margin: 0 0 var(--%NS%s-2); padding: 0 var(--%NS%s-2); }\n.save-menu[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; max-height: 220px; overflow-y: auto; }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n                        gap: var(--%NS%s-3); width: 100%; text-align: start; background: none; border: 0;\n                        cursor: pointer; font: inherit; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink);\n                        padding: var(--%NS%s-2); }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-surface-sunk); }\n.save-menu[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.save-menu[_ngcontent-%COMP%]   .count[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.new-list[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); width: 100%; background: none;\n            border: 0; border-top: 1px solid var(--%NS%c-border); cursor: pointer; font: inherit;\n            font-size: var(--%NS%t-sm); color: var(--%NS%c-accent); padding: var(--%NS%s-3) var(--%NS%s-2) 0;\n            margin-top: var(--%NS%s-2); }\n.new-list[_ngcontent-%COMP%]   .plus[_ngcontent-%COMP%] { font-size: var(--%NS%t-lg); line-height: 1; }\n\n.new-list-form[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); padding: var(--%NS%s-1); }\n.new-list-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-sm); padding: var(--%NS%s-2) var(--%NS%s-3);\n                        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.new-list-form[_ngcontent-%COMP%]   .row[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); }\n.new-list-form[_ngcontent-%COMP%]   .btn-sm[_ngcontent-%COMP%] { flex: none; font: inherit; font-size: var(--%NS%t-xs); font-weight: var(--%NS%w-semibold);\n                          padding: var(--%NS%s-2) var(--%NS%s-4); background: var(--%NS%c-accent); color: #fff;\n                          border: 0; cursor: pointer; }\n.new-list-form[_ngcontent-%COMP%]   .link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font-size: var(--%NS%t-xs);\n                        color: var(--%NS%c-ink-muted); text-decoration: underline;\n                        text-underline-offset: 2px; padding: 0; }\n\n//[_ngcontent-%COMP%]   ---------------------------------------------------------[_ngcontent-%COMP%]   delivery[_ngcontent-%COMP%]   speed\n.delivery[_ngcontent-%COMP%] { border: 0; padding: var(--%NS%s-5) 0 0; margin: var(--%NS%s-4) 0 0;\n            border-top: 1px solid var(--%NS%c-border); display: grid; gap: var(--%NS%s-3); }\nlegend[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n         letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); padding: 0; }\n.speed[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr auto; gap: var(--%NS%s-3);\n         align-items: baseline; font-size: var(--%NS%t-sm); cursor: pointer;\n         border: 1px solid var(--%NS%c-border); border-radius: var(--%NS%radius);\n         padding: var(--%NS%s-3) var(--%NS%s-4); }\n.speed[_ngcontent-%COMP%]:has(input:checked) { border-color: var(--%NS%c-accent); }\n.speed[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { accent-color: var(--%NS%c-accent); }\n.speed-name[_ngcontent-%COMP%] { display: grid; gap: 2px; }\n.speed-name[_ngcontent-%COMP%]   em[_ngcontent-%COMP%] { font-style: normal; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.speed-cost[_ngcontent-%COMP%] { font-variant-numeric: tabular-nums; }\n.nudge[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-gold); margin-top: calc(var(--%NS%s-2) * -1); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------------[_ngcontent-%COMP%]   rail\n.rail[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n        padding: var(--%NS%s-5); position: sticky; top: calc(var(--%NS%header-h) + var(--%NS%s-5)); }\n.rail[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n           letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n           font-weight: var(--%NS%w-semibold); padding-bottom: var(--%NS%s-3);\n           margin-bottom: var(--%NS%s-4); border-bottom: 1px solid var(--%NS%c-border); }\n.rail[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { font-weight: var(--%NS%w-regular); text-transform: none; letter-spacing: 0; }\n\ndl[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr auto; gap: var(--%NS%s-3) var(--%NS%s-4);\n     font-size: var(--%NS%t-sm); margin: 0; }\ndd[_ngcontent-%COMP%] { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\ns[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); margin-inline-end: var(--%NS%s-2); }\n.free[_ngcontent-%COMP%] { color: var(--%NS%c-success); font-weight: var(--%NS%w-semibold); }\n.save[_ngcontent-%COMP%] { color: var(--%NS%c-discount); }\n.grand[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold);\n         padding-top: var(--%NS%s-3); border-top: 1px solid var(--%NS%c-border); }\n.tax[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-3); }\n.fine[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-3);\n        text-align: center; }\n\n.btn[_ngcontent-%COMP%] { display: block; width: 100%; text-align: center; text-decoration: none;\n       border: 0; cursor: pointer; font: inherit; font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       padding: var(--%NS%s-4) var(--%NS%s-6); color: #fff; background: var(--%NS%c-ink);\n       margin-top: var(--%NS%s-5); }\n.btn.primary[_ngcontent-%COMP%] { background: var(--%NS%c-accent); }\n.btn.primary[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n.btn.disabled[_ngcontent-%COMP%] { opacity: 0.55; pointer-events: none; }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------------[_ngcontent-%COMP%]   empty\n.empty[_ngcontent-%COMP%] { max-width: 30rem; margin-inline: auto; text-align: center;\n         background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n         padding: var(--%NS%s-16) var(--%NS%s-6); display: grid; gap: var(--%NS%s-4);\n         justify-items: center; }\n.empty[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl);\n            font-weight: var(--%NS%w-regular); }\n.empty[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.empty[_ngcontent-%COMP%]   .btn[_ngcontent-%COMP%] { width: auto; background: var(--%NS%c-accent); padding-inline: var(--%NS%s-8); }\n\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4);\n         margin-bottom: var(--%NS%s-5); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CartPageComponent, [{
        type: Component,
        args: [{ selector: 'app-cart-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [FormsModule, CheckoutHeaderComponent, TrustFooterComponent], template: "<app-checkout-header stage=\"cart\" />\n\n<main id=\"main\" class=\"wrap\">\n\n  @if (store.error(); as message) {\n    <p class=\"error\" role=\"alert\">{{ message }}</p>\n  }\n\n  @if (store.isEmpty()) {\n    <section class=\"empty\">\n      <h1>Your bag is empty</h1>\n      <p>Nothing here yet. Everything you add stays in your bag on this device.</p>\n      <a class=\"btn\" [href]=\"path('c/women')\">Start shopping</a>\n    </section>\n  } @else {\n    <div class=\"layout\">\n      <section class=\"lines\" aria-labelledby=\"bag-h\">\n        <h1 id=\"bag-h\">\n          {{ store.itemCount() }} {{ store.itemCount() === 1 ? 'item' : 'items' }}\n        </h1>\n\n        @for (line of store.lines(); track line.entryId) {\n          <article class=\"line\">\n            <a class=\"media\" [href]=\"productHref(line)\">\n              @if (line.imageUrl; as image) {\n                <img [src]=\"image\" [alt]=\"displayName(line)\" width=\"96\" height=\"128\"\n                     loading=\"lazy\" decoding=\"async\">\n              } @else {\n                <span class=\"ph\" aria-hidden=\"true\"></span>\n              }\n            </a>\n\n            <div class=\"detail\">\n              <h2><a [href]=\"productHref(line)\">{{ displayName(line) }}</a></h2>\n              <p class=\"sku\">{{ line.sku }}</p>\n\n              <div class=\"qty\">\n                <div class=\"stepper\">\n                  <button type=\"button\" (click)=\"decrease(line)\"\n                          [attr.aria-label]=\"'Decrease quantity of ' + displayName(line)\">\u2212</button>\n                  <output [attr.id]=\"'qty-' + line.entryId\">{{ line.quantity }}</output>\n                  <button type=\"button\" (click)=\"increase(line)\"\n                          [attr.aria-label]=\"'Increase quantity of ' + displayName(line)\">+</button>\n                </div>\n                <p class=\"unit\">{{ money(line.unitPrice) }} each</p>\n              </div>\n\n              <p class=\"price\">{{ money(line.lineTotal) }}</p>\n            </div>\n\n            <div class=\"line-actions\">\n              <div class=\"save-wrap\">\n                <button type=\"button\" class=\"save\" [attr.aria-expanded]=\"saveMenuOpenFor() === line.entryId\"\n                        [attr.aria-label]=\"'Save ' + displayName(line) + ' to a wishlist'\"\n                        (click)=\"toggleSaveMenu(line)\">\u2661</button>\n\n                @if (saveMenuOpenFor() === line.entryId) {\n                  <div class=\"save-menu\" role=\"menu\" aria-label=\"Save to a wishlist\">\n                    @if (creatingListFor() !== line.entryId) {\n                      <p class=\"save-menu-title\">Save to&hellip;</p>\n                      <ul>\n                        @for (list of wishlists(); track list.id) {\n                          <li>\n                            <button type=\"button\" [disabled]=\"movingToWishlistId() === line.entryId\"\n                                    (click)=\"saveToList(line, list)\">\n                              <span>{{ list.name }}</span>\n                              <span class=\"count\">{{ list.itemCount }}</span>\n                            </button>\n                          </li>\n                        }\n                      </ul>\n                      <button type=\"button\" class=\"new-list\" (click)=\"startCreateList(line)\">\n                        <span class=\"plus\" aria-hidden=\"true\">+</span> Create new list\n                      </button>\n                    } @else {\n                      <form class=\"new-list-form\" (ngSubmit)=\"submitCreateList(line)\">\n                        <label class=\"visually-hidden\" [for]=\"'newListName-' + line.entryId\">New list name</label>\n                        <input [id]=\"'newListName-' + line.entryId\" type=\"text\" [(ngModel)]=\"newListName\"\n                               name=\"newListName\" placeholder=\"e.g. Diwali shopping\" required>\n                        <div class=\"row\">\n                          <button type=\"submit\" class=\"btn-sm\">Save here</button>\n                          <button type=\"button\" class=\"link\" (click)=\"creatingListFor.set(null)\">Back</button>\n                        </div>\n                      </form>\n                    }\n                  </div>\n                }\n              </div>\n\n              <button type=\"button\" class=\"remove\" (click)=\"remove(line)\"\n                      [attr.aria-label]=\"'Remove ' + displayName(line) + ' from your bag'\">\u2715</button>\n            </div>\n          </article>\n        }\n\n        @if (store.deliveryOptions().length > 1) {\n          <fieldset class=\"delivery\">\n            <legend>Delivery speed</legend>\n            @for (option of store.deliveryOptions(); track option.code) {\n              <label class=\"speed\">\n                <input type=\"radio\" name=\"delivery\" [value]=\"option.code\"\n                       [checked]=\"cart()?.deliveryModeCode === option.code\"\n                       (change)=\"chooseDelivery(option.code)\">\n                <span class=\"speed-name\">\n                  {{ label(option.code) }}\n                  <em>Arrives by {{ arrivesOn(option.estimatedDelivery) }}</em>\n                </span>\n                <span class=\"speed-cost\">{{ option.free ? 'Free' : money(option.cost) }}</span>\n              </label>\n              @if (option.amountToFreeShipping; as remaining) {\n                <!-- Concrete and actionable: the customer can decide whether it\n                     is worth adding something, which a generic nudge cannot. -->\n                <p class=\"nudge\">Add {{ money(remaining) }} more for free delivery</p>\n              }\n            }\n          </fieldset>\n        }\n      </section>\n\n      <aside class=\"rail\" aria-labelledby=\"summary-h\">\n        <h2 id=\"summary-h\">Order summary <span>({{ store.itemCount() }} items)</span></h2>\n\n        <dl>\n          <dt>Total MRP</dt>\n          <dd>{{ money(cart()?.subtotal ?? 0) }}</dd>\n\n          @if ((cart()?.discountTotal ?? 0) > 0) {\n            <dt>Discount</dt>\n            <dd class=\"save\">\u2212{{ money(cart()!.discountTotal) }}</dd>\n          }\n\n          <dt>Delivery charges</dt>\n          <dd>\n            @if (deliveryWas(); as was) {\n              <s>{{ money(was) }}</s> <span class=\"free\">FREE</span>\n            } @else {\n              {{ (cart()?.deliveryCost ?? 0) === 0 ? 'Free' : money(cart()!.deliveryCost) }}\n            }\n          </dd>\n\n          <dt class=\"grand\">Amount payable</dt>\n          <dd class=\"grand\">{{ money(cart()?.grandTotal ?? 0) }}</dd>\n        </dl>\n\n        <!-- Prices are GST-inclusive, so this is the amount charged. Saying so\n             here prevents the \"+ taxes at checkout\" question entirely. -->\n        <p class=\"tax\">Inclusive of {{ money(cart()?.taxTotal ?? 0) }} GST</p>\n\n        <a class=\"btn primary\" [class.disabled]=\"!cart()?.calculated\"\n           [href]=\"path('checkout')\">Proceed to checkout</a>\n\n        <p class=\"fine\">\n          Cash on delivery, UPI, cards and net banking are all available at the\n          next step.\n        </p>\n      </aside>\n    </div>\n  }\n</main>\n\n<app-trust-footer />\n", styles: [".wrap { max-width: var(--container); margin-inline: auto;\n        padding: var(--s-6) var(--s-5) var(--s-12); }\n\n.layout { display: grid; gap: var(--s-5); align-items: start; }\n@media (min-width: 1000px) { .layout { grid-template-columns: 1fr 23rem; } }\n\n// ------------------------------------------------------------------ items\n.lines { background: var(--c-surface); border: 1px solid var(--c-border);\n         padding: var(--s-6); }\n.lines h1 { font-size: var(--t-lg); font-weight: var(--w-semibold);\n            padding-bottom: var(--s-4); border-bottom: 1px solid var(--c-border); }\n\n.line { display: grid; grid-template-columns: 84px 1fr auto; gap: var(--s-5);\n        padding: var(--s-5) 0; border-bottom: 1px solid var(--c-border);\n        align-items: start; }\n.line:last-of-type { border-bottom: 0; }\n\n.media { display: block; }\n.media img, .ph { display: block; width: 100%; aspect-ratio: 3 / 4;\n                  background: var(--c-surface-deep); border-radius: var(--radius); }\n.media img { object-fit: cover; }\n\n.detail h2 { font-size: var(--t-base); font-weight: var(--w-medium); }\n.detail h2 a { color: inherit; text-decoration: none; }\n.detail h2 a:hover { color: var(--c-accent); }\n.sku { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-1);\n       font-variant-numeric: tabular-nums; }\n\n.qty { display: flex; align-items: center; gap: var(--s-4); margin-top: var(--s-4);\n       flex-wrap: wrap; }\n.stepper { display: inline-flex; align-items: center;\n           border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.stepper button { width: 2rem; height: 2rem; background: none; border: 0;\n                  cursor: pointer; font-size: var(--t-base); color: var(--c-ink-soft);\n                  line-height: 1; }\n.stepper button:hover { color: var(--c-accent); }\n.stepper output { min-width: 2rem; text-align: center; font-size: var(--t-sm);\n                  font-variant-numeric: tabular-nums; }\n.unit { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.price { margin-top: var(--s-4); font-size: var(--t-base);\n         font-weight: var(--w-semibold); font-variant-numeric: tabular-nums; }\n\n.line-actions { display: grid; gap: var(--s-2); justify-items: center; }\n\n.remove { background: none; border: 0; cursor: pointer; font-size: var(--t-sm);\n          color: var(--c-ink-muted); padding: var(--s-1); line-height: 1; }\n.remove:hover { color: var(--c-accent); }\n\n// ------------------------------------------------------- save-to-list menu\n.save-wrap { position: relative; }\n.save { background: none; border: 0; cursor: pointer; font-size: var(--t-base);\n        color: var(--c-ink-muted); padding: var(--s-1); line-height: 1; }\n.save:hover { color: var(--c-accent); }\n\n.save-menu { position: absolute; top: calc(100% + var(--s-2)); inset-inline-end: 0; z-index: 20;\n             background: var(--c-surface); border: 1px solid var(--c-border);\n             box-shadow: var(--shadow); min-width: 200px; padding: var(--s-3); text-align: start; }\n.save-menu-title { font-size: var(--t-xs); text-transform: uppercase; letter-spacing: var(--track-wide);\n                    color: var(--c-ink-muted); margin: 0 0 var(--s-2); padding: 0 var(--s-2); }\n.save-menu ul { list-style: none; margin: 0; padding: 0; max-height: 220px; overflow-y: auto; }\n.save-menu li button { display: flex; align-items: center; justify-content: space-between;\n                        gap: var(--s-3); width: 100%; text-align: start; background: none; border: 0;\n                        cursor: pointer; font: inherit; font-size: var(--t-sm); color: var(--c-ink);\n                        padding: var(--s-2); }\n.save-menu li button:hover:not(:disabled) { background: var(--c-surface-sunk); }\n.save-menu li button:disabled { opacity: 0.6; cursor: default; }\n.save-menu .count { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.new-list { display: flex; align-items: center; gap: var(--s-2); width: 100%; background: none;\n            border: 0; border-top: 1px solid var(--c-border); cursor: pointer; font: inherit;\n            font-size: var(--t-sm); color: var(--c-accent); padding: var(--s-3) var(--s-2) 0;\n            margin-top: var(--s-2); }\n.new-list .plus { font-size: var(--t-lg); line-height: 1; }\n\n.new-list-form { display: grid; gap: var(--s-3); padding: var(--s-1); }\n.new-list-form input { font: inherit; font-size: var(--t-sm); padding: var(--s-2) var(--s-3);\n                        border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.new-list-form .row { display: flex; align-items: center; gap: var(--s-3); }\n.new-list-form .btn-sm { flex: none; font: inherit; font-size: var(--t-xs); font-weight: var(--w-semibold);\n                          padding: var(--s-2) var(--s-4); background: var(--c-accent); color: #fff;\n                          border: 0; cursor: pointer; }\n.new-list-form .link { background: none; border: 0; cursor: pointer; font-size: var(--t-xs);\n                        color: var(--c-ink-muted); text-decoration: underline;\n                        text-underline-offset: 2px; padding: 0; }\n\n// --------------------------------------------------------- delivery speed\n.delivery { border: 0; padding: var(--s-5) 0 0; margin: var(--s-4) 0 0;\n            border-top: 1px solid var(--c-border); display: grid; gap: var(--s-3); }\nlegend { font-size: var(--t-xs); text-transform: uppercase;\n         letter-spacing: var(--track-wide); color: var(--c-ink-soft); padding: 0; }\n.speed { display: grid; grid-template-columns: auto 1fr auto; gap: var(--s-3);\n         align-items: baseline; font-size: var(--t-sm); cursor: pointer;\n         border: 1px solid var(--c-border); border-radius: var(--radius);\n         padding: var(--s-3) var(--s-4); }\n.speed:has(input:checked) { border-color: var(--c-accent); }\n.speed input { accent-color: var(--c-accent); }\n.speed-name { display: grid; gap: 2px; }\n.speed-name em { font-style: normal; font-size: var(--t-xs); color: var(--c-ink-muted); }\n.speed-cost { font-variant-numeric: tabular-nums; }\n.nudge { font-size: var(--t-xs); color: var(--c-gold); margin-top: calc(var(--s-2) * -1); }\n\n// ------------------------------------------------------------------- rail\n.rail { background: var(--c-surface); border: 1px solid var(--c-border);\n        padding: var(--s-5); position: sticky; top: calc(var(--header-h) + var(--s-5)); }\n.rail h2 { font-size: var(--t-xs); text-transform: uppercase;\n           letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n           font-weight: var(--w-semibold); padding-bottom: var(--s-3);\n           margin-bottom: var(--s-4); border-bottom: 1px solid var(--c-border); }\n.rail h2 span { font-weight: var(--w-regular); text-transform: none; letter-spacing: 0; }\n\ndl { display: grid; grid-template-columns: 1fr auto; gap: var(--s-3) var(--s-4);\n     font-size: var(--t-sm); margin: 0; }\ndd { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\ns { color: var(--c-ink-muted); margin-inline-end: var(--s-2); }\n.free { color: var(--c-success); font-weight: var(--w-semibold); }\n.save { color: var(--c-discount); }\n.grand { font-size: var(--t-base); font-weight: var(--w-semibold);\n         padding-top: var(--s-3); border-top: 1px solid var(--c-border); }\n.tax { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-3); }\n.fine { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-3);\n        text-align: center; }\n\n.btn { display: block; width: 100%; text-align: center; text-decoration: none;\n       border: 0; cursor: pointer; font: inherit; font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide);\n       padding: var(--s-4) var(--s-6); color: #fff; background: var(--c-ink);\n       margin-top: var(--s-5); }\n.btn.primary { background: var(--c-accent); }\n.btn.primary:hover { background: var(--c-accent-hover); }\n.btn.disabled { opacity: 0.55; pointer-events: none; }\n\n// ------------------------------------------------------------------ empty\n.empty { max-width: 30rem; margin-inline: auto; text-align: center;\n         background: var(--c-surface); border: 1px solid var(--c-border);\n         padding: var(--s-16) var(--s-6); display: grid; gap: var(--s-4);\n         justify-items: center; }\n.empty h1 { font-family: var(--f-display); font-size: var(--t-2xl);\n            font-weight: var(--w-regular); }\n.empty p { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.empty .btn { width: auto; background: var(--c-accent); padding-inline: var(--s-8); }\n\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3) var(--s-4);\n         margin-bottom: var(--s-5); }\n"] }]
    }], () => [], { onEscapeKey: [{
            type: HostListener,
            args: ['document:keydown.escape']
        }], onDocumentClick: [{
            type: HostListener,
            args: ['document:click', ['$event']]
        }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(CartPageComponent, { className: "CartPageComponent", filePath: "src/app/features/cart/cart.page.ts", lineNumber: 34 }); })();
