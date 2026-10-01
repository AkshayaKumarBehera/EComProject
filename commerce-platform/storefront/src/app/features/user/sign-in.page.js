import { Component, ChangeDetectionStrategy, inject, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';
import * as i0 from "@angular/core";
const _c0 = ["phoneInput"];
const _c1 = ["otpInput"];
function SignInPageComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 5);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function SignInPageComponent_Case_6_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 8);
    i0.ɵɵtext(1, "We will send a one-time code to your mobile number.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "form", 9);
    i0.ɵɵlistener("submit", function SignInPageComponent_Case_6_Template_form_submit_2_listener($event) { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.sendOtp($event)); });
    i0.ɵɵelementStart(3, "label", 10);
    i0.ɵɵtext(4, "Mobile number");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "div", 11)(6, "span", 12);
    i0.ɵɵtext(7, "+91");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(8, "input", 13, 0);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(10, "button", 14);
    i0.ɵɵtext(11);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(12, "p", 15);
    i0.ɵɵtext(13, " Prefer a password? ");
    i0.ɵɵelementStart(14, "button", 16);
    i0.ɵɵlistener("click", function SignInPageComponent_Case_6_Template_button_click_14_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.store.usePassword()); });
    i0.ɵɵtext(15, "Sign in with email");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(10);
    i0.ɵɵproperty("disabled", ctx_r1.store.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.busy() ? "Sending\u2026" : "Send code", " ");
} }
function SignInPageComponent_Case_7_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 8);
    i0.ɵɵtext(1, " Enter the 6-digit code sent to ");
    i0.ɵɵelementStart(2, "strong");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵtext(4, ". ");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(5, "form", 9);
    i0.ɵɵlistener("submit", function SignInPageComponent_Case_7_Template_form_submit_5_listener($event) { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.verifyOtp($event)); });
    i0.ɵɵelementStart(6, "label", 17);
    i0.ɵɵtext(7, "One-time code");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(8, "input", 18, 1);
    i0.ɵɵelementStart(10, "button", 14);
    i0.ɵɵtext(11);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(12, "p", 15)(13, "button", 16);
    i0.ɵɵlistener("click", function SignInPageComponent_Case_7_Template_button_click_13_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.store.useOtp()); });
    i0.ɵɵtext(14, " Use a different number ");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("+91 ", ctx_r1.store.phone());
    i0.ɵɵadvance(7);
    i0.ɵɵproperty("disabled", ctx_r1.store.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.busy() ? "Checking\u2026" : "Verify and sign in", " ");
} }
function SignInPageComponent_Case_8_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 8);
    i0.ɵɵtext(1, "Sign in with your email address.");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "form", 9);
    i0.ɵɵlistener("submit", function SignInPageComponent_Case_8_Template_form_submit_2_listener($event) { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.signInWithPassword($event)); });
    i0.ɵɵelementStart(3, "label", 19);
    i0.ɵɵtext(4, "Email");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(5, "input", 20);
    i0.ɵɵelementStart(6, "label", 21);
    i0.ɵɵtext(7, "Password");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(8, "input", 22);
    i0.ɵɵelementStart(9, "button", 14);
    i0.ɵɵtext(10);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(11, "p", 15)(12, "button", 16);
    i0.ɵɵlistener("click", function SignInPageComponent_Case_8_Template_button_click_12_listener() { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.store.useOtp()); });
    i0.ɵɵtext(13, " Sign in with a one-time code instead ");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(9);
    i0.ɵɵproperty("disabled", ctx_r1.store.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.busy() ? "Signing in\u2026" : "Sign in", " ");
} }
/**
 * Sign in.
 *
 * <p>Phone and OTP first, email and password second — the order Indian D2C
 * customers expect, and the one that removes the password from the common path
 * entirely. Most people here have never set a password on this account, so
 * leading with one would ask a question they cannot answer.
 *
 * <p>Never says whether a number is registered. The OTP request returns the same
 * response either way by design, and the screen advances to the code step
 * regardless — branching on it would turn this page into a way to test which
 * numbers shop here.
 */
