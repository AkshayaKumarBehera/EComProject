import { Component, ChangeDetectionStrategy, inject, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';
import * as i0 from "@angular/core";
const _c0 = ["phoneInput"];
const _c1 = ["otpInput"];
function SignUpPageComponent_Conditional_12_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function SignUpPageComponent_Case_13_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 9);
    i0.ɵɵtext(1, "We will text you a code to confirm your number.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "form", 10);
    i0.ɵɵlistener("submit", function SignUpPageComponent_Case_13_Template_form_submit_2_listener($event) { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.sendCode($event)); });
    i0.ɵɵelementStart(3, "label", 11);
    i0.ɵɵtext(4, "Mobile number");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "div", 12)(6, "span", 13);
    i0.ɵɵtext(7, "+91");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(8, "input", 14, 0);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(10, "button", 15);
    i0.ɵɵtext(11);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(10);
    i0.ɵɵproperty("disabled", ctx_r1.store.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.busy() ? "Sending\u2026" : "Send code", " ");
} }
function SignUpPageComponent_Case_14_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 9);
    i0.ɵɵtext(1, "Enter the code sent to ");
    i0.ɵɵelementStart(2, "strong");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵtext(4, ".");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "form", 10);
    i0.ɵɵlistener("submit", function SignUpPageComponent_Case_14_Template_form_submit_5_listener($event) { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.confirmCode($event)); });
    i0.ɵɵelementStart(6, "label", 16);
    i0.ɵɵtext(7, "One-time code");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(8, "input", 17, 1);
    i0.ɵɵelementStart(10, "button", 18);
    i0.ɵɵtext(11, "Continue");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(12, "p", 19)(13, "button", 20);
    i0.ɵɵlistener("click", function SignUpPageComponent_Case_14_Template_button_click_13_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.store.restartSignUp()); });
    i0.ɵɵtext(14, " Use a different number ");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("+91 ", ctx_r1.store.phone());
} }
function SignUpPageComponent_Case_15_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 9);
    i0.ɵɵtext(1, "Almost done \u2014 just your name and email.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "form", 10);
    i0.ɵɵlistener("submit", function SignUpPageComponent_Case_15_Template_form_submit_2_listener($event) { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.complete($event)); });
    i0.ɵɵelementStart(3, "div", 21)(4, "div")(5, "label", 22);
    i0.ɵɵtext(6, "First name");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(7, "input", 23);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(8, "div")(9, "label", 24);
    i0.ɵɵtext(10, "Last name");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(11, "input", 25);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(12, "label", 26);
    i0.ɵɵtext(13, "Email");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(14, "input", 27);
    i0.ɵɵelementStart(15, "p", 28);
    i0.ɵɵtext(16, "For order confirmations and invoices.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(17, "button", 15);
    i0.ɵɵtext(18);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(17);
    i0.ɵɵproperty("disabled", ctx_r1.store.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.busy() ? "Creating\u2026" : "Create account", " ");
} }
/**
 * Create an account.
 *
 * <p>Three steps: number, code, details. The number is verified before any
 * details are asked for, so an abandoned sign-up leaves nothing behind — and the
 * customer is not made to fill a form before finding out the number is already
 * registered.
 *
 * <p>No password field. The account is created OTP-only and a password can be
 * set later from the profile; asking for one here adds a field most customers
 * will never use again, on the screen where drop-off is highest.
 */
