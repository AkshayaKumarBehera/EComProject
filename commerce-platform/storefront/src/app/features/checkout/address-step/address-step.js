import { Component, ChangeDetectionStrategy, inject, signal, output, afterNextRender } from '@angular/core';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { INDIAN_STATES } from '../checkout.models';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
const _forTrack1 = ($index, $item) => $item.code;
function AddressStepComponent_Conditional_1_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 4);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function AddressStepComponent_Conditional_1_For_10_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 10);
    i0.ɵɵtext(1, "Default");
    i0.ɵɵdomElementEnd();
} }
function AddressStepComponent_Conditional_1_For_10_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const address_r4 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(address_r4.line2);
} }
function AddressStepComponent_Conditional_1_For_10_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "li")(1, "label", 7)(2, "input", 8);
    i0.ɵɵdomListener("change", function AddressStepComponent_Conditional_1_For_10_Template_input_change_2_listener() { const address_r4 = i0.ɵɵrestoreView(_r3).$implicit; const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.select(address_r4.id)); });
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "span", 9);
    i0.ɵɵconditionalCreate(4, AddressStepComponent_Conditional_1_For_10_Conditional_4_Template, 2, 0, "span", 10);
    i0.ɵɵdomElementStart(5, "strong");
    i0.ɵɵtext(6);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(7, "span");
    i0.ɵɵtext(8);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(9, AddressStepComponent_Conditional_1_For_10_Conditional_9_Template, 2, 1, "span");
    i0.ɵɵdomElementStart(10, "span");
    i0.ɵɵtext(11);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(12, "span");
    i0.ɵɵtext(13);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(14, "span", 11);
    i0.ɵɵtext(15);
    i0.ɵɵdomElementEnd()()()();
} if (rf & 2) {
    const address_r4 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵclassProp("on", ctx_r1.selectedId() === address_r4.id);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("value", address_r4.id)("checked", ctx_r1.selectedId() === address_r4.id);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(address_r4.defaultShipping ? 4 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(address_r4.recipientName);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(address_r4.line1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(address_r4.line2 ? 9 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate2("", address_r4.city, " \u00A0", address_r4.postalCode);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(address_r4.state);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Mobile \u2014 ", address_r4.phone);
} }
function AddressStepComponent_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "header", 1)(1, "h2");
    i0.ɵɵtext(2, "Select address");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "button", 2);
    i0.ɵɵdomListener("click", function AddressStepComponent_Conditional_1_Template_button_click_3_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.startAdding()); });
    i0.ɵɵdomElementStart(4, "span", 3);
    i0.ɵɵtext(5, "\uFF0B");
    i0.ɵɵdomElementEnd();
    i0.ɵɵtext(6, " Add new address ");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵconditionalCreate(7, AddressStepComponent_Conditional_1_Conditional_7_Template, 2, 1, "p", 4);
    i0.ɵɵdomElementStart(8, "ul", 5);
    i0.ɵɵrepeaterCreate(9, AddressStepComponent_Conditional_1_For_10_Template, 16, 12, "li", null, _forTrack0);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(11, "button", 6);
    i0.ɵɵdomListener("click", function AddressStepComponent_Conditional_1_Template_button_click_11_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.continueWithSaved()); });
    i0.ɵɵtext(12, "Deliver here");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    let tmp_1_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(7);
    i0.ɵɵconditional((tmp_1_0 = ctx_r1.formError()) ? 7 : -1, tmp_1_0);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(ctx_r1.saved());
    i0.ɵɵadvance(2);
    i0.ɵɵdomProperty("disabled", !ctx_r1.selectedId());
} }
function AddressStepComponent_Conditional_2_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "button", 2);
    i0.ɵɵdomListener("click", function AddressStepComponent_Conditional_2_Conditional_3_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.cancelAdding()); });
    i0.ɵɵtext(1, "Cancel");
    i0.ɵɵdomElementEnd();
} }
function AddressStepComponent_Conditional_2_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 4);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function AddressStepComponent_Conditional_2_Conditional_14_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 15)(1, "label", 38);
    i0.ɵɵtext(2, "Email");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(3, "input", 39);
    i0.ɵɵdomElementStart(4, "small");
    i0.ɵɵtext(5, "For your order confirmation and GST invoice.");
    i0.ɵɵdomElementEnd()();
} }
function AddressStepComponent_Conditional_2_For_52_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "option", 36);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const state_r7 = ctx.$implicit;
    i0.ɵɵdomProperty("value", state_r7.code);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(state_r7.name);
} }
function AddressStepComponent_Conditional_2_Conditional_53_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 15)(1, "label", 40);
    i0.ɵɵtext(2, "Address nickname ");
    i0.ɵɵdomElementStart(3, "span", 27);
    i0.ɵɵtext(4, "(optional)");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElement(5, "input", 41);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(6, "label", 42);
    i0.ɵɵdomElement(7, "input", 43);
    i0.ɵɵdomElementStart(8, "span");
    i0.ɵɵtext(9, "Make this my default address");
    i0.ɵɵdomElementEnd()();
} }
function AddressStepComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "header", 1)(1, "h2");
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(3, AddressStepComponent_Conditional_2_Conditional_3_Template, 2, 0, "button", 12);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(4, AddressStepComponent_Conditional_2_Conditional_4_Template, 2, 1, "p", 4);
    i0.ɵɵdomElementStart(5, "form", 13);
    i0.ɵɵdomListener("submit", function AddressStepComponent_Conditional_2_Template_form_submit_5_listener($event) { i0.ɵɵrestoreView(_r5); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.submitNew($event)); });
    i0.ɵɵdomElementStart(6, "div", 14)(7, "p", 15)(8, "label", 16);
    i0.ɵɵtext(9, "Mobile number");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(10, "span", 17)(11, "span", 18);
    i0.ɵɵtext(12, "+91");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(13, "input", 19);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵconditionalCreate(14, AddressStepComponent_Conditional_2_Conditional_14_Template, 6, 0, "p", 15);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(15, "div", 14)(16, "p", 15)(17, "label", 20);
    i0.ɵɵtext(18, "First name");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(19, "input", 21);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(20, "p", 15)(21, "label", 22);
    i0.ɵɵtext(22, "Last name");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(23, "input", 23);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(24, "h3");
    i0.ɵɵtext(25, "Shipping address");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(26, "p", 15)(27, "label", 24);
    i0.ɵɵtext(28, "Flat, house no., building");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(29, "input", 25);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(30, "p", 15)(31, "label", 26);
    i0.ɵɵtext(32, "Area, street ");
    i0.ɵɵdomElementStart(33, "span", 27);
    i0.ɵɵtext(34, "(optional)");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElement(35, "input", 28);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(36, "div", 14)(37, "p", 15)(38, "label", 29);
    i0.ɵɵtext(39, "PIN code");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(40, "input", 30);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(41, "p", 15)(42, "label", 31);
    i0.ɵɵtext(43, "City");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(44, "input", 32);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(45, "p", 15)(46, "label", 33);
    i0.ɵɵtext(47, "State");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(48, "select", 34)(49, "option", 35);
    i0.ɵɵtext(50, "Choose your state\u2026");
    i0.ɵɵdomElementEnd();
    i0.ɵɵrepeaterCreate(51, AddressStepComponent_Conditional_2_For_52_Template, 2, 2, "option", 36, _forTrack1);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵconditionalCreate(53, AddressStepComponent_Conditional_2_Conditional_53_Template, 10, 0);
    i0.ɵɵdomElementStart(54, "button", 37);
    i0.ɵɵtext(55);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    let tmp_3_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.saved().length ? "Add a new address" : "Delivery address");
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.saved().length ? 3 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_3_0 = ctx_r1.formError()) ? 4 : -1, tmp_3_0);
    i0.ɵɵadvance(10);
    i0.ɵɵconditional(!ctx_r1.auth.isSignedIn() ? 14 : -1);
    i0.ɵɵadvance(37);
    i0.ɵɵrepeater(ctx_r1.states);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.auth.isSignedIn() ? 53 : -1);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("disabled", ctx_r1.saving());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.saving() ? "Saving\u2026" : "Deliver here", " ");
} }
/**
 * Step one: where the parcel goes.
 *
 * <p>A signed-in customer picks from their address book; a guest types one.
 * Both produce the same {@link ShippingAddress}, because the order API takes
 * the address inline either way — a guest has nowhere to save one to.
 */
