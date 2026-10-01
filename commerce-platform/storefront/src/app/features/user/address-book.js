import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { UserApi } from './user.api';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
function AddressBookComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "button", 9);
    i0.ɵɵdomListener("click", function AddressBookComponent_Conditional_4_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.openForm()); });
    i0.ɵɵdomElementStart(1, "span", 10);
    i0.ɵɵtext(2, "+");
    i0.ɵɵdomElementEnd();
    i0.ɵɵtext(3, " Add a new address ");
    i0.ɵɵdomElementEnd();
} }
function AddressBookComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 4);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function AddressBookComponent_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "form", 11);
    i0.ɵɵdomListener("submit", function AddressBookComponent_Conditional_6_Template_form_submit_0_listener($event) { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.save($event)); });
    i0.ɵɵdomElementStart(1, "div", 12)(2, "div")(3, "label", 13);
    i0.ɵɵtext(4, "Full name");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(5, "input", 14);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(6, "div")(7, "label", 15);
    i0.ɵɵtext(8, "Mobile");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(9, "input", 16);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(10, "label", 17);
    i0.ɵɵtext(11, "Flat, house no., building");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(12, "input", 18);
    i0.ɵɵdomElementStart(13, "label", 19);
    i0.ɵɵtext(14, "Area, street, sector");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(15, "input", 20);
    i0.ɵɵdomElementStart(16, "label", 21);
    i0.ɵɵtext(17, "Landmark");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(18, "input", 22);
    i0.ɵɵdomElementStart(19, "div", 12)(20, "div")(21, "label", 23);
    i0.ɵɵtext(22, "City");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(23, "input", 24);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(24, "div")(25, "label", 25);
    i0.ɵɵtext(26, "State");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(27, "input", 26);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(28, "div")(29, "label", 27);
    i0.ɵɵtext(30, "PIN code");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(31, "input", 28);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(32, "label", 29);
    i0.ɵɵtext(33, "Save as");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(34, "input", 30);
    i0.ɵɵdomElementStart(35, "label", 31);
    i0.ɵɵdomElement(36, "input", 32);
    i0.ɵɵtext(37, " Make this my default address ");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(38, "div", 33)(39, "button", 34);
    i0.ɵɵtext(40);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(41, "button", 35);
    i0.ɵɵdomListener("click", function AddressBookComponent_Conditional_6_Template_button_click_41_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.closeForm()); });
    i0.ɵɵtext(42, "Cancel");
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.recipientName ?? "");
    i0.ɵɵadvance(4);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.phone ?? "");
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.line1 ?? "");
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.line2 ?? "");
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.landmark ?? "");
    i0.ɵɵadvance(5);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.city ?? "");
    i0.ɵɵadvance(4);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.state ?? "");
    i0.ɵɵadvance(4);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.postalCode ?? "");
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.editing()?.label ?? "");
    i0.ɵɵadvance(2);
    i0.ɵɵdomProperty("checked", ctx_r1.editing()?.defaultShipping ?? false);
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("disabled", ctx_r1.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.busy() ? "Saving\u2026" : ctx_r1.editing() ? "Save changes" : "Add address", " ");
} }
function AddressBookComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 6);
    i0.ɵɵtext(1, "No addresses saved yet.");
    i0.ɵɵdomElementEnd();
} }
function AddressBookComponent_For_10_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 37);
    i0.ɵɵtext(1, "(Default)");
    i0.ɵɵdomElementEnd();
} }
function AddressBookComponent_For_10_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const address_r5 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵtextInterpolate1(", ", address_r5.line2);
} }
function AddressBookComponent_For_10_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
    i0.ɵɵdomElement(1, "br");
} if (rf & 2) {
    const address_r5 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵtextInterpolate1(" ", address_r5.landmark);
} }
function AddressBookComponent_For_10_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "li", 8)(1, "div", 36);
    i0.ɵɵconditionalCreate(2, AddressBookComponent_For_10_Conditional_2_Template, 2, 0, "p", 37);
    i0.ɵɵdomElementStart(3, "p", 38);
    i0.ɵɵtext(4);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(5, "address");
    i0.ɵɵtext(6);
    i0.ɵɵconditionalCreate(7, AddressBookComponent_For_10_Conditional_7_Template, 1, 1);
    i0.ɵɵdomElement(8, "br");
    i0.ɵɵconditionalCreate(9, AddressBookComponent_For_10_Conditional_9_Template, 2, 1);
    i0.ɵɵtext(10);
    i0.ɵɵdomElement(11, "br");
    i0.ɵɵtext(12);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(13, "div", 39)(14, "button", 40);
    i0.ɵɵdomListener("click", function AddressBookComponent_For_10_Template_button_click_14_listener() { const address_r5 = i0.ɵɵrestoreView(_r4).$implicit; const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.openForm(address_r5)); });
    i0.ɵɵtext(15, "Edit");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(16, "span", 41);
    i0.ɵɵdomElementStart(17, "button", 40);
    i0.ɵɵdomListener("click", function AddressBookComponent_For_10_Template_button_click_17_listener() { const address_r5 = i0.ɵɵrestoreView(_r4).$implicit; const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.remove(address_r5)); });
    i0.ɵɵtext(18, "Delete");
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const address_r5 = ctx.$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(address_r5.defaultShipping ? 2 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(address_r5.recipientName);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" ", address_r5.line1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(address_r5.line2 ? 7 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(address_r5.landmark ? 9 : -1);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2(" ", address_r5.city, " \u00A0 ", address_r5.postalCode);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1(" Mobile - \u00A0", address_r5.phone, " ");
} }
/**
 * The address book.
 *
 * <p>One list with default-shipping and default-billing pointers, rather than two
 * separate lists. People reuse the same address for both, and keeping two copies
 * means two records drifting apart — and a customer correcting only one of them.
 */