export class SignUpPageComponent {
    store = inject(UserStore);
    context = inject(StoreContextService);
    router = inject(Router);
    phoneInput = viewChild('phoneInput', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "phoneInput" }] : /* istanbul ignore next */ []));
    otpInput = viewChild('otpInput', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "otpInput" }] : /* istanbul ignore next */ []));
    async sendCode(event) {
        event.preventDefault();
        await this.store.sendRegistrationOtp(this.phoneInput()?.nativeElement.value.replace(/\s/g, '') ?? '');
    }
    confirmCode(event) {
        event.preventDefault();
        // Held rather than verified now: an OTP is single-use, and checking it here
        // would consume it before the details are submitted.
        this.store.captureOtp(this.otpInput()?.nativeElement.value ?? '');
    }
    async complete(event) {
        event.preventDefault();
        const form = event.target;
        const value = (name) => form.elements.namedItem(name).value.trim();
        const created = await this.store.completeSignUp({
            email: value('email'), firstName: value('firstName'), lastName: value('lastName'),
        });
        if (created)
            void this.router.navigate(this.context.route('account'));
    }
    path(page) {
        return this.context.path(page);
    }
    static ɵfac = function SignUpPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SignUpPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SignUpPageComponent, selectors: [["app-sign-up-page"]], viewQuery: function SignUpPageComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.phoneInput, _c0, 5)(ctx.otpInput, _c1, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance(2);
        } }, decls: 21, vars: 13, consts: [["phoneInput", ""], ["otpInput", ""], ["id", "main", 1, "wrap"], ["aria-labelledby", "signup-h", 1, "panel"], ["id", "signup-h"], ["aria-label", "Progress", 1, "steps"], ["role", "alert", 1, "error"], [1, "fine"], [3, "href"], [1, "lede"], [3, "submit"], ["for", "phone"], [1, "phone-field"], ["aria-hidden", "true", 1, "cc"], ["id", "phone", "name", "phone", "type", "tel", "inputmode", "numeric", "autocomplete", "tel-national", "maxlength", "10", "required", "", "pattern", "[6-9][0-9]{9}", "placeholder", "98000 00000"], ["type", "submit", 1, "btn", 3, "disabled"], ["for", "otp"], ["id", "otp", "name", "otp", "type", "text", "inputmode", "numeric", "autocomplete", "one-time-code", "maxlength", "6", "required", "", "pattern", "[0-9]{6}", "placeholder", "\u00B7\u00B7\u00B7\u00B7\u00B7\u00B7", 1, "otp"], ["type", "submit", 1, "btn"], [1, "alt"], ["type", "button", 1, "link", 3, "click"], [1, "row"], ["for", "firstName"], ["id", "firstName", "name", "firstName", "autocomplete", "given-name", "required", ""], ["for", "lastName"], ["id", "lastName", "name", "lastName", "autocomplete", "family-name"], ["for", "email"], ["id", "email", "name", "email", "type", "email", "autocomplete", "email", "required", "", "placeholder", "you@example.com"], [1, "hint"]], template: function SignUpPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 2)(2, "section", 3)(3, "h1", 4);
            i0.ɵɵtext(4, "Create your account");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(5, "ol", 5)(6, "li");
            i0.ɵɵtext(7, "Mobile");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(8, "li");
            i0.ɵɵtext(9, "Verify");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(10, "li");
            i0.ɵɵtext(11, "Details");
            i0.ɵɵelementEnd()();
            i0.ɵɵconditionalCreate(12, SignUpPageComponent_Conditional_12_Template, 2, 1, "p", 6);
            i0.ɵɵconditionalCreate(13, SignUpPageComponent_Case_13_Template, 12, 2)(14, SignUpPageComponent_Case_14_Template, 15, 1)(15, SignUpPageComponent_Case_15_Template, 19, 2);
            i0.ɵɵelementStart(16, "p", 7);
            i0.ɵɵtext(17, " Already have an account? ");
            i0.ɵɵelementStart(18, "a", 8);
            i0.ɵɵtext(19, "Sign in");
            i0.ɵɵelementEnd()()()();
            i0.ɵɵelement(20, "app-site-footer");
        } if (rf & 2) {
            let tmp_5_0;
            let tmp_6_0;
            i0.ɵɵadvance(6);
            i0.ɵɵclassProp("on", ctx.store.signUpStep() === "phone")("done", ctx.store.signUpStep() !== "phone");
            i0.ɵɵadvance(2);
            i0.ɵɵclassProp("on", ctx.store.signUpStep() === "otp")("done", ctx.store.signUpStep() === "details");
            i0.ɵɵadvance(2);
            i0.ɵɵclassProp("on", ctx.store.signUpStep() === "details");
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_5_0 = ctx.store.error()) ? 12 : -1, tmp_5_0);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_6_0 = ctx.store.signUpStep()) === "phone" ? 13 : tmp_6_0 === "otp" ? 14 : tmp_6_0 === "details" ? 15 : -1);
            i0.ɵɵadvance(5);
            i0.ɵɵproperty("href", ctx.path("sign-in"), i0.ɵɵsanitizeUrl);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.wrap[_ngcontent-%COMP%] { display: grid; place-items: start center; padding-block: var(--%NS%s-12) var(--%NS%s-16);\n        padding-inline: var(--%NS%s-4); }\n.panel[_ngcontent-%COMP%] { width: 100%; max-width: 26rem; background: var(--%NS%c-surface);\n         border: 1px solid var(--%NS%c-border); padding: var(--%NS%s-8); }\nh1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl); font-weight: var(--%NS%w-regular); }\n\n\n\n.steps[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-2); margin-block: var(--%NS%s-5); counter-reset: step; }\n.steps[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { flex: 1; font-size: 10px; text-transform: uppercase;\n            letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted);\n            padding-top: var(--%NS%s-2); border-top: 2px solid var(--%NS%c-border); }\n.steps[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]::before { counter-increment: step; content: counter(step) \". \"; }\n.steps[_ngcontent-%COMP%]   .on[_ngcontent-%COMP%]   { color: var(--%NS%c-accent); border-top-color: var(--%NS%c-accent); }\n.steps[_ngcontent-%COMP%]   .done[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); border-top-color: var(--%NS%c-ink-soft); }\n\n.lede[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin-bottom: var(--%NS%s-5); }\nform[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); }\n.row[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-3); grid-template-columns: 1fr 1fr; }\nlabel[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-3); }\ninput[_ngcontent-%COMP%] { width: 100%; padding: var(--%NS%s-3) var(--%NS%s-4); font-size: var(--%NS%t-base);\n        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n        background: var(--%NS%c-surface-sunk); }\ninput[_ngcontent-%COMP%]:focus { background: var(--%NS%c-surface); border-color: var(--%NS%c-accent); }\n.hint[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-1); }\n\n.phone-field[_ngcontent-%COMP%] { display: flex; }\n.cc[_ngcontent-%COMP%] { display: grid; place-items: center; padding-inline: var(--%NS%s-3);\n      border: 1px solid var(--%NS%c-border-strong); border-inline-end: 0;\n      background: var(--%NS%c-surface-deep); font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft);\n      border-radius: var(--%NS%radius) 0 0 var(--%NS%radius); }\n.phone-field[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { border-radius: 0 var(--%NS%radius) var(--%NS%radius) 0; }\n.otp[_ngcontent-%COMP%] { letter-spacing: 0.5em; font-size: var(--%NS%t-xl); text-align: center;\n       font-variant-numeric: tabular-nums; }\n\n.btn[_ngcontent-%COMP%] { margin-top: var(--%NS%s-5); background: var(--%NS%c-accent); color: #fff; border: 0;\n       cursor: pointer; padding: var(--%NS%s-4); font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.btn[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4); margin-bottom: var(--%NS%s-4); }\n.alt[_ngcontent-%COMP%] { margin-top: var(--%NS%s-4); font-size: var(--%NS%t-sm); }\n.link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; color: var(--%NS%c-accent);\n        font-size: inherit; text-decoration: underline; text-underline-offset: 2px; padding: 0; }\n.fine[_ngcontent-%COMP%] { margin-top: var(--%NS%s-8); padding-top: var(--%NS%s-5);\n        border-top: 1px solid var(--%NS%c-border); font-size: var(--%NS%t-sm);\n        color: var(--%NS%c-ink-soft); }\n.fine[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 2px; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SignUpPageComponent, [{
        type: Component,
        args: [{ selector: 'app-sign-up-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"wrap\">\n  <section class=\"panel\" aria-labelledby=\"signup-h\">\n    <h1 id=\"signup-h\">Create your account</h1>\n\n    <ol class=\"steps\" aria-label=\"Progress\">\n      <li [class.on]=\"store.signUpStep() === 'phone'\"\n          [class.done]=\"store.signUpStep() !== 'phone'\">Mobile</li>\n      <li [class.on]=\"store.signUpStep() === 'otp'\"\n          [class.done]=\"store.signUpStep() === 'details'\">Verify</li>\n      <li [class.on]=\"store.signUpStep() === 'details'\">Details</li>\n    </ol>\n\n    @if (store.error(); as message) {\n      <p class=\"error\" role=\"alert\">{{ message }}</p>\n    }\n\n    @switch (store.signUpStep()) {\n      @case ('phone') {\n        <p class=\"lede\">We will text you a code to confirm your number.</p>\n        <form (submit)=\"sendCode($event)\">\n          <label for=\"phone\">Mobile number</label>\n          <div class=\"phone-field\">\n            <span class=\"cc\" aria-hidden=\"true\">+91</span>\n            <input #phoneInput id=\"phone\" name=\"phone\" type=\"tel\" inputmode=\"numeric\"\n                   autocomplete=\"tel-national\" maxlength=\"10\" required\n                   pattern=\"[6-9][0-9]{9}\" placeholder=\"98000 00000\">\n          </div>\n          <button type=\"submit\" class=\"btn\" [disabled]=\"store.busy()\">\n            {{ store.busy() ? 'Sending\u2026' : 'Send code' }}\n          </button>\n        </form>\n      }\n\n      @case ('otp') {\n        <p class=\"lede\">Enter the code sent to <strong>+91 {{ store.phone() }}</strong>.</p>\n        <form (submit)=\"confirmCode($event)\">\n          <label for=\"otp\">One-time code</label>\n          <input #otpInput id=\"otp\" name=\"otp\" type=\"text\" inputmode=\"numeric\"\n                 autocomplete=\"one-time-code\" maxlength=\"6\" required\n                 pattern=\"[0-9]{6}\" placeholder=\"\u00B7\u00B7\u00B7\u00B7\u00B7\u00B7\" class=\"otp\">\n          <button type=\"submit\" class=\"btn\">Continue</button>\n        </form>\n        <p class=\"alt\">\n          <button type=\"button\" class=\"link\" (click)=\"store.restartSignUp()\">\n            Use a different number\n          </button>\n        </p>\n      }\n\n      @case ('details') {\n        <p class=\"lede\">Almost done \u2014 just your name and email.</p>\n        <form (submit)=\"complete($event)\">\n          <div class=\"row\">\n            <div><label for=\"firstName\">First name</label>\n              <input id=\"firstName\" name=\"firstName\" autocomplete=\"given-name\" required></div>\n            <div><label for=\"lastName\">Last name</label>\n              <input id=\"lastName\" name=\"lastName\" autocomplete=\"family-name\"></div>\n          </div>\n\n          <label for=\"email\">Email</label>\n          <input id=\"email\" name=\"email\" type=\"email\" autocomplete=\"email\" required\n                 placeholder=\"you@example.com\">\n          <p class=\"hint\">For order confirmations and invoices.</p>\n\n          <button type=\"submit\" class=\"btn\" [disabled]=\"store.busy()\">\n            {{ store.busy() ? 'Creating\u2026' : 'Create account' }}\n          </button>\n        </form>\n      }\n    }\n\n    <p class=\"fine\">\n      Already have an account?\n      <a [href]=\"path('sign-in')\">Sign in</a>\n    </p>\n  </section>\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.wrap { display: grid; place-items: start center; padding-block: var(--s-12) var(--s-16);\n        padding-inline: var(--s-4); }\n.panel { width: 100%; max-width: 26rem; background: var(--c-surface);\n         border: 1px solid var(--c-border); padding: var(--s-8); }\nh1 { font-family: var(--f-display); font-size: var(--t-2xl); font-weight: var(--w-regular); }\n\n/* Numbered because the flow genuinely is a sequence \u2014 the customer cannot\n   reach step three without finishing step two. */\n.steps { display: flex; gap: var(--s-2); margin-block: var(--s-5); counter-reset: step; }\n.steps li { flex: 1; font-size: 10px; text-transform: uppercase;\n            letter-spacing: var(--track-wide); color: var(--c-ink-muted);\n            padding-top: var(--s-2); border-top: 2px solid var(--c-border); }\n.steps li::before { counter-increment: step; content: counter(step) \". \"; }\n.steps .on   { color: var(--c-accent); border-top-color: var(--c-accent); }\n.steps .done { color: var(--c-ink-soft); border-top-color: var(--c-ink-soft); }\n\n.lede { font-size: var(--t-sm); color: var(--c-ink-soft); margin-bottom: var(--s-5); }\nform { display: grid; gap: var(--s-2); }\n.row { display: grid; gap: var(--s-3); grid-template-columns: 1fr 1fr; }\nlabel { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft); margin-top: var(--s-3); }\ninput { width: 100%; padding: var(--s-3) var(--s-4); font-size: var(--t-base);\n        border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n        background: var(--c-surface-sunk); }\ninput:focus { background: var(--c-surface); border-color: var(--c-accent); }\n.hint { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-1); }\n\n.phone-field { display: flex; }\n.cc { display: grid; place-items: center; padding-inline: var(--s-3);\n      border: 1px solid var(--c-border-strong); border-inline-end: 0;\n      background: var(--c-surface-deep); font-size: var(--t-sm); color: var(--c-ink-soft);\n      border-radius: var(--radius) 0 0 var(--radius); }\n.phone-field input { border-radius: 0 var(--radius) var(--radius) 0; }\n.otp { letter-spacing: 0.5em; font-size: var(--t-xl); text-align: center;\n       font-variant-numeric: tabular-nums; }\n\n.btn { margin-top: var(--s-5); background: var(--c-accent); color: #fff; border: 0;\n       cursor: pointer; padding: var(--s-4); font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide); }\n.btn:hover:not(:disabled) { background: var(--c-accent-hover); }\n.btn:disabled { opacity: 0.6; cursor: default; }\n\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         font-size: var(--t-sm); padding: var(--s-3) var(--s-4); margin-bottom: var(--s-4); }\n.alt { margin-top: var(--s-4); font-size: var(--t-sm); }\n.link { background: none; border: 0; cursor: pointer; color: var(--c-accent);\n        font-size: inherit; text-decoration: underline; text-underline-offset: 2px; padding: 0; }\n.fine { margin-top: var(--s-8); padding-top: var(--s-5);\n        border-top: 1px solid var(--c-border); font-size: var(--t-sm);\n        color: var(--c-ink-soft); }\n.fine a { color: var(--c-accent); text-decoration: underline; text-underline-offset: 2px; }\n"] }]
    }], null, { phoneInput: [{ type: i0.ViewChild, args: ['phoneInput', { isSignal: true }] }], otpInput: [{ type: i0.ViewChild, args: ['otpInput', { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SignUpPageComponent, { className: "SignUpPageComponent", filePath: "src/app/features/user/sign-up.page.ts", lineNumber: 27 }); })();
