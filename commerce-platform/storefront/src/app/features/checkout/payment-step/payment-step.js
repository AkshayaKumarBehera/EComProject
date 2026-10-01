import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { StoreContextService } from '../../../core/store-context';
import { formatMoney } from '../../../core/money';
import { CartStore } from '../../cart/cart.store';
import { CheckoutStore } from '../checkout.store';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
function PaymentStepComponent_For_7_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "li")(1, "button", 8);
    i0.ɵɵdomListener("click", function PaymentStepComponent_For_7_Template_button_click_1_listener() { const method_r2 = i0.ɵɵrestoreView(_r1).$implicit; const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.choose(method_r2.id)); });
    i0.ɵɵdomElementStart(2, "span", 9);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "span");
    i0.ɵɵtext(5);
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const method_r2 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵclassProp("on", ctx_r2.active() === method_r2.id);
    i0.ɵɵdomProperty("disabled", !ctx_r2.available(method_r2.id));
    i0.ɵɵattribute("aria-current", ctx_r2.active() === method_r2.id ? "true" : null);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(method_r2.icon);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(method_r2.label);
} }
function PaymentStepComponent_Conditional_8_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 10);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const option_r4 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(option_r4.unavailableReason);
} }
function PaymentStepComponent_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, PaymentStepComponent_Conditional_8_Conditional_0_Template, 2, 1, "p", 10);
} if (rf & 2) {
    const option_r4 = ctx;
    i0.ɵɵconditional(!option_r4.available && option_r4.unavailableReason ? 0 : -1);
} }
function PaymentStepComponent_Case_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3");
    i0.ɵɵtext(1, "Pay by UPI");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "p", 11);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "p", 12)(5, "label", 13);
    i0.ɵɵtext(6, "UPI ID ");
    i0.ɵɵdomElementStart(7, "span", 14);
    i0.ɵɵtext(8, "(optional)");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElement(9, "input", 15);
    i0.ɵɵdomElementStart(10, "small");
    i0.ɵɵtext(11, "Leave this blank to scan a QR code or choose your app on the next screen.");
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1(" Approve ", ctx_r2.money(ctx_r2.payable), " in your UPI app. Works with GPay, PhonePe, Paytm, BHIM and any other UPI app. ");
} }
function PaymentStepComponent_Case_11_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3");
    i0.ɵɵtext(1, "Credit or debit card");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "p", 11);
    i0.ɵɵtext(3, " Visa, Mastercard, RuPay, American Express and Diners Club. ");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "p", 16);
    i0.ɵɵtext(5, " Your card details are entered on our payment provider's secure page, never on ours. We only ever see whether the payment succeeded. ");
    i0.ɵɵdomElementEnd();
} }
function PaymentStepComponent_Case_12_For_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "label", 19);
    i0.ɵɵdomElement(1, "input", 21);
    i0.ɵɵdomElementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const bank_r5 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("value", bank_r5);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(bank_r5);
} }
function PaymentStepComponent_Case_12_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3");
    i0.ɵɵtext(1, "Net banking");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "p", 11);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "fieldset", 17)(5, "legend", 18);
    i0.ɵɵtext(6, "Bank");
    i0.ɵɵdomElementEnd();
    i0.ɵɵrepeaterCreate(7, PaymentStepComponent_Case_12_For_8_Template, 4, 2, "label", 19, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(9, "p", 20);
    i0.ɵɵtext(10, "Every other major bank is available on the next screen.");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("Choose your bank and approve ", ctx_r2.money(ctx_r2.payable), ".");
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(ctx_r2.banks);
} }
function PaymentStepComponent_Case_13_For_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "label", 19);
    i0.ɵɵdomElement(1, "input", 22);
    i0.ɵɵdomElementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const wallet_r6 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("value", wallet_r6);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(wallet_r6);
} }
function PaymentStepComponent_Case_13_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3");
    i0.ɵɵtext(1, "Wallets");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "p", 11);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "fieldset", 17)(5, "legend", 18);
    i0.ɵɵtext(6, "Wallet");
    i0.ɵɵdomElementEnd();
    i0.ɵɵrepeaterCreate(7, PaymentStepComponent_Case_13_For_8_Template, 4, 2, "label", 19, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("Pay ", ctx_r2.money(ctx_r2.payable), " from a wallet balance.");
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(ctx_r2.wallets);
} }
function PaymentStepComponent_Case_14_Conditional_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const option_r7 = i0.ɵɵnextContext();
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵtextInterpolate1(" A handling fee of ", ctx_r2.money(option_r7.surcharge), " applies and is already included in the amount above. ");
} }
function PaymentStepComponent_Case_14_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 11);
    i0.ɵɵtext(1);
    i0.ɵɵconditionalCreate(2, PaymentStepComponent_Case_14_Conditional_2_Conditional_2_Template, 1, 1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r2 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" Pay ", ctx_r2.money(ctx_r2.payable), " to the courier when your order arrives. ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx.surcharge > 0 ? 2 : -1);
} }
function PaymentStepComponent_Case_14_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3");
    i0.ɵɵtext(1, "Cash on delivery");
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(2, PaymentStepComponent_Case_14_Conditional_2_Template, 3, 2, "p", 11);
    i0.ɵɵdomElementStart(3, "p", 20);
    i0.ɵɵtext(4, " Please keep the exact amount ready. Cards are not accepted at the door. ");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    let tmp_1_0;
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵconditional((tmp_1_0 = ctx_r2.cod()) ? 2 : -1, tmp_1_0);
} }
function PaymentStepComponent_Conditional_15_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 5);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
/**
 * Step two: how it gets paid for.
 *
 * <p>The mode rail mirrors how Indian checkouts are read — UPI first, because
 * that is how most of these orders will actually be paid.
 *
 * <p>What this page deliberately does not do is take card numbers. Rendering a
 * PAN and CVV field here would put this storefront and its backend inside PCI
 * DSS scope for no benefit: the gateway's own sheet collects those fields on
 * its domain and returns a token. So each mode collects only what is genuinely
 * useful to pass along — a UPI handle, a bank preference — and the sensitive
 * part happens where it belongs.
 */
