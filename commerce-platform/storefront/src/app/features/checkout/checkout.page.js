import { Component, ChangeDetectionStrategy, inject, afterNextRender } from '@angular/core';
import { CheckoutHeaderComponent } from '../../shared/checkout-header/checkout-header';
import { TrustFooterComponent } from '../../shared/trust-footer/trust-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { CartStore } from '../cart/cart.store';
import { AuthStore } from '../user/auth.store';
import { CheckoutStore } from './checkout.store';
import { AddressStepComponent } from './address-step/address-step';
import { PaymentStepComponent } from './payment-step/payment-step';
import { OrderSummaryComponent } from './order-summary/order-summary';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 11);
    i0.ɵɵtext(1, "Payment confirmed. Your GST invoice is on its way by email.");
    i0.ɵɵelementEnd();
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 11);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const order_r1 = i0.ɵɵnextContext(2);
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Please keep ", ctx_r1.money(order_r1.grandTotal), " ready for the courier.");
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 11);
    i0.ɵɵtext(1, " We are waiting for your bank to confirm the payment. This usually takes a few seconds, and we will email you either way. ");
    i0.ɵɵelementEnd();
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_0_Template, 2, 0, "p", 11)(1, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_1_Template, 2, 1, "p", 11)(2, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Conditional_2_Template, 2, 0, "p", 11);
} if (rf & 2) {
    const payment_r3 = ctx;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵconditional(ctx_r1.paidFor(payment_r3.status) ? 0 : payment_r3.methodType === "COD" ? 1 : 2);
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_For_4_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 12);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const consignment_r4 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Invoice ", consignment_r4.invoiceNumber);
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_For_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, CheckoutPageComponent_Conditional_2_Conditional_5_For_4_Conditional_0_Template, 2, 1, "p", 12);
} if (rf & 2) {
    const consignment_r4 = ctx.$implicit;
    i0.ɵɵconditional(consignment_r4.invoiceNumber ? 0 : -1);
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 7)(1, "p")(2, "strong");
    i0.ɵɵtext(3, "Save this link.");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(4, " It is the only way to track this order without an account.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "code");
    i0.ɵɵtext(6);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const order_r1 = i0.ɵɵnextContext();
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(6);
    i0.ɵɵtextInterpolate(ctx_r1.trackingLink(order_r1));
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "a", 10);
    i0.ɵɵtext(1, "View my orders");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵproperty("href", ctx_r1.path("account"), i0.ɵɵsanitizeUrl);
} }
function CheckoutPageComponent_Conditional_2_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(2, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_2_Template, 3, 1);
    i0.ɵɵrepeaterCreate(3, CheckoutPageComponent_Conditional_2_Conditional_5_For_4_Template, 1, 1, null, null, _forTrack0);
    i0.ɵɵconditionalCreate(5, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_5_Template, 7, 1, "div", 7);
    i0.ɵɵelementStart(6, "div", 8)(7, "a", 9);
    i0.ɵɵtext(8, "Continue shopping");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(9, CheckoutPageComponent_Conditional_2_Conditional_5_Conditional_9_Template, 2, 1, "a", 10);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_4_0;
    const order_r1 = ctx;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2("", order_r1.orderNumber, " \u00B7 ", ctx_r1.money(order_r1.grandTotal));
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_4_0 = ctx_r1.store.payment()) ? 2 : -1, tmp_4_0);
    i0.ɵɵadvance();
    i0.ɵɵrepeater(order_r1.consignments);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(order_r1.guestLookupToken ? 5 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("href", ctx_r1.path("c/women"), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.auth.isSignedIn() ? 9 : -1);
} }
function CheckoutPageComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 2)(1, "p", 5);
    i0.ɵɵtext(2, "\u2713");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "h1");
    i0.ɵɵtext(4, "Order placed");
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(5, CheckoutPageComponent_Conditional_2_Conditional_5_Template, 10, 6);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_1_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵconditional((tmp_1_0 = ctx_r1.store.order()) ? 5 : -1, tmp_1_0);
} }
function CheckoutPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "section", 2)(1, "h1");
    i0.ɵɵtext(2, "Your bag is empty");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "p", 11);
    i0.ɵɵtext(4, "There is nothing here to check out.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "div", 8)(6, "a", 9);
    i0.ɵɵtext(7, "Start shopping");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(6);
    i0.ɵɵproperty("href", ctx_r1.path("c/women"), i0.ɵɵsanitizeUrl);
} }
function CheckoutPageComponent_Conditional_4_Conditional_2_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 14);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const message_r5 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(message_r5);
} }
function CheckoutPageComponent_Conditional_4_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, CheckoutPageComponent_Conditional_4_Conditional_2_Conditional_0_Template, 2, 1, "p", 14);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵconditional(ctx_r1.store.step() === "address" ? 0 : -1);
} }
function CheckoutPageComponent_Conditional_4_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "app-address-step", 15);
    i0.ɵɵlistener("confirmed", function CheckoutPageComponent_Conditional_4_Conditional_3_Template_app_address_step_confirmed_0_listener($event) { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.onAddress($event)); });
    i0.ɵɵelementEnd();
} }
function CheckoutPageComponent_Conditional_4_Conditional_4_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "strong");
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const address_r8 = ctx;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate3("", address_r8.line1, ", ", address_r8.city, " ", address_r8.postalCode);
} }
function CheckoutPageComponent_Conditional_4_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    const _r7 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 16);
    i0.ɵɵtext(1, " Delivering to ");
    i0.ɵɵconditionalCreate(2, CheckoutPageComponent_Conditional_4_Conditional_4_Conditional_2_Template, 2, 3, "strong");
    i0.ɵɵelementStart(3, "button", 17);
    i0.ɵɵlistener("click", function CheckoutPageComponent_Conditional_4_Conditional_4_Template_button_click_3_listener() { i0.ɵɵrestoreView(_r7); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.store.backToAddress()); });
    i0.ɵɵtext(4, "Change");
    i0.ɵɵelementEnd()();
    i0.ɵɵelement(5, "app-payment-step");
} if (rf & 2) {
    let tmp_2_0;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional((tmp_2_0 = ctx_r1.store.address()) ? 2 : -1, tmp_2_0);
} }
function CheckoutPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 3)(1, "div", 13);
    i0.ɵɵconditionalCreate(2, CheckoutPageComponent_Conditional_4_Conditional_2_Template, 1, 1);
    i0.ɵɵconditionalCreate(3, CheckoutPageComponent_Conditional_4_Conditional_3_Template, 1, 0, "app-address-step")(4, CheckoutPageComponent_Conditional_4_Conditional_4_Template, 6, 1);
    i0.ɵɵelementEnd();
    i0.ɵɵelement(5, "app-order-summary");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_1_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵconditional((tmp_1_0 = ctx_r1.store.error()) ? 2 : -1, tmp_1_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.store.step() === "address" ? 3 : 4);
} }
function CheckoutPageComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    const _r9 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "div", 4)(1, "div", 18)(2, "h2", 19);
    i0.ɵɵtext(3, "Your total has changed");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "p");
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(6, "button", 20);
    i0.ɵɵlistener("click", function CheckoutPageComponent_Conditional_5_Template_button_click_6_listener() { i0.ɵɵrestoreView(_r9); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.store.dismissNotice()); });
    i0.ɵɵtext(7, "Got it");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    i0.ɵɵadvance(5);
    i0.ɵɵtextInterpolate(ctx);
} }
/**
 * Checkout.
 *
 * <p>A shell over two steps and a confirmation. It owns no money logic of its
 * own — the steps read the server's cart, and the store owns the ordering of
 * placement and payment.
 *
 * <p>Client-rendered: it needs the cart, possibly a session, and has nothing a
 * crawler should ever see.
 */