export class SignInPageComponent {
    store = inject(UserStore);
    context = inject(StoreContextService);
    router = inject(Router);
    phoneInput = viewChild('phoneInput', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "phoneInput" }] : /* istanbul ignore next */ []));
    otpInput = viewChild('otpInput', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "otpInput" }] : /* istanbul ignore next */ []));
    async sendOtp(event) {
        event.preventDefault();
        const phone = this.phoneInput()?.nativeElement.value.replace(/\s/g, '') ?? '';
        await this.store.sendOtp(phone);
    }
    async verifyOtp(event) {
        event.preventDefault();
        const otp = this.otpInput()?.nativeElement.value ?? '';
        if (await this.store.verifyOtp(otp))
            this.afterSignIn();
    }
    async signInWithPassword(event) {
        event.preventDefault();
        const form = event.target;
        const email = form.elements.namedItem('email').value;
        const password = form.elements.namedItem('password').value;
        if (await this.store.signInWithPassword(email, password))
            this.afterSignIn();
    }
    path(page) {
        return this.context.path(page);
    }
    /** Returns to the account area; a redirect target is a later refinement. */
    afterSignIn() {
        void this.router.navigate(this.context.route('account'));
    }
    static ɵfac = function SignInPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SignInPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SignInPageComponent, selectors: [["app-sign-in-page"]], viewQuery: function SignInPageComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.phoneInput, _c0, 5)(ctx.otpInput, _c1, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance(2);
        } }, decls: 14, vars: 3, consts: [["phoneInput", ""], ["otpInput", ""], ["id", "main", 1, "wrap"], ["aria-labelledby", "signin-h", 1, "panel"], ["id", "signin-h"], ["role", "alert", 1, "error"], [1, "fine"], [3, "href"], [1, "lede"], [3, "submit"], ["for", "phone"], [1, "phone-field"], ["aria-hidden", "true", 1, "cc"], ["id", "phone", "name", "phone", "type", "tel", "inputmode", "numeric", "autocomplete", "tel-national", "maxlength", "10", "required", "", "pattern", "[6-9][0-9]{9}", "placeholder", "98000 00000"], ["type", "submit", 1, "btn", 3, "disabled"], [1, "alt"], ["type", "button", 1, "link", 3, "click"], ["for", "otp"], ["id", "otp", "name", "otp", "type", "text", "inputmode", "numeric", "autocomplete", "one-time-code", "maxlength", "6", "required", "", "pattern", "[0-9]{6}", "placeholder", "\u00B7\u00B7\u00B7\u00B7\u00B7\u00B7", 1, "otp"], ["for", "email"], ["id", "email", "name", "email", "type", "email", "autocomplete", "email", "required", "", "placeholder", "you@example.com"], ["for", "password"], ["id", "password", "name", "password", "type", "password", "autocomplete", "current-password", "required", ""]], template: function SignInPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 2)(2, "section", 3)(3, "h1", 4);
            i0.ɵɵtext(4, "Sign in");
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(5, SignInPageComponent_Conditional_5_Template, 2, 1, "p", 5);
            i0.ɵɵconditionalCreate(6, SignInPageComponent_Case_6_Template, 16, 2)(7, SignInPageComponent_Case_7_Template, 15, 3)(8, SignInPageComponent_Case_8_Template, 14, 2);
            i0.ɵɵelementStart(9, "p", 6);
            i0.ɵɵtext(10, " New here? ");
            i0.ɵɵelementStart(11, "a", 7);
            i0.ɵɵtext(12, "Create an account");
            i0.ɵɵelementEnd()()()();
            i0.ɵɵelement(13, "app-site-footer");
        } if (rf & 2) {
            let tmp_0_0;
            let tmp_1_0;
            i0.ɵɵadvance(5);
            i0.ɵɵconditional((tmp_0_0 = ctx.store.error()) ? 5 : -1, tmp_0_0);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_1_0 = ctx.store.step()) === "phone" ? 6 : tmp_1_0 === "otp" ? 7 : tmp_1_0 === "password" ? 8 : -1);
            i0.ɵɵadvance(5);
            i0.ɵɵproperty("href", ctx.path("sign-up"), i0.ɵɵsanitizeUrl);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.wrap[_ngcontent-%COMP%] { display: grid; place-items: start center; padding-block: var(--%NS%s-12) var(--%NS%s-16);\n        padding-inline: var(--%NS%s-4); }\n.panel[_ngcontent-%COMP%] { width: 100%; max-width: 26rem; background: var(--%NS%c-surface);\n         border: 1px solid var(--%NS%c-border); padding: var(--%NS%s-8); }\n\nh1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl); font-weight: var(--%NS%w-regular);\n     margin-bottom: var(--%NS%s-3); }\n.lede[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin-bottom: var(--%NS%s-6); }\n\nform[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); }\nlabel[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n        letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n        margin-top: var(--%NS%s-3); }\ninput[_ngcontent-%COMP%] { padding: var(--%NS%s-3) var(--%NS%s-4); font-size: var(--%NS%t-base);\n        border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n        background: var(--%NS%c-surface-sunk); color: var(--%NS%c-ink); width: 100%; }\ninput[_ngcontent-%COMP%]:focus { background: var(--%NS%c-surface); border-color: var(--%NS%c-accent); }\n\n\n\n.phone-field[_ngcontent-%COMP%] { display: flex; align-items: stretch; }\n.cc[_ngcontent-%COMP%] { display: grid; place-items: center; padding-inline: var(--%NS%s-3);\n      border: 1px solid var(--%NS%c-border-strong); border-inline-end: 0;\n      background: var(--%NS%c-surface-deep); font-size: var(--%NS%t-sm);\n      color: var(--%NS%c-ink-soft); border-radius: var(--%NS%radius) 0 0 var(--%NS%radius); }\n.phone-field[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { border-radius: 0 var(--%NS%radius) var(--%NS%radius) 0; }\n\n.otp[_ngcontent-%COMP%] { letter-spacing: 0.5em; font-size: var(--%NS%t-xl); text-align: center;\n       font-variant-numeric: tabular-nums; }\n\n.btn[_ngcontent-%COMP%] { margin-top: var(--%NS%s-5); background: var(--%NS%c-accent); color: #fff; border: 0;\n       cursor: pointer; padding: var(--%NS%s-4); font-size: var(--%NS%t-xs);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.btn[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n\n.error[_ngcontent-%COMP%] { background: var(--%NS%c-accent-soft); border-inline-start: 3px solid var(--%NS%c-accent);\n         color: var(--%NS%c-ink); font-size: var(--%NS%t-sm); padding: var(--%NS%s-3) var(--%NS%s-4);\n         margin-bottom: var(--%NS%s-5); }\n\n.alt[_ngcontent-%COMP%] { margin-top: var(--%NS%s-5); font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.link[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; color: var(--%NS%c-accent);\n        font-size: inherit; text-decoration: underline; text-underline-offset: 2px;\n        padding: 0; }\n\n.fine[_ngcontent-%COMP%] { margin-top: var(--%NS%s-8); padding-top: var(--%NS%s-5);\n        border-top: 1px solid var(--%NS%c-border); font-size: var(--%NS%t-sm);\n        color: var(--%NS%c-ink-soft); }\n.fine[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 2px; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SignInPageComponent, [{
        type: Component,
        args: [{ selector: 'app-sign-in-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"wrap\">\n  <section class=\"panel\" aria-labelledby=\"signin-h\">\n    <h1 id=\"signin-h\">Sign in</h1>\n\n    @if (store.error(); as message) {\n      <p class=\"error\" role=\"alert\">{{ message }}</p>\n    }\n\n    @switch (store.step()) {\n      @case ('phone') {\n        <p class=\"lede\">We will send a one-time code to your mobile number.</p>\n        <form (submit)=\"sendOtp($event)\">\n          <label for=\"phone\">Mobile number</label>\n          <div class=\"phone-field\">\n            <span class=\"cc\" aria-hidden=\"true\">+91</span>\n            <input #phoneInput id=\"phone\" name=\"phone\" type=\"tel\" inputmode=\"numeric\"\n                   autocomplete=\"tel-national\" maxlength=\"10\" required\n                   pattern=\"[6-9][0-9]{9}\" placeholder=\"98000 00000\">\n          </div>\n          <button type=\"submit\" class=\"btn\" [disabled]=\"store.busy()\">\n            {{ store.busy() ? 'Sending\u2026' : 'Send code' }}\n          </button>\n        </form>\n\n        <p class=\"alt\">\n          Prefer a password? <button type=\"button\" class=\"link\"\n            (click)=\"store.usePassword()\">Sign in with email</button>\n        </p>\n      }\n\n      @case ('otp') {\n        <p class=\"lede\">\n          Enter the 6-digit code sent to <strong>+91 {{ store.phone() }}</strong>.\n        </p>\n        <form (submit)=\"verifyOtp($event)\">\n          <label for=\"otp\">One-time code</label>\n          <input #otpInput id=\"otp\" name=\"otp\" type=\"text\" inputmode=\"numeric\"\n                 autocomplete=\"one-time-code\" maxlength=\"6\" required\n                 pattern=\"[0-9]{6}\" placeholder=\"\u00B7\u00B7\u00B7\u00B7\u00B7\u00B7\" class=\"otp\">\n          <button type=\"submit\" class=\"btn\" [disabled]=\"store.busy()\">\n            {{ store.busy() ? 'Checking\u2026' : 'Verify and sign in' }}\n          </button>\n        </form>\n\n        <p class=\"alt\">\n          <button type=\"button\" class=\"link\" (click)=\"store.useOtp()\">\n            Use a different number\n          </button>\n        </p>\n      }\n\n      @case ('password') {\n        <p class=\"lede\">Sign in with your email address.</p>\n        <form (submit)=\"signInWithPassword($event)\">\n          <label for=\"email\">Email</label>\n          <input id=\"email\" name=\"email\" type=\"email\" autocomplete=\"email\" required\n                 placeholder=\"you@example.com\">\n\n          <label for=\"password\">Password</label>\n          <input id=\"password\" name=\"password\" type=\"password\"\n                 autocomplete=\"current-password\" required>\n\n          <button type=\"submit\" class=\"btn\" [disabled]=\"store.busy()\">\n            {{ store.busy() ? 'Signing in\u2026' : 'Sign in' }}\n          </button>\n        </form>\n\n        <p class=\"alt\">\n          <button type=\"button\" class=\"link\" (click)=\"store.useOtp()\">\n            Sign in with a one-time code instead\n          </button>\n        </p>\n      }\n    }\n\n    <p class=\"fine\">\n      New here? <a [href]=\"path('sign-up')\">Create an account</a>\n    </p>\n  </section>\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.wrap { display: grid; place-items: start center; padding-block: var(--s-12) var(--s-16);\n        padding-inline: var(--s-4); }\n.panel { width: 100%; max-width: 26rem; background: var(--c-surface);\n         border: 1px solid var(--c-border); padding: var(--s-8); }\n\nh1 { font-family: var(--f-display); font-size: var(--t-2xl); font-weight: var(--w-regular);\n     margin-bottom: var(--s-3); }\n.lede { font-size: var(--t-sm); color: var(--c-ink-soft); margin-bottom: var(--s-6); }\n\nform { display: grid; gap: var(--s-2); }\nlabel { font-size: var(--t-xs); text-transform: uppercase;\n        letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n        margin-top: var(--s-3); }\ninput { padding: var(--s-3) var(--s-4); font-size: var(--t-base);\n        border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n        background: var(--c-surface-sunk); color: var(--c-ink); width: 100%; }\ninput:focus { background: var(--c-surface); border-color: var(--c-accent); }\n\n/* Country code shown as a fixed affix rather than a selector: this market is\n   India-only for now, and a one-option dropdown is a decision nobody needs. */\n.phone-field { display: flex; align-items: stretch; }\n.cc { display: grid; place-items: center; padding-inline: var(--s-3);\n      border: 1px solid var(--c-border-strong); border-inline-end: 0;\n      background: var(--c-surface-deep); font-size: var(--t-sm);\n      color: var(--c-ink-soft); border-radius: var(--radius) 0 0 var(--radius); }\n.phone-field input { border-radius: 0 var(--radius) var(--radius) 0; }\n\n.otp { letter-spacing: 0.5em; font-size: var(--t-xl); text-align: center;\n       font-variant-numeric: tabular-nums; }\n\n.btn { margin-top: var(--s-5); background: var(--c-accent); color: #fff; border: 0;\n       cursor: pointer; padding: var(--s-4); font-size: var(--t-xs);\n       text-transform: uppercase; letter-spacing: var(--track-wide); }\n.btn:hover:not(:disabled) { background: var(--c-accent-hover); }\n.btn:disabled { opacity: 0.6; cursor: default; }\n\n.error { background: var(--c-accent-soft); border-inline-start: 3px solid var(--c-accent);\n         color: var(--c-ink); font-size: var(--t-sm); padding: var(--s-3) var(--s-4);\n         margin-bottom: var(--s-5); }\n\n.alt { margin-top: var(--s-5); font-size: var(--t-sm); color: var(--c-ink-soft); }\n.link { background: none; border: 0; cursor: pointer; color: var(--c-accent);\n        font-size: inherit; text-decoration: underline; text-underline-offset: 2px;\n        padding: 0; }\n\n.fine { margin-top: var(--s-8); padding-top: var(--s-5);\n        border-top: 1px solid var(--c-border); font-size: var(--t-sm);\n        color: var(--c-ink-soft); }\n.fine a { color: var(--c-accent); text-decoration: underline; text-underline-offset: 2px; }\n"] }]
    }], null, { phoneInput: [{ type: i0.ViewChild, args: ['phoneInput', { isSignal: true }] }], otpInput: [{ type: i0.ViewChild, args: ['otpInput', { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SignInPageComponent, { className: "SignInPageComponent", filePath: "src/app/features/user/sign-in.page.ts", lineNumber: 28 }); })();