export class PaymentStepComponent {
    checkout = inject(CheckoutStore);
    cart = inject(CartStore);
    context = inject(StoreContextService);
    methods = [
        { id: 'UPI', label: 'UPI', icon: '▣' },
        { id: 'CARD', label: 'Cards', icon: '▭' },
        { id: 'NETBANKING', label: 'Net banking', icon: '🏛' },
        { id: 'WALLET', label: 'Wallet', icon: '👛' },
        { id: 'COD', label: 'Cash on delivery', icon: '₹' },
    ];
    banks = ['ICICI Bank', 'State Bank of India', 'HDFC Bank',
        'Axis Bank', 'Kotak Mahindra', 'Yes Bank'];
    wallets = ['Amazon Pay', 'PhonePe', 'Mobikwik'];
    active = signal('UPI', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "active" }] : /* istanbul ignore next */ []));
    /** COD is offered by the store, priced by the store, and can be withdrawn by it. */
    cod = computed(() => this.cart.paymentOptions().find(o => o.method === 'COD') ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "cod" }] : /* istanbul ignore next */ []));
    available(method) {
        return method === 'COD' ? (this.cod()?.available ?? true) : true;
    }
    async choose(method) {
        if (!this.available(method))
            return;
        this.active.set(method);
        await this.checkout.chooseMethod(method);
    }
    async pay() {
        // The rail selection and the priced method can drift if the customer never
        // clicked one — commit the visible choice before charging against it.
        if (this.checkout.choice() !== this.active()) {
            await this.checkout.chooseMethod(this.active());
        }
        await this.checkout.payNow();
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    get payable() {
        return this.cart.cart()?.grandTotal ?? 0;
    }
    static ɵfac = function PaymentStepComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || PaymentStepComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: PaymentStepComponent, selectors: [["app-payment-step"]], decls: 20, vars: 6, consts: [[1, "step"], [1, "head"], [1, "split"], ["aria-label", "Payment methods", 1, "rail"], [1, "panel"], ["role", "alert", 1, "error"], ["type", "button", 1, "btn", "primary", 3, "click", "disabled"], [1, "fine"], ["type", "button", 3, "click", "disabled"], ["aria-hidden", "true", 1, "icon"], [1, "unavailable"], [1, "lede"], [1, "field"], ["for", "upiId"], [1, "opt"], ["id", "upiId", "name", "upiId", "placeholder", "yourname@bank", "autocomplete", "off", "spellcheck", "false"], [1, "secured"], [1, "banks"], [1, "sr"], [1, "chip"], [1, "small"], ["type", "radio", "name", "bank", 3, "value"], ["type", "radio", "name", "wallet", 3, "value"]], template: function PaymentStepComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "section", 0)(1, "h2", 1);
            i0.ɵɵtext(2, "Modes of payment");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(3, "div", 2)(4, "nav", 3)(5, "ul");
            i0.ɵɵrepeaterCreate(6, PaymentStepComponent_For_7_Template, 6, 6, "li", null, _forTrack0);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(8, PaymentStepComponent_Conditional_8_Template, 1, 1);
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(9, "div", 4);
            i0.ɵɵconditionalCreate(10, PaymentStepComponent_Case_10_Template, 12, 1)(11, PaymentStepComponent_Case_11_Template, 6, 0)(12, PaymentStepComponent_Case_12_Template, 11, 1)(13, PaymentStepComponent_Case_13_Template, 9, 1)(14, PaymentStepComponent_Case_14_Template, 5, 1);
            i0.ɵɵconditionalCreate(15, PaymentStepComponent_Conditional_15_Template, 2, 1, "p", 5);
            i0.ɵɵdomElementStart(16, "button", 6);
            i0.ɵɵdomListener("click", function PaymentStepComponent_Template_button_click_16_listener() { return ctx.pay(); });
            i0.ɵɵtext(17);
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(18, "p", 7);
            i0.ɵɵtext(19);
            i0.ɵɵdomElementEnd()()()();
        } if (rf & 2) {
            let tmp_1_0;
            let tmp_2_0;
            let tmp_3_0;
            i0.ɵɵadvance(6);
            i0.ɵɵrepeater(ctx.methods);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_1_0 = ctx.cod()) ? 8 : -1, tmp_1_0);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_2_0 = ctx.active()) === "UPI" ? 10 : tmp_2_0 === "CARD" ? 11 : tmp_2_0 === "NETBANKING" ? 12 : tmp_2_0 === "WALLET" ? 13 : tmp_2_0 === "COD" ? 14 : -1);
            i0.ɵɵadvance(5);
            i0.ɵɵconditional((tmp_3_0 = ctx.checkout.error()) ? 15 : -1, tmp_3_0);
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("disabled", ctx.checkout.busy() || !ctx.cart.cart()?.calculated);
            i0.ɵɵadvance();
            i0.ɵɵtextInterpolate1(" ", ctx.checkout.busy() ? "Placing your order\u2026" : ctx.active() === "COD" ? "Place order" : "Pay " + ctx.money(ctx.payable), " ");
            i0.ɵɵadvance(2);
            i0.ɵɵtextInterpolate1(" Your order is placed when you ", ctx.active() === "COD" ? "confirm" : "pay", ". Nothing is charged before that. ");
        } }, styles: [".step[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); border: 1px solid var(--%NS%c-border); }\n\n.head[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n        font-weight: var(--%NS%w-semibold); padding: var(--%NS%s-5) var(--%NS%s-6); }\n\n.split[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5); padding: 0 var(--%NS%s-5) var(--%NS%s-5);\n         align-items: start; }\n@media (min-width: 760px) { .split[_ngcontent-%COMP%] { grid-template-columns: 15rem 1fr; } }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   mode[_ngcontent-%COMP%]   rail\n.rail[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border); }\n.rail[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; }\n\n.rail[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { width: 100%; display: flex; align-items: center; gap: var(--%NS%s-3);\n               background: none; border: 0; cursor: pointer; font: inherit;\n               font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n               padding: var(--%NS%s-4) var(--%NS%s-5); text-align: start;\n               // The active marker rides on this edge, so the space is always\n               // reserved and selecting a mode never shifts the list.\n               border-inline-start: 2px solid transparent; }\n.rail[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-surface-sunk); }\n.rail[_ngcontent-%COMP%]   button.on[_ngcontent-%COMP%] { color: var(--%NS%c-accent); font-weight: var(--%NS%w-semibold);\n                  border-inline-start-color: var(--%NS%c-accent);\n                  background: var(--%NS%c-surface-sunk); }\n.rail[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:disabled { opacity: 0.45; cursor: default; text-decoration: line-through; }\n.icon[_ngcontent-%COMP%] { width: 1.25rem; text-align: center; font-size: var(--%NS%t-base); }\n\n.unavailable[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted);\n               padding: var(--%NS%s-3) var(--%NS%s-5); border-top: 1px solid var(--%NS%c-border); }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------[_ngcontent-%COMP%]   method[_ngcontent-%COMP%]   panel\n.panel[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n         padding: var(--%NS%s-6); display: grid; gap: var(--%NS%s-4);\n         align-content: start; }\nh3[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n     font-weight: var(--%NS%w-regular); }\n.lede[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); max-width: 46ch; }\n.small[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.secured[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n           background: var(--%NS%c-surface-warm); padding: var(--%NS%s-4);\n           border-inline-start: 3px solid var(--%NS%c-gold); max-width: 52ch; }\n\n.field[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); margin: 0; max-width: 22rem; }\nlabel[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); }\n.opt[_ngcontent-%COMP%] { text-transform: none; letter-spacing: 0; color: var(--%NS%c-ink-muted); }\ninput[type='text'][_ngcontent-%COMP%], input[_ngcontent-%COMP%]:not([type]) { width: 100%; padding: var(--%NS%s-3); font: inherit;\n        font-size: var(--%NS%t-sm); color: var(--%NS%c-ink); background: var(--%NS%c-surface-sunk);\n        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\ninput[_ngcontent-%COMP%]:focus-visible { outline: 2px solid var(--%NS%c-accent); outline-offset: 1px; }\nsmall[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n.banks[_ngcontent-%COMP%] { border: 0; padding: 0; margin: 0; display: grid; gap: var(--%NS%s-3);\n         grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); }\n.chip[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); cursor: pointer;\n        font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4);\n        border: 1px solid var(--%NS%c-border); border-radius: var(--%NS%radius); }\n.chip[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-border-strong); }\n.chip[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { accent-color: var(--%NS%c-accent); }\n.chip[_ngcontent-%COMP%]:has(input:checked) { border-color: var(--%NS%c-accent); }\n\n.btn[_ngcontent-%COMP%] { justify-self: start; border: 0; cursor: pointer; font: inherit;\n       font-size: var(--%NS%t-xs); text-transform: uppercase;\n       letter-spacing: var(--%NS%track-wide); color: #fff;\n       background: var(--%NS%c-accent); padding: var(--%NS%s-4) var(--%NS%s-8);\n       margin-top: var(--%NS%s-2); min-width: 14rem; }\n.btn[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.55; cursor: default; }\n\n.fine[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4); }\n\n.sr[_ngcontent-%COMP%] { position: absolute; width: 1px; height: 1px; overflow: hidden;\n      clip-path: inset(50%); white-space: nowrap; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(PaymentStepComponent, [{
        type: Component,
        args: [{ selector: 'app-payment-step', changeDetection: ChangeDetectionStrategy.OnPush, template: "<section class=\"step\">\n  <h2 class=\"head\">Modes of payment</h2>\n\n  <div class=\"split\">\n    <nav class=\"rail\" aria-label=\"Payment methods\">\n      <ul>\n        @for (method of methods; track method.id) {\n          <li>\n            <button type=\"button\"\n                    [class.on]=\"active() === method.id\"\n                    [disabled]=\"!available(method.id)\"\n                    [attr.aria-current]=\"active() === method.id ? 'true' : null\"\n                    (click)=\"choose(method.id)\">\n              <span class=\"icon\" aria-hidden=\"true\">{{ method.icon }}</span>\n              <span>{{ method.label }}</span>\n            </button>\n          </li>\n        }\n      </ul>\n\n      @if (cod(); as option) {\n        @if (!option.available && option.unavailableReason) {\n          <!-- Shown rather than hidden: a silently missing COD option is the\n               single most common support question in Indian checkout. -->\n          <p class=\"unavailable\">{{ option.unavailableReason }}</p>\n        }\n      }\n    </nav>\n\n    <div class=\"panel\">\n      @switch (active()) {\n\n        @case ('UPI') {\n          <h3>Pay by UPI</h3>\n          <p class=\"lede\">\n            Approve {{ money(payable) }} in your UPI app. Works with GPay,\n            PhonePe, Paytm, BHIM and any other UPI app.\n          </p>\n          <p class=\"field\">\n            <label for=\"upiId\">UPI ID <span class=\"opt\">(optional)</span></label>\n            <input id=\"upiId\" name=\"upiId\" placeholder=\"yourname&#64;bank\"\n                   autocomplete=\"off\" spellcheck=\"false\">\n            <small>Leave this blank to scan a QR code or choose your app on the\n                   next screen.</small>\n          </p>\n        }\n\n        @case ('CARD') {\n          <h3>Credit or debit card</h3>\n          <p class=\"lede\">\n            Visa, Mastercard, RuPay, American Express and Diners Club.\n          </p>\n          <!-- Stated plainly rather than implied by a missing form: a customer\n               who expects card fields here should know why there aren't any. -->\n          <p class=\"secured\">\n            Your card details are entered on our payment provider's secure page,\n            never on ours. We only ever see whether the payment succeeded.\n          </p>\n        }\n\n        @case ('NETBANKING') {\n          <h3>Net banking</h3>\n          <p class=\"lede\">Choose your bank and approve {{ money(payable) }}.</p>\n          <fieldset class=\"banks\">\n            <legend class=\"sr\">Bank</legend>\n            @for (bank of banks; track bank) {\n              <label class=\"chip\">\n                <input type=\"radio\" name=\"bank\" [value]=\"bank\">\n                <span>{{ bank }}</span>\n              </label>\n            }\n          </fieldset>\n          <p class=\"small\">Every other major bank is available on the next screen.</p>\n        }\n\n        @case ('WALLET') {\n          <h3>Wallets</h3>\n          <p class=\"lede\">Pay {{ money(payable) }} from a wallet balance.</p>\n          <fieldset class=\"banks\">\n            <legend class=\"sr\">Wallet</legend>\n            @for (wallet of wallets; track wallet) {\n              <label class=\"chip\">\n                <input type=\"radio\" name=\"wallet\" [value]=\"wallet\">\n                <span>{{ wallet }}</span>\n              </label>\n            }\n          </fieldset>\n        }\n\n        @case ('COD') {\n          <h3>Cash on delivery</h3>\n          @if (cod(); as option) {\n            <p class=\"lede\">\n              Pay {{ money(payable) }} to the courier when your order arrives.\n              @if (option.surcharge > 0) {\n                A handling fee of {{ money(option.surcharge) }} applies and is\n                already included in the amount above.\n              }\n            </p>\n          }\n          <p class=\"small\">\n            Please keep the exact amount ready. Cards are not accepted at the door.\n          </p>\n        }\n      }\n\n      @if (checkout.error(); as message) {\n        <p class=\"error\" role=\"alert\">{{ message }}</p>\n      }\n\n      <button type=\"button\" class=\"btn primary\" (click)=\"pay()\"\n              [disabled]=\"checkout.busy() || !cart.cart()?.calculated\">\n        {{ checkout.busy()\n           ? 'Placing your order\u2026'\n           : (active() === 'COD' ? 'Place order' : 'Pay ' + money(payable)) }}\n      </button>\n\n      <p class=\"fine\">\n        Your order is placed when you {{ active() === 'COD' ? 'confirm' : 'pay' }}.\n        Nothing is charged before that.\n      </p>\n    </div>\n  </div>\n</section>\n", styles: [".step { background: var(--c-surface-sunk); border: 1px solid var(--c-border); }\n\n.head { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n        font-weight: var(--w-semibold); padding: var(--s-5) var(--s-6); }\n\n.split { display: grid; gap: var(--s-5); padding: 0 var(--s-5) var(--s-5);\n         align-items: start; }\n@media (min-width: 760px) { .split { grid-template-columns: 15rem 1fr; } }\n\n// ------------------------------------------------------------- mode rail\n.rail { background: var(--c-surface); border: 1px solid var(--c-border); }\n.rail ul { list-style: none; margin: 0; padding: 0; }\n\n.rail button { width: 100%; display: flex; align-items: center; gap: var(--s-3);\n               background: none; border: 0; cursor: pointer; font: inherit;\n               font-size: var(--t-sm); color: var(--c-ink-soft);\n               padding: var(--s-4) var(--s-5); text-align: start;\n               // The active marker rides on this edge, so the space is always\n               // reserved and selecting a mode never shifts the list.\n               border-inline-start: 2px solid transparent; }\n.rail button:hover:not(:disabled) { background: var(--c-surface-sunk); }\n.rail button.on { color: var(--c-accent); font-weight: var(--w-semibold);\n                  border-inline-start-color: var(--c-accent);\n                  background: var(--c-surface-sunk); }\n.rail button:disabled { opacity: 0.45; cursor: default; text-decoration: line-through; }\n.icon { width: 1.25rem; text-align: center; font-size: var(--t-base); }\n\n.unavailable { font-size: var(--t-xs); color: var(--c-ink-muted);\n               padding: var(--s-3) var(--s-5); border-top: 1px solid var(--c-border); }\n\n// ----------------------------------------------------------- method panel\n.panel { background: var(--c-surface); border: 1px solid var(--c-border);\n         padding: var(--s-6); display: grid; gap: var(--s-4);\n         align-content: start; }\nh3 { font-family: var(--f-display); font-size: var(--t-lg);\n     font-weight: var(--w-regular); }\n.lede { font-size: var(--t-sm); color: var(--c-ink-soft); max-width: 46ch; }\n.small { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.secured { font-size: var(--t-sm); color: var(--c-ink-soft);\n           background: var(--c-surface-warm); padding: var(--s-4);\n           border-inline-start: 3px solid var(--c-gold); max-width: 52ch; }\n\n.field { display: grid; gap: var(--s-2); margin: 0; max-width: 22rem; }\nlabel { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft); }\n.opt { text-transform: none; letter-spacing: 0; color: var(--c-ink-muted); }\ninput[type='text'], input:not([type]) { width: 100%; padding: var(--s-3); font: inherit;\n        font-size: var(--t-sm); color: var(--c-ink); background: var(--c-surface-sunk);\n        border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\ninput:focus-visible { outline: 2px solid var(--c-accent); outline-offset: 1px; }\nsmall { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n.banks { border: 0; padding: 0; margin: 0; display: grid; gap: var(--s-3);\n         grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); }\n.chip { display: flex; align-items: center; gap: var(--s-3); cursor: pointer;\n        font-size: var(--t-sm); padding: var(--s-3) var(--s-4);\n        border: 1px solid var(--c-border); border-radius: var(--radius); }\n.chip:hover { border-color: var(--c-border-strong); }\n.chip input { accent-color: var(--c-accent); }\n.chip:has(input:checked) { border-color: var(--c-accent); }\n\n.btn { justify-self: start; border: 0; cursor: pointer; font: inherit;\n       font-size: var(--t-xs); text-transform: uppercase;\n       letter-spacing: var(--track-wide); color: #fff;\n       background: var(--c-accent); padding: var(--s-4) var(--s-8);\n       margin-top: var(--s-2); min-width: 14rem; }\n.btn:hover:not(:disabled) { background: var(--c-accent-hover); }\n.btn:disabled { opacity: 0.55; cursor: default; }\n\n.fine { font-size: var(--t-xs); color: var(--c-ink-muted); }\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3) var(--s-4); }\n\n.sr { position: absolute; width: 1px; height: 1px; overflow: hidden;\n      clip-path: inset(50%); white-space: nowrap; }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(PaymentStepComponent, { className: "PaymentStepComponent", filePath: "src/app/features/checkout/payment-step/payment-step.ts", lineNumber: 32 }); })();