export class CheckoutPageComponent {
    store = inject(CheckoutStore);
    cart = inject(CartStore);
    auth = inject(AuthStore);
    context = inject(StoreContextService);
    constructor() {
        afterNextRender(async () => {
            await this.cart.restore();
            await this.cart.loadOptions();
            // An order already placed but unpaid outranks starting over.
            await this.store.resume();
        });
    }
    stage = () => this.store.step() === 'address' ? 'address' : 'payment';
    onAddress(address) {
        this.store.useAddress(address);
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    path(page) {
        return this.context.path(page);
    }
    trackingLink(order) {
        return `${location.origin}${this.path('orders/' + order.orderNumber)}`
            + `?token=${order.guestLookupToken}`;
    }
    paidFor(status) {
        return status === 'AUTHORIZED' || status === 'CAPTURED';
    }
    static ɵfac = function CheckoutPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CheckoutPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: CheckoutPageComponent, selectors: [["app-checkout-page"]], decls: 7, vars: 3, consts: [[3, "stage"], ["id", "main", 1, "wrap"], [1, "confirm"], [1, "layout"], ["role", "presentation", 1, "scrim"], ["aria-hidden", "true", 1, "tick"], [1, "number"], [1, "token"], [1, "actions"], [1, "btn", 3, "href"], [1, "btn", "ghost", 3, "href"], [1, "lede"], [1, "invoice"], [1, "steps"], ["role", "alert", 1, "error"], [3, "confirmed"], [1, "back"], ["type", "button", 3, "click"], ["role", "alertdialog", "aria-modal", "true", "aria-labelledby", "notice-h", 1, "modal"], ["id", "notice-h"], ["type", "button", 1, "btn", 3, "click"]], template: function CheckoutPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-checkout-header", 0);
            i0.ɵɵelementStart(1, "main", 1);
            i0.ɵɵconditionalCreate(2, CheckoutPageComponent_Conditional_2_Template, 6, 1, "section", 2)(3, CheckoutPageComponent_Conditional_3_Template, 8, 1, "section", 2)(4, CheckoutPageComponent_Conditional_4_Template, 6, 2, "div", 3);
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(5, CheckoutPageComponent_Conditional_5_Template, 8, 1, "div", 4);
            i0.ɵɵelement(6, "app-trust-footer");
        } if (rf & 2) {
            let tmp_2_0;
            i0.ɵɵproperty("stage", ctx.stage());
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.store.step() === "placed" ? 2 : ctx.cart.isEmpty() ? 3 : 4);
            i0.ɵɵadvance(3);
            i0.ɵɵconditional((tmp_2_0 = ctx.store.notice()) ? 5 : -1, tmp_2_0);
        } }, dependencies: [CheckoutHeaderComponent, TrustFooterComponent, AddressStepComponent,
            PaymentStepComponent, OrderSummaryComponent], styles: [".wrap[_ngcontent-%COMP%] { max-width: var(--%NS%container); margin-inline: auto;\n        padding: var(--%NS%s-6) var(--%NS%s-5) var(--%NS%s-12); }\n\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5); align-items: start; }\n@media (min-width: 1000px) { .layout[_ngcontent-%COMP%] { grid-template-columns: 1fr 23rem; } }\n\n.steps[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-4); }\n\n//[_ngcontent-%COMP%]   The[_ngcontent-%COMP%]   address[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   restated[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   payment[_ngcontent-%COMP%]   step[_ngcontent-%COMP%]   so[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   customer[_ngcontent-%COMP%]   never[_ngcontent-%COMP%]   has[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   go\n//[_ngcontent-%COMP%]   back[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   check[_ngcontent-%COMP%]   where[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   sending[_ngcontent-%COMP%]   it.\n.back[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; align-items: baseline; gap: var(--%NS%s-2);\n        font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n        background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n        padding: var(--%NS%s-4) var(--%NS%s-5); }\n.back[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { color: var(--%NS%c-ink); font-weight: var(--%NS%w-medium); }\n.back[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font: inherit;\n               font-size: var(--%NS%t-sm); color: var(--%NS%c-accent); padding: 0;\n               margin-inline-start: auto; }\n.back[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { text-decoration: underline; }\n\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4); }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------[_ngcontent-%COMP%]   confirmation\n.confirm[_ngcontent-%COMP%] { max-width: 34rem; margin-inline: auto; text-align: center;\n           background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n           padding: var(--%NS%s-10) var(--%NS%s-6); }\n.tick[_ngcontent-%COMP%] { width: 48px; height: 48px; margin: 0 auto var(--%NS%s-5); border-radius: 50%;\n        display: grid; place-items: center; font-size: var(--%NS%t-xl);\n        background: var(--%NS%c-success); color: #fff; }\n.confirm[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl);\n              font-weight: var(--%NS%w-regular); }\n.number[_ngcontent-%COMP%] { margin-top: var(--%NS%s-3); font-size: var(--%NS%t-base);\n          font-weight: var(--%NS%w-semibold); font-variant-numeric: tabular-nums; }\n.lede[_ngcontent-%COMP%] { margin-top: var(--%NS%s-4); font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.invoice[_ngcontent-%COMP%] { margin-top: var(--%NS%s-2); font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.token[_ngcontent-%COMP%] { margin-top: var(--%NS%s-6); padding: var(--%NS%s-4); text-align: start;\n         background: var(--%NS%c-surface-warm); font-size: var(--%NS%t-sm); }\n.token[_ngcontent-%COMP%]   code[_ngcontent-%COMP%] { display: block; margin-top: var(--%NS%s-2); font-size: var(--%NS%t-xs);\n              word-break: break-all; color: var(--%NS%c-ink-soft); }\n\n.actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); justify-content: center;\n           flex-wrap: wrap; margin-top: var(--%NS%s-8); }\n.btn[_ngcontent-%COMP%] { display: inline-block; text-align: center; text-decoration: none;\n       border: 0; cursor: pointer; font: inherit; font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       padding: var(--%NS%s-4) var(--%NS%s-6); color: #fff; background: var(--%NS%c-accent); }\n.btn[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n.btn.ghost[_ngcontent-%COMP%] { background: transparent; color: var(--%NS%c-ink);\n             border: 1px solid var(--%NS%c-border-strong); }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------------[_ngcontent-%COMP%]   modal\n.scrim[_ngcontent-%COMP%] { position: fixed; inset: 0; z-index: 50; display: grid; place-items: center;\n         background: rgb(42 31 28 / 0.5); padding: var(--%NS%s-5); }\n.modal[_ngcontent-%COMP%] { background: var(--%NS%c-surface); max-width: 26rem; width: 100%;\n         padding: var(--%NS%s-6); display: grid; gap: var(--%NS%s-4);\n         box-shadow: var(--%NS%shadow); }\n.modal[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n            font-weight: var(--%NS%w-regular); }\n.modal[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.modal[_ngcontent-%COMP%]   .btn[_ngcontent-%COMP%] { justify-self: end; }\n\n@media (prefers-reduced-motion: no-preference) {\n  .modal[_ngcontent-%COMP%] { animation: rise 160ms var(--%NS%ease); }\n  @keyframes rise { from { opacity: 0; transform: translateY(6px); } }\n}"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CheckoutPageComponent, [{
        type: Component,
        args: [{ selector: 'app-checkout-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [CheckoutHeaderComponent, TrustFooterComponent, AddressStepComponent,
                    PaymentStepComponent, OrderSummaryComponent], template: "<app-checkout-header [stage]=\"stage()\" />\n\n<main id=\"main\" class=\"wrap\">\n\n  @if (store.step() === 'placed') {\n    <section class=\"confirm\">\n      <p class=\"tick\" aria-hidden=\"true\">\u2713</p>\n      <h1>Order placed</h1>\n\n      @if (store.order(); as order) {\n        <p class=\"number\">{{ order.orderNumber }} \u00B7 {{ money(order.grandTotal) }}</p>\n\n        @if (store.payment(); as payment) {\n          @if (paidFor(payment.status)) {\n            <p class=\"lede\">Payment confirmed. Your GST invoice is on its way by email.</p>\n          } @else if (payment.methodType === 'COD') {\n            <p class=\"lede\">Please keep {{ money(order.grandTotal) }} ready for the courier.</p>\n          } @else {\n            <!-- Pending is the truth here, not a delay to paper over: the\n                 provider authorises in the browser and confirms by webhook. -->\n            <p class=\"lede\">\n              We are waiting for your bank to confirm the payment. This usually\n              takes a few seconds, and we will email you either way.\n            </p>\n          }\n        }\n\n        @for (consignment of order.consignments; track consignment.id) {\n          @if (consignment.invoiceNumber) {\n            <p class=\"invoice\">Invoice {{ consignment.invoiceNumber }}</p>\n          }\n        }\n\n        @if (order.guestLookupToken) {\n          <div class=\"token\">\n            <p><strong>Save this link.</strong> It is the only way to track this\n               order without an account.</p>\n            <code>{{ trackingLink(order) }}</code>\n          </div>\n        }\n\n        <div class=\"actions\">\n          <a class=\"btn\" [href]=\"path('c/women')\">Continue shopping</a>\n          @if (auth.isSignedIn()) {\n            <a class=\"btn ghost\" [href]=\"path('account')\">View my orders</a>\n          }\n        </div>\n      }\n    </section>\n\n  } @else if (cart.isEmpty()) {\n    <section class=\"confirm\">\n      <h1>Your bag is empty</h1>\n      <p class=\"lede\">There is nothing here to check out.</p>\n      <div class=\"actions\">\n        <a class=\"btn\" [href]=\"path('c/women')\">Start shopping</a>\n      </div>\n    </section>\n\n  } @else {\n    <div class=\"layout\">\n      <div class=\"steps\">\n        @if (store.error(); as message) {\n          @if (store.step() === 'address') {\n            <p class=\"error\" role=\"alert\">{{ message }}</p>\n          }\n        }\n\n        @if (store.step() === 'address') {\n          <app-address-step (confirmed)=\"onAddress($event)\" />\n        } @else {\n          <p class=\"back\">\n            Delivering to\n            @if (store.address(); as address) {\n              <strong>{{ address.line1 }}, {{ address.city }} {{ address.postalCode }}</strong>\n            }\n            <button type=\"button\" (click)=\"store.backToAddress()\">Change</button>\n          </p>\n          <app-payment-step />\n        }\n      </div>\n\n      <app-order-summary />\n    </div>\n  }\n</main>\n\n<!-- Raised rather than applied quietly: a total that moves between screens is\n     the moment a customer stops trusting the number. -->\n@if (store.notice(); as message) {\n  <div class=\"scrim\" role=\"presentation\">\n    <div class=\"modal\" role=\"alertdialog\" aria-modal=\"true\" aria-labelledby=\"notice-h\">\n      <h2 id=\"notice-h\">Your total has changed</h2>\n      <p>{{ message }}</p>\n      <button type=\"button\" class=\"btn\" (click)=\"store.dismissNotice()\">Got it</button>\n    </div>\n  </div>\n}\n\n<app-trust-footer />\n", styles: [".wrap { max-width: var(--container); margin-inline: auto;\n        padding: var(--s-6) var(--s-5) var(--s-12); }\n\n.layout { display: grid; gap: var(--s-5); align-items: start; }\n@media (min-width: 1000px) { .layout { grid-template-columns: 1fr 23rem; } }\n\n.steps { display: grid; gap: var(--s-4); }\n\n// The address is restated on the payment step so the customer never has to go\n// back to check where they are sending it.\n.back { display: flex; flex-wrap: wrap; align-items: baseline; gap: var(--s-2);\n        font-size: var(--t-sm); color: var(--c-ink-soft);\n        background: var(--c-surface); border: 1px solid var(--c-border);\n        padding: var(--s-4) var(--s-5); }\n.back strong { color: var(--c-ink); font-weight: var(--w-medium); }\n.back button { background: none; border: 0; cursor: pointer; font: inherit;\n               font-size: var(--t-sm); color: var(--c-accent); padding: 0;\n               margin-inline-start: auto; }\n.back button:hover { text-decoration: underline; }\n\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3) var(--s-4); }\n\n// ------------------------------------------------------------ confirmation\n.confirm { max-width: 34rem; margin-inline: auto; text-align: center;\n           background: var(--c-surface); border: 1px solid var(--c-border);\n           padding: var(--s-10) var(--s-6); }\n.tick { width: 48px; height: 48px; margin: 0 auto var(--s-5); border-radius: 50%;\n        display: grid; place-items: center; font-size: var(--t-xl);\n        background: var(--c-success); color: #fff; }\n.confirm h1 { font-family: var(--f-display); font-size: var(--t-2xl);\n              font-weight: var(--w-regular); }\n.number { margin-top: var(--s-3); font-size: var(--t-base);\n          font-weight: var(--w-semibold); font-variant-numeric: tabular-nums; }\n.lede { margin-top: var(--s-4); font-size: var(--t-sm); color: var(--c-ink-soft); }\n.invoice { margin-top: var(--s-2); font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.token { margin-top: var(--s-6); padding: var(--s-4); text-align: start;\n         background: var(--c-surface-warm); font-size: var(--t-sm); }\n.token code { display: block; margin-top: var(--s-2); font-size: var(--t-xs);\n              word-break: break-all; color: var(--c-ink-soft); }\n\n.actions { display: flex; gap: var(--s-3); justify-content: center;\n           flex-wrap: wrap; margin-top: var(--s-8); }\n.btn { display: inline-block; text-align: center; text-decoration: none;\n       border: 0; cursor: pointer; font: inherit; font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide);\n       padding: var(--s-4) var(--s-6); color: #fff; background: var(--c-accent); }\n.btn:hover { background: var(--c-accent-hover); }\n.btn.ghost { background: transparent; color: var(--c-ink);\n             border: 1px solid var(--c-border-strong); }\n\n// ------------------------------------------------------------------ modal\n.scrim { position: fixed; inset: 0; z-index: 50; display: grid; place-items: center;\n         background: rgb(42 31 28 / 0.5); padding: var(--s-5); }\n.modal { background: var(--c-surface); max-width: 26rem; width: 100%;\n         padding: var(--s-6); display: grid; gap: var(--s-4);\n         box-shadow: var(--shadow); }\n.modal h2 { font-family: var(--f-display); font-size: var(--t-lg);\n            font-weight: var(--w-regular); }\n.modal p { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.modal .btn { justify-self: end; }\n\n@media (prefers-reduced-motion: no-preference) {\n  .modal { animation: rise 160ms var(--ease); }\n  @keyframes rise { from { opacity: 0; transform: translateY(6px); } }\n}\n"] }]
    }], () => [], null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(CheckoutPageComponent, { className: "CheckoutPageComponent", filePath: "src/app/features/checkout/checkout.page.ts", lineNumber: 32 }); })();