export class AddressBookComponent {
    api = inject(UserApi);
    addresses = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "addresses" }] : /* istanbul ignore next */ []));
    formOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "formOpen" }] : /* istanbul ignore next */ []));
    editing = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "editing" }] : /* istanbul ignore next */ []));
    busy = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "busy" }] : /* istanbul ignore next */ []));
    error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "error" }] : /* istanbul ignore next */ []));
    async load() {
        try {
            this.addresses.set(await this.api.addresses());
        }
        catch {
            this.error.set('We could not load your addresses.');
        }
    }
    openForm(address) {
        this.editing.set(address ?? null);
        this.formOpen.set(true);
        this.error.set(null);
    }
    closeForm() {
        this.formOpen.set(false);
        this.editing.set(null);
    }
    async save(event) {
        event.preventDefault();
        const form = event.target;
        const value = (name) => form.elements.namedItem(name).value.trim();
        const makeDefault = form.elements.namedItem('makeDefault').checked;
        const input = {
            label: value('label') || null,
            recipientName: value('recipientName'),
            phone: value('phone'),
            line1: value('line1'),
            line2: value('line2') || null,
            landmark: value('landmark') || null,
            city: value('city'),
            state: value('state'),
            postalCode: value('postalCode'),
        };
        this.busy.set(true);
        this.error.set(null);
        try {
            const existing = this.editing();
            const saved = existing
                ? await this.api.updateAddress(existing.id, input)
                : await this.api.addAddress(input);
            if (makeDefault)
                await this.api.setDefaultShipping(saved.id);
            this.closeForm();
            await this.load();
        }
        catch (failure) {
            // The server validates the PIN code shape too; surface its reason rather
            // than a generic failure, since the customer can act on it.
            const problem = failure;
            this.error.set(problem?.error?.detail ?? 'We could not save that address.');
        }
        finally {
            this.busy.set(false);
        }
    }
    async remove(address) {
        await this.api.deleteAddress(address.id);
        await this.load();
    }
    static ɵfac = function AddressBookComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || AddressBookComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: AddressBookComponent, selectors: [["app-address-book"]], decls: 11, vars: 4, consts: [["aria-labelledby", "addr-h"], [1, "block-head"], ["id", "addr-h"], ["type", "button", 1, "add-link"], ["role", "alert", 1, "error"], [1, "form"], [1, "empty"], [1, "cards"], [1, "card"], ["type", "button", 1, "add-link", 3, "click"], ["aria-hidden", "true", 1, "plus"], [1, "form", 3, "submit"], [1, "row"], ["for", "recipientName"], ["id", "recipientName", "name", "recipientName", "required", "", 3, "value"], ["for", "phone"], ["id", "phone", "name", "phone", "type", "tel", "inputmode", "numeric", "required", "", "pattern", "[6-9][0-9]{9}", "maxlength", "10", 3, "value"], ["for", "line1"], ["id", "line1", "name", "line1", "required", "", 3, "value"], ["for", "line2"], ["id", "line2", "name", "line2", 3, "value"], ["for", "landmark"], ["id", "landmark", "name", "landmark", "placeholder", "e.g. near Park Circus", 3, "value"], ["for", "city"], ["id", "city", "name", "city", "required", "", 3, "value"], ["for", "state"], ["id", "state", "name", "state", "required", "", 3, "value"], ["for", "postalCode"], ["id", "postalCode", "name", "postalCode", "inputmode", "numeric", "required", "", "pattern", "[1-9][0-9]{5}", "maxlength", "6", 3, "value"], ["for", "label"], ["id", "label", "name", "label", "placeholder", "Home, Office", 3, "value"], [1, "check"], ["type", "checkbox", "name", "makeDefault", 3, "checked"], [1, "form-actions"], ["type", "submit", 1, "btn", 3, "disabled"], ["type", "button", 1, "link", 3, "click"], [1, "card-body"], [1, "default-tag"], [1, "name"], [1, "card-actions"], ["type", "button", 3, "click"], ["aria-hidden", "true", 1, "divider"]], template: function AddressBookComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "section", 0)(1, "header", 1)(2, "h2", 2);
            i0.ɵɵtext(3, "My addresses");
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(4, AddressBookComponent_Conditional_4_Template, 4, 0, "button", 3);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(5, AddressBookComponent_Conditional_5_Template, 2, 1, "p", 4);
            i0.ɵɵconditionalCreate(6, AddressBookComponent_Conditional_6_Template, 43, 12, "form", 5);
            i0.ɵɵconditionalCreate(7, AddressBookComponent_Conditional_7_Template, 2, 0, "p", 6);
            i0.ɵɵdomElementStart(8, "ul", 7);
            i0.ɵɵrepeaterCreate(9, AddressBookComponent_For_10_Template, 19, 8, "li", 8, _forTrack0);
            i0.ɵɵdomElementEnd()();
        } if (rf & 2) {
            let tmp_1_0;
            i0.ɵɵadvance(4);
            i0.ɵɵconditional(!ctx.formOpen() ? 4 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_1_0 = ctx.error()) ? 5 : -1, tmp_1_0);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.formOpen() ? 6 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.addresses().length === 0 && !ctx.formOpen() ? 7 : -1);
            i0.ɵɵadvance(2);
            i0.ɵɵrepeater(ctx.addresses());
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.block-head[_ngcontent-%COMP%] { display: flex; align-items: baseline; justify-content: space-between;\n              gap: var(--%NS%s-4); margin-bottom: var(--%NS%s-5); }\n.block-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-xl);\n                 font-weight: var(--%NS%w-regular); }\n\n.add-link[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); background: none; border: 0;\n            cursor: pointer; font-size: var(--%NS%t-sm); color: var(--%NS%c-accent); font-family: inherit; }\n.add-link[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent-hover); }\n.plus[_ngcontent-%COMP%] { display: grid; place-items: center; width: 18px; height: 18px; border-radius: 50%;\n        background: var(--%NS%c-accent); color: #fff; font-size: 13px; line-height: 1; }\n\n.form[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); margin-bottom: var(--%NS%s-6);\n        padding-bottom: var(--%NS%s-6); border-bottom: 1px solid var(--%NS%c-border); }\n.row[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3);\n       grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); }\nlabel[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-3); }\ninput[_ngcontent-%COMP%] { width: 100%; padding: var(--%NS%s-3); font-size: var(--%NS%t-sm);\n        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n        background: var(--%NS%c-surface-sunk); }\ninput[_ngcontent-%COMP%]:focus { background: var(--%NS%c-surface); border-color: var(--%NS%c-accent); }\nlabel.check[_ngcontent-%COMP%] { display: flex; flex-direction: row; align-items: center; gap: var(--%NS%s-2);\n              text-transform: none; letter-spacing: normal; font-size: var(--%NS%t-sm);\n              color: var(--%NS%c-ink); margin-top: var(--%NS%s-4); }\nlabel.check[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { width: auto; }\n.form-actions[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-4); margin-top: var(--%NS%s-5); }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   cards\n.cards[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5); list-style: none; margin: 0; padding: 0;\n         grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); }\n.card[_ngcontent-%COMP%] { border: 1px solid var(--%NS%c-border); display: grid; }\n.card-body[_ngcontent-%COMP%] { padding: var(--%NS%s-5); display: grid; gap: var(--%NS%s-1); }\n.default-tag[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); font-size: var(--%NS%t-sm); margin: 0; }\n.name[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); font-size: var(--%NS%t-sm); margin: 0; }\naddress[_ngcontent-%COMP%] { font-style: normal; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); line-height: 1.8; }\n\n.card-actions[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr auto 1fr; align-items: stretch;\n                border-top: 1px solid var(--%NS%c-border); background: var(--%NS%c-surface-sunk); }\n.card-actions[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font: inherit;\n                        font-size: var(--%NS%t-sm); color: var(--%NS%c-ink); padding: var(--%NS%s-3); }\n.card-actions[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.card-actions[_ngcontent-%COMP%]   .divider[_ngcontent-%COMP%] { width: 1px; background: var(--%NS%c-border); }\n\n.btn[_ngcontent-%COMP%] { background: var(--%NS%c-accent); color: #fff; border: 0; cursor: pointer;\n       padding: var(--%NS%s-3) var(--%NS%s-6); font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n.link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; padding: 0; font-size: var(--%NS%t-xs);\n        color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 2px; }\n.empty[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3); margin-bottom: var(--%NS%s-4); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(AddressBookComponent, [{
        type: Component,
        args: [{ selector: 'app-address-book', changeDetection: ChangeDetectionStrategy.OnPush, template: "<section aria-labelledby=\"addr-h\">\n  <header class=\"block-head\">\n    <h2 id=\"addr-h\">My addresses</h2>\n    @if (!formOpen()) {\n      <button type=\"button\" class=\"add-link\" (click)=\"openForm()\">\n        <span class=\"plus\" aria-hidden=\"true\">+</span> Add a new address\n      </button>\n    }\n  </header>\n\n  @if (error(); as message) { <p class=\"error\" role=\"alert\">{{ message }}</p> }\n\n  @if (formOpen()) {\n    <form class=\"form\" (submit)=\"save($event)\">\n      <div class=\"row\">\n        <div><label for=\"recipientName\">Full name</label>\n          <input id=\"recipientName\" name=\"recipientName\" required\n                 [value]=\"editing()?.recipientName ?? ''\"></div>\n        <div><label for=\"phone\">Mobile</label>\n          <input id=\"phone\" name=\"phone\" type=\"tel\" inputmode=\"numeric\" required\n                 pattern=\"[6-9][0-9]{9}\" maxlength=\"10\"\n                 [value]=\"editing()?.phone ?? ''\"></div>\n      </div>\n\n      <label for=\"line1\">Flat, house no., building</label>\n      <input id=\"line1\" name=\"line1\" required [value]=\"editing()?.line1 ?? ''\">\n\n      <label for=\"line2\">Area, street, sector</label>\n      <input id=\"line2\" name=\"line2\" [value]=\"editing()?.line2 ?? ''\">\n\n      <!-- A landmark is a real navigational field in India, not decoration:\n           couriers routinely find an address by it rather than by number. -->\n      <label for=\"landmark\">Landmark</label>\n      <input id=\"landmark\" name=\"landmark\" placeholder=\"e.g. near Park Circus\"\n             [value]=\"editing()?.landmark ?? ''\">\n\n      <div class=\"row\">\n        <div><label for=\"city\">City</label>\n          <input id=\"city\" name=\"city\" required [value]=\"editing()?.city ?? ''\"></div>\n        <div><label for=\"state\">State</label>\n          <input id=\"state\" name=\"state\" required [value]=\"editing()?.state ?? ''\"></div>\n        <div><label for=\"postalCode\">PIN code</label>\n          <input id=\"postalCode\" name=\"postalCode\" inputmode=\"numeric\" required\n                 pattern=\"[1-9][0-9]{5}\" maxlength=\"6\"\n                 [value]=\"editing()?.postalCode ?? ''\"></div>\n      </div>\n\n      <label for=\"label\">Save as</label>\n      <input id=\"label\" name=\"label\" placeholder=\"Home, Office\"\n             [value]=\"editing()?.label ?? ''\">\n\n      <label class=\"check\">\n        <input type=\"checkbox\" name=\"makeDefault\" [checked]=\"editing()?.defaultShipping ?? false\">\n        Make this my default address\n      </label>\n\n      <div class=\"form-actions\">\n        <button type=\"submit\" class=\"btn\" [disabled]=\"busy()\">\n          {{ busy() ? 'Saving\u2026' : (editing() ? 'Save changes' : 'Add address') }}\n        </button>\n        <button type=\"button\" class=\"link\" (click)=\"closeForm()\">Cancel</button>\n      </div>\n    </form>\n  }\n\n  @if (addresses().length === 0 && !formOpen()) {\n    <p class=\"empty\">No addresses saved yet.</p>\n  }\n\n  <ul class=\"cards\">\n    @for (address of addresses(); track address.id) {\n      <li class=\"card\">\n        <div class=\"card-body\">\n          @if (address.defaultShipping) { <p class=\"default-tag\">(Default)</p> }\n          <p class=\"name\">{{ address.recipientName }}</p>\n          <address>\n            {{ address.line1 }}@if (address.line2) {, {{ address.line2 }}}<br>\n            @if (address.landmark) { {{ address.landmark }}<br> }\n            {{ address.city }} &nbsp; {{ address.postalCode }}<br>\n            Mobile - &nbsp;{{ address.phone }}\n          </address>\n        </div>\n\n        <div class=\"card-actions\">\n          <button type=\"button\" (click)=\"openForm(address)\">Edit</button>\n          <span class=\"divider\" aria-hidden=\"true\"></span>\n          <button type=\"button\" (click)=\"remove(address)\">Delete</button>\n        </div>\n      </li>\n    }\n  </ul>\n</section>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.block-head { display: flex; align-items: baseline; justify-content: space-between;\n              gap: var(--s-4); margin-bottom: var(--s-5); }\n.block-head h2 { font-family: var(--f-display); font-size: var(--t-xl);\n                 font-weight: var(--w-regular); }\n\n.add-link { display: flex; align-items: center; gap: var(--s-2); background: none; border: 0;\n            cursor: pointer; font-size: var(--t-sm); color: var(--c-accent); font-family: inherit; }\n.add-link:hover { color: var(--c-accent-hover); }\n.plus { display: grid; place-items: center; width: 18px; height: 18px; border-radius: 50%;\n        background: var(--c-accent); color: #fff; font-size: 13px; line-height: 1; }\n\n.form { display: grid; gap: var(--s-2); margin-bottom: var(--s-6);\n        padding-bottom: var(--s-6); border-bottom: 1px solid var(--c-border); }\n.row { display: grid; gap: var(--s-3);\n       grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); }\nlabel { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft); margin-top: var(--s-3); }\ninput { width: 100%; padding: var(--s-3); font-size: var(--t-sm);\n        border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n        background: var(--c-surface-sunk); }\ninput:focus { background: var(--c-surface); border-color: var(--c-accent); }\nlabel.check { display: flex; flex-direction: row; align-items: center; gap: var(--s-2);\n              text-transform: none; letter-spacing: normal; font-size: var(--t-sm);\n              color: var(--c-ink); margin-top: var(--s-4); }\nlabel.check input { width: auto; }\n.form-actions { display: flex; align-items: center; gap: var(--s-4); margin-top: var(--s-5); }\n\n// ----------------------------------------------------------------- cards\n.cards { display: grid; gap: var(--s-5); list-style: none; margin: 0; padding: 0;\n         grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); }\n.card { border: 1px solid var(--c-border); display: grid; }\n.card-body { padding: var(--s-5); display: grid; gap: var(--s-1); }\n.default-tag { font-weight: var(--w-semibold); font-size: var(--t-sm); margin: 0; }\n.name { font-weight: var(--w-semibold); font-size: var(--t-sm); margin: 0; }\naddress { font-style: normal; font-size: var(--t-sm); color: var(--c-ink-soft); line-height: 1.8; }\n\n.card-actions { display: grid; grid-template-columns: 1fr auto 1fr; align-items: stretch;\n                border-top: 1px solid var(--c-border); background: var(--c-surface-sunk); }\n.card-actions button { background: none; border: 0; cursor: pointer; font: inherit;\n                        font-size: var(--t-sm); color: var(--c-ink); padding: var(--s-3); }\n.card-actions button:hover { color: var(--c-accent); }\n.card-actions .divider { width: 1px; background: var(--c-border); }\n\n.btn { background: var(--c-accent); color: #fff; border: 0; cursor: pointer;\n       padding: var(--s-3) var(--s-6); font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide); }\n.btn:disabled { opacity: 0.6; cursor: default; }\n.link { background: none; border: 0; cursor: pointer; padding: 0; font-size: var(--t-xs);\n        color: var(--c-accent); text-decoration: underline; text-underline-offset: 2px; }\n.empty { font-size: var(--t-sm); color: var(--c-ink-muted); }\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3); margin-bottom: var(--s-4); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(AddressBookComponent, { className: "AddressBookComponent", filePath: "src/app/features/user/address-book.ts", lineNumber: 18 }); })();