export class AddressStepComponent {
    confirmed = output();
    auth = inject(AuthStore);
    users = inject(UserApi);
    states = INDIAN_STATES;
    saved = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saved" }] : /* istanbul ignore next */ []));
    selectedId = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "selectedId" }] : /* istanbul ignore next */ []));
    adding = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "adding" }] : /* istanbul ignore next */ []));
    saving = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saving" }] : /* istanbul ignore next */ []));
    formError = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "formError" }] : /* istanbul ignore next */ []));
    constructor() {
        afterNextRender(() => { if (this.auth.isSignedIn())
            void this.load(); });
    }
    async load() {
        try {
            const addresses = await this.users.addresses();
            this.saved.set(addresses);
            const preferred = addresses.find(a => a.defaultShipping) ?? addresses[0];
            if (preferred)
                this.selectedId.set(preferred.id);
            this.adding.set(addresses.length === 0);
        }
        catch {
            // An address book that will not load is not a reason to block checkout;
            // typing one still works.
            this.adding.set(true);
        }
    }
    select(id) { this.selectedId.set(id); }
    startAdding() {
        this.formError.set(null);
        this.adding.set(true);
    }
    cancelAdding() { this.adding.set(false); }
    /** Continues with the address the customer has selected from their book. */
    continueWithSaved() {
        const address = this.saved().find(a => a.id === this.selectedId());
        if (!address)
            return;
        const stateCode = this.stateCodeFor(address.state);
        if (!stateCode) {
            // Better to make them confirm the state than to guess it: the code
            // decides whether this sale is CGST+SGST or IGST.
            this.formError.set('We could not recognise the state on this address. '
                + 'Please add it again with the state selected.');
            this.adding.set(true);
            return;
        }
        this.confirmed.emit({
            recipientName: address.recipientName, phone: address.phone,
            line1: address.line1, line2: address.line2, city: address.city,
            shipStateCode: stateCode, postalCode: address.postalCode, guestEmail: null,
        });
    }
    async submitNew(event) {
        event.preventDefault();
        const form = event.target;
        const field = (name) => {
            const input = form.elements.namedItem(name);
            return input ? input.value.trim() : '';
        };
        const checked = (name) => form.elements.namedItem(name)?.checked ?? false;
        const address = {
            recipientName: [field('firstName'), field('lastName')].filter(Boolean).join(' '),
            phone: field('phone'),
            line1: field('line1'),
            line2: field('line2') || null,
            city: field('city'),
            shipStateCode: field('shipStateCode'),
            postalCode: field('postalCode'),
            guestEmail: this.auth.isSignedIn() ? null : (field('email') || null),
        };
        // Saving to the address book is a convenience, not a precondition. If it
        // fails, the order still goes to the address they just typed.
        if (this.auth.isSignedIn()) {
            this.saving.set(true);
            try {
                const stored = await this.users.addAddress({
                    label: field('label') || null,
                    recipientName: address.recipientName, phone: address.phone,
                    line1: address.line1, line2: address.line2, landmark: null,
                    city: address.city, state: this.stateNameFor(address.shipStateCode),
                    postalCode: address.postalCode,
                });
                // A separate call, so failing it does not lose the address itself.
                if (checked('makeDefault')) {
                    await this.users.setDefaultShipping(stored.id).catch(() => undefined);
                }
            }
            catch {
                this.formError.set('We could not save this to your address book, '
                    + 'but we can still deliver here.');
            }
            finally {
                this.saving.set(false);
            }
        }
        this.confirmed.emit(address);
    }
    /**
     * Maps a stored state name onto its GST code.
     *
     * <p>The address book stores a display name, but tax needs the statutory
     * code. An unmatched name returns nothing rather than a guess — a wrong code
     * puts the sale in the wrong state and splits the tax the wrong way.
     */
    stateCodeFor(name) {
        return INDIAN_STATES.find(s => s.name.toLowerCase() === name.trim().toLowerCase())?.code
            ?? null;
    }
    stateNameFor(code) {
        return INDIAN_STATES.find(s => s.code === code)?.name ?? '';
    }
    static ɵfac = function AddressStepComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || AddressStepComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: AddressStepComponent, selectors: [["app-address-step"]], outputs: { confirmed: "confirmed" }, decls: 3, vars: 2, consts: [[1, "step"], [1, "head"], ["type", "button", 1, "add", 3, "click"], ["aria-hidden", "true"], ["role", "alert", 1, "notice"], [1, "cards"], ["type", "button", 1, "btn", "primary", "wide", 3, "click", "disabled"], [1, "card"], ["type", "radio", "name", "address", 3, "change", "value", "checked"], [1, "body"], [1, "tag"], [1, "mobile"], ["type", "button", 1, "add"], [3, "submit"], [1, "row"], [1, "field"], ["for", "phone"], [1, "phone"], ["aria-hidden", "true", 1, "cc"], ["id", "phone", "name", "phone", "type", "tel", "inputmode", "numeric", "required", "", "pattern", "[6-9][0-9]{9}", "maxlength", "10", "autocomplete", "tel-national", "placeholder", "10-digit number"], ["for", "firstName"], ["id", "firstName", "name", "firstName", "required", "", "autocomplete", "given-name"], ["for", "lastName"], ["id", "lastName", "name", "lastName", "autocomplete", "family-name"], ["for", "line1"], ["id", "line1", "name", "line1", "required", "", "autocomplete", "address-line1"], ["for", "line2"], [1, "opt"], ["id", "line2", "name", "line2", "autocomplete", "address-line2"], ["for", "postalCode"], ["id", "postalCode", "name", "postalCode", "inputmode", "numeric", "required", "", "pattern", "[1-9][0-9]{5}", "maxlength", "6", "autocomplete", "postal-code"], ["for", "city"], ["id", "city", "name", "city", "required", "", "autocomplete", "address-level2"], ["for", "shipStateCode"], ["id", "shipStateCode", "name", "shipStateCode", "required", ""], ["value", ""], [3, "value"], ["type", "submit", 1, "btn", "primary", "wide", 3, "disabled"], ["for", "email"], ["id", "email", "name", "email", "type", "email", "required", "", "autocomplete", "email"], ["for", "label"], ["id", "label", "name", "label", "placeholder", "Home, Office"], [1, "check"], ["type", "checkbox", "name", "makeDefault", "checked", ""]], template: function AddressStepComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "section", 0);
            i0.ɵɵconditionalCreate(1, AddressStepComponent_Conditional_1_Template, 13, 2);
            i0.ɵɵconditionalCreate(2, AddressStepComponent_Conditional_2_Template, 56, 7);
            i0.ɵɵdomElementEnd();
        } if (rf & 2) {
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.saved().length && !ctx.adding() ? 1 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.adding() || !ctx.saved().length ? 2 : -1);
        } }, styles: [".step[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n        padding: var(--%NS%s-6); }\n\n.head[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n        gap: var(--%NS%s-4); padding-bottom: var(--%NS%s-4); margin-bottom: var(--%NS%s-5);\n        border-bottom: 1px solid var(--%NS%c-border); }\n.head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n           letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n           font-weight: var(--%NS%w-semibold); }\n\n.add[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; color: var(--%NS%c-accent);\n       font-size: var(--%NS%t-sm); font-family: inherit; padding: 0; }\n.add[_ngcontent-%COMP%]:hover { text-decoration: underline; }\n\n//[_ngcontent-%COMP%]   ----------------------------------------------------------[_ngcontent-%COMP%]   saved[_ngcontent-%COMP%]   addresses\n.cards[_ngcontent-%COMP%] { list-style: none; margin: 0 0 var(--%NS%s-6); padding: 0;\n         display: grid; gap: var(--%NS%s-4); }\n@media (min-width: 700px) { .cards[_ngcontent-%COMP%] { grid-template-columns: 1fr 1fr; } }\n\n.card[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr; gap: var(--%NS%s-3);\n        border: 1px solid var(--%NS%c-border); border-radius: var(--%NS%radius);\n        padding: var(--%NS%s-4); cursor: pointer; height: 100%;\n        transition: border-color 120ms var(--%NS%ease); }\n.card[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-border-strong); }\n.card.on[_ngcontent-%COMP%] { border-color: var(--%NS%c-accent); box-shadow: inset 0 0 0 1px var(--%NS%c-accent); }\n.card[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { margin-top: 2px; accent-color: var(--%NS%c-accent); }\n\n.body[_ngcontent-%COMP%] { display: grid; gap: 2px; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n        line-height: 1.5; }\n.body[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { color: var(--%NS%c-ink); font-weight: var(--%NS%w-semibold); }\n.tag[_ngcontent-%COMP%] { justify-self: start; font-size: 10px; text-transform: uppercase;\n       letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-accent);\n       background: var(--%NS%c-accent-soft); padding: 2px var(--%NS%s-2);\n       border-radius: var(--%NS%radius); margin-bottom: var(--%NS%s-1); }\n.mobile[_ngcontent-%COMP%] { margin-top: var(--%NS%s-2); color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   ---------------------------------------------------------------[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   form\nform[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-4); }\nh3[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold); color: var(--%NS%c-ink);\n     margin-top: var(--%NS%s-4); }\n\n.row[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-4);\n       grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }\n\n.field[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); margin: 0; }\nlabel[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); }\n.opt[_ngcontent-%COMP%] { text-transform: none; letter-spacing: 0; color: var(--%NS%c-ink-muted); }\n\ninput[_ngcontent-%COMP%], select[_ngcontent-%COMP%] { width: 100%; padding: var(--%NS%s-3); font: inherit;\n                font-size: var(--%NS%t-sm); color: var(--%NS%c-ink);\n                background: var(--%NS%c-surface-sunk);\n                border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\ninput[_ngcontent-%COMP%]:focus-visible, select[_ngcontent-%COMP%]:focus-visible { outline: 2px solid var(--%NS%c-accent);\n                outline-offset: 1px; background: var(--%NS%c-surface); }\ninput[_ngcontent-%COMP%]::placeholder { color: var(--%NS%c-ink-muted); }\nsmall[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   The[_ngcontent-%COMP%]   country[_ngcontent-%COMP%]   code[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   fixed[_ngcontent-%COMP%], so[_ngcontent-%COMP%]   it[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   furniture[_ngcontent-%COMP%]   rather[_ngcontent-%COMP%]   than[_ngcontent-%COMP%]   an[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]   the\n//[_ngcontent-%COMP%]   customer[_ngcontent-%COMP%]   has[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   think[_ngcontent-%COMP%]   about.\n.phone[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr; align-items: stretch; }\n.cc[_ngcontent-%COMP%] { display: grid; place-items: center; padding-inline: var(--%NS%s-3);\n      font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n      background: var(--%NS%c-surface-deep);\n      border: 1px solid var(--%NS%c-border-strong); border-inline-end: 0;\n      border-radius: var(--%NS%radius) 0 0 var(--%NS%radius); }\n.phone[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { border-radius: 0 var(--%NS%radius) var(--%NS%radius) 0; }\n\n.check[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-3); cursor: pointer;\n         text-transform: none; letter-spacing: 0; font-size: var(--%NS%t-sm);\n         color: var(--%NS%c-ink); }\n.check[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { width: auto; accent-color: var(--%NS%c-accent); }\n\n.btn[_ngcontent-%COMP%] { border: 0; cursor: pointer; font: inherit; font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       padding: var(--%NS%s-4) var(--%NS%s-6); color: #fff; background: var(--%NS%c-ink); }\n.btn.primary[_ngcontent-%COMP%] { background: var(--%NS%c-accent); }\n.btn.primary[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.btn.wide[_ngcontent-%COMP%] { width: 100%; margin-top: var(--%NS%s-2); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.55; cursor: default; }\n\n.notice[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n          font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4);\n          margin-bottom: var(--%NS%s-4); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(AddressStepComponent, [{
        type: Component,
        args: [{ selector: 'app-address-step', changeDetection: ChangeDetectionStrategy.OnPush, template: "<section class=\"step\">\n\n  @if (saved().length && !adding()) {\n    <header class=\"head\">\n      <h2>Select address</h2>\n      <button type=\"button\" class=\"add\" (click)=\"startAdding()\">\n        <span aria-hidden=\"true\">\uFF0B</span> Add new address\n      </button>\n    </header>\n\n    @if (formError(); as message) {\n      <p class=\"notice\" role=\"alert\">{{ message }}</p>\n    }\n\n    <ul class=\"cards\">\n      @for (address of saved(); track address.id) {\n        <li>\n          <label class=\"card\" [class.on]=\"selectedId() === address.id\">\n            <input type=\"radio\" name=\"address\" [value]=\"address.id\"\n                   [checked]=\"selectedId() === address.id\"\n                   (change)=\"select(address.id)\">\n            <span class=\"body\">\n              @if (address.defaultShipping) { <span class=\"tag\">Default</span> }\n              <strong>{{ address.recipientName }}</strong>\n              <span>{{ address.line1 }}</span>\n              @if (address.line2) { <span>{{ address.line2 }}</span> }\n              <span>{{ address.city }} &nbsp;{{ address.postalCode }}</span>\n              <span>{{ address.state }}</span>\n              <span class=\"mobile\">Mobile \u2014 {{ address.phone }}</span>\n            </span>\n          </label>\n        </li>\n      }\n    </ul>\n\n    <button type=\"button\" class=\"btn primary wide\" (click)=\"continueWithSaved()\"\n            [disabled]=\"!selectedId()\">Deliver here</button>\n  }\n\n  @if (adding() || !saved().length) {\n    <header class=\"head\">\n      <h2>{{ saved().length ? 'Add a new address' : 'Delivery address' }}</h2>\n      @if (saved().length) {\n        <button type=\"button\" class=\"add\" (click)=\"cancelAdding()\">Cancel</button>\n      }\n    </header>\n\n    @if (formError(); as message) {\n      <p class=\"notice\" role=\"alert\">{{ message }}</p>\n    }\n\n    <form (submit)=\"submitNew($event)\">\n      <div class=\"row\">\n        <p class=\"field\">\n          <label for=\"phone\">Mobile number</label>\n          <span class=\"phone\">\n            <span class=\"cc\" aria-hidden=\"true\">+91</span>\n            <input id=\"phone\" name=\"phone\" type=\"tel\" inputmode=\"numeric\" required\n                   pattern=\"[6-9][0-9]{9}\" maxlength=\"10\" autocomplete=\"tel-national\"\n                   placeholder=\"10-digit number\">\n          </span>\n        </p>\n\n        @if (!auth.isSignedIn()) {\n          <p class=\"field\">\n            <label for=\"email\">Email</label>\n            <input id=\"email\" name=\"email\" type=\"email\" required autocomplete=\"email\">\n            <small>For your order confirmation and GST invoice.</small>\n          </p>\n        }\n      </div>\n\n      <div class=\"row\">\n        <p class=\"field\">\n          <label for=\"firstName\">First name</label>\n          <input id=\"firstName\" name=\"firstName\" required autocomplete=\"given-name\">\n        </p>\n        <p class=\"field\">\n          <label for=\"lastName\">Last name</label>\n          <input id=\"lastName\" name=\"lastName\" autocomplete=\"family-name\">\n        </p>\n      </div>\n\n      <h3>Shipping address</h3>\n\n      <p class=\"field\">\n        <label for=\"line1\">Flat, house no., building</label>\n        <input id=\"line1\" name=\"line1\" required autocomplete=\"address-line1\">\n      </p>\n\n      <p class=\"field\">\n        <label for=\"line2\">Area, street <span class=\"opt\">(optional)</span></label>\n        <input id=\"line2\" name=\"line2\" autocomplete=\"address-line2\">\n      </p>\n\n      <div class=\"row\">\n        <p class=\"field\">\n          <label for=\"postalCode\">PIN code</label>\n          <input id=\"postalCode\" name=\"postalCode\" inputmode=\"numeric\" required\n                 pattern=\"[1-9][0-9]{5}\" maxlength=\"6\" autocomplete=\"postal-code\">\n        </p>\n        <p class=\"field\">\n          <label for=\"city\">City</label>\n          <input id=\"city\" name=\"city\" required autocomplete=\"address-level2\">\n        </p>\n      </div>\n\n      <p class=\"field\">\n        <label for=\"shipStateCode\">State</label>\n        <!-- A code, not typed text: it decides whether this sale is CGST+SGST\n             or IGST, and free text cannot be trusted with that. -->\n        <select id=\"shipStateCode\" name=\"shipStateCode\" required>\n          <option value=\"\">Choose your state\u2026</option>\n          @for (state of states; track state.code) {\n            <option [value]=\"state.code\">{{ state.name }}</option>\n          }\n        </select>\n      </p>\n\n      @if (auth.isSignedIn()) {\n        <p class=\"field\">\n          <label for=\"label\">Address nickname <span class=\"opt\">(optional)</span></label>\n          <input id=\"label\" name=\"label\" placeholder=\"Home, Office\">\n        </p>\n\n        <label class=\"check\">\n          <input type=\"checkbox\" name=\"makeDefault\" checked>\n          <span>Make this my default address</span>\n        </label>\n      }\n\n      <button type=\"submit\" class=\"btn primary wide\" [disabled]=\"saving()\">\n        {{ saving() ? 'Saving\u2026' : 'Deliver here' }}\n      </button>\n    </form>\n  }\n</section>\n", styles: [".step { background: var(--c-surface); border: 1px solid var(--c-border);\n        padding: var(--s-6); }\n\n.head { display: flex; align-items: center; justify-content: space-between;\n        gap: var(--s-4); padding-bottom: var(--s-4); margin-bottom: var(--s-5);\n        border-bottom: 1px solid var(--c-border); }\n.head h2 { font-size: var(--t-xs); text-transform: uppercase;\n           letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n           font-weight: var(--w-semibold); }\n\n.add { background: none; border: 0; cursor: pointer; color: var(--c-accent);\n       font-size: var(--t-sm); font-family: inherit; padding: 0; }\n.add:hover { text-decoration: underline; }\n\n// ---------------------------------------------------------- saved addresses\n.cards { list-style: none; margin: 0 0 var(--s-6); padding: 0;\n         display: grid; gap: var(--s-4); }\n@media (min-width: 700px) { .cards { grid-template-columns: 1fr 1fr; } }\n\n.card { display: grid; grid-template-columns: auto 1fr; gap: var(--s-3);\n        border: 1px solid var(--c-border); border-radius: var(--radius);\n        padding: var(--s-4); cursor: pointer; height: 100%;\n        transition: border-color 120ms var(--ease); }\n.card:hover { border-color: var(--c-border-strong); }\n.card.on { border-color: var(--c-accent); box-shadow: inset 0 0 0 1px var(--c-accent); }\n.card input { margin-top: 2px; accent-color: var(--c-accent); }\n\n.body { display: grid; gap: 2px; font-size: var(--t-sm); color: var(--c-ink-soft);\n        line-height: 1.5; }\n.body strong { color: var(--c-ink); font-weight: var(--w-semibold); }\n.tag { justify-self: start; font-size: 10px; text-transform: uppercase;\n       letter-spacing: var(--track-wide); color: var(--c-accent);\n       background: var(--c-accent-soft); padding: 2px var(--s-2);\n       border-radius: var(--radius); margin-bottom: var(--s-1); }\n.mobile { margin-top: var(--s-2); color: var(--c-ink-muted); }\n\n// --------------------------------------------------------------- the form\nform { display: grid; gap: var(--s-4); }\nh3 { font-size: var(--t-sm); font-weight: var(--w-semibold); color: var(--c-ink);\n     margin-top: var(--s-4); }\n\n.row { display: grid; gap: var(--s-4);\n       grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }\n\n.field { display: grid; gap: var(--s-2); margin: 0; }\nlabel { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft); }\n.opt { text-transform: none; letter-spacing: 0; color: var(--c-ink-muted); }\n\ninput, select { width: 100%; padding: var(--s-3); font: inherit;\n                font-size: var(--t-sm); color: var(--c-ink);\n                background: var(--c-surface-sunk);\n                border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\ninput:focus-visible, select:focus-visible { outline: 2px solid var(--c-accent);\n                outline-offset: 1px; background: var(--c-surface); }\ninput::placeholder { color: var(--c-ink-muted); }\nsmall { font-size: var(--t-xs); color: var(--c-ink-muted); }\n\n// The country code is fixed, so it is furniture rather than an input the\n// customer has to think about.\n.phone { display: grid; grid-template-columns: auto 1fr; align-items: stretch; }\n.cc { display: grid; place-items: center; padding-inline: var(--s-3);\n      font-size: var(--t-sm); color: var(--c-ink-soft);\n      background: var(--c-surface-deep);\n      border: 1px solid var(--c-border-strong); border-inline-end: 0;\n      border-radius: var(--radius) 0 0 var(--radius); }\n.phone input { border-radius: 0 var(--radius) var(--radius) 0; }\n\n.check { display: flex; align-items: center; gap: var(--s-3); cursor: pointer;\n         text-transform: none; letter-spacing: 0; font-size: var(--t-sm);\n         color: var(--c-ink); }\n.check input { width: auto; accent-color: var(--c-accent); }\n\n.btn { border: 0; cursor: pointer; font: inherit; font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide);\n       padding: var(--s-4) var(--s-6); color: #fff; background: var(--c-ink); }\n.btn.primary { background: var(--c-accent); }\n.btn.primary:hover:not(:disabled) { background: var(--c-accent-hover); }\n.btn.wide { width: 100%; margin-top: var(--s-2); }\n.btn:disabled { opacity: 0.55; cursor: default; }\n\n.notice { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n          font-size: var(--t-sm); padding: var(--s-3) var(--s-4);\n          margin-bottom: var(--s-4); }\n"] }]
    }], () => [], { confirmed: [{ type: i0.Output, args: ["confirmed"] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(AddressStepComponent, { className: "AddressStepComponent", filePath: "src/app/features/checkout/address-step/address-step.ts", lineNumber: 20 }); })();
