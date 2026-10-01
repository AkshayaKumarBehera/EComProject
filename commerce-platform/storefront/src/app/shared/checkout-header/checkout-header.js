import { Component, ChangeDetectionStrategy, input, inject } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.id;
function CheckoutHeaderComponent_For_7_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 8);
    i0.ɵɵtext(1, "completed");
    i0.ɵɵdomElementEnd();
} }
function CheckoutHeaderComponent_For_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li");
    i0.ɵɵdomElement(1, "span", 6);
    i0.ɵɵdomElementStart(2, "span", 7);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(4, CheckoutHeaderComponent_For_7_Conditional_4_Template, 2, 0, "span", 8);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const item_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵattribute("data-state", ctx_r1.state(item_r1.id))("aria-current", ctx_r1.state(item_r1.id) === "current" ? "step" : null);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(item_r1.label);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.state(item_r1.id) === "done" ? 4 : -1);
} }
/**
 * The header worn by the bag and checkout pages.
 *
 * <p>It replaces the site header rather than sitting under it. Checkout is a
 * funnel, and every navigation affordance in it is an exit: the mega-menu,
 * search and the promotional strip all lead away from the one action the page
 * exists for. What remains is the wordmark — still a way back, deliberately the
 * only one — and a progress rail that answers "how much more of this is there".
 */
export class CheckoutHeaderComponent {
    stage = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "stage" }] : /* istanbul ignore next */ []));
    context = inject(StoreContextService);
    stages = [
        { id: 'cart', label: 'Bag' },
        { id: 'address', label: 'Address' },
        { id: 'payment', label: 'Payment' },
    ];
    index(stage) {
        return this.stages.findIndex(s => s.id === stage);
    }
    state(stage) {
        const here = this.index(this.stage());
        const at = this.index(stage);
        return at < here ? 'done' : at === here ? 'current' : 'todo';
    }
    get home() {
        return this.context.path();
    }
    static ɵfac = function CheckoutHeaderComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CheckoutHeaderComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: CheckoutHeaderComponent, selectors: [["app-checkout-header"]], inputs: { stage: [1, "stage"] }, decls: 12, vars: 1, consts: [[1, "bar"], [1, "inner"], ["aria-label", "Kal\u0101 \u2014 home", 1, "wordmark", 3, "href"], ["aria-label", "Checkout progress", 1, "rail"], [1, "secure"], ["aria-hidden", "true", 1, "lock"], ["aria-hidden", "true", 1, "dot"], [1, "label"], [1, "sr"]], template: function CheckoutHeaderComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "header", 0)(1, "div", 1)(2, "a", 2);
            i0.ɵɵtext(3, "Kal\u0101");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(4, "nav", 3)(5, "ol");
            i0.ɵɵrepeaterCreate(6, CheckoutHeaderComponent_For_7_Template, 5, 4, "li", null, _forTrack0);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(8, "p", 4)(9, "span", 5);
            i0.ɵɵtext(10, "\uD83D\uDD12");
            i0.ɵɵdomElementEnd();
            i0.ɵɵtext(11, " Secure checkout ");
            i0.ɵɵdomElementEnd()()();
        } if (rf & 2) {
            i0.ɵɵadvance(2);
            i0.ɵɵdomProperty("href", ctx.home, i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(4);
            i0.ɵɵrepeater(ctx.stages);
        } }, styles: [".bar[_ngcontent-%COMP%] { position: sticky; top: 0; z-index: 20; background: var(--%NS%c-surface);\n       border-bottom: 1px solid var(--%NS%c-border); }\n.inner[_ngcontent-%COMP%] { max-width: var(--%NS%container); margin-inline: auto;\n         padding: var(--%NS%s-4) var(--%NS%s-5);\n         display: grid; grid-template-columns: auto 1fr; align-items: center;\n         gap: var(--%NS%s-5); }\n@media (min-width: 900px) { .inner[_ngcontent-%COMP%] { grid-template-columns: 12rem 1fr 12rem; } }\n\n.wordmark[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl); color: var(--%NS%c-accent);\n            text-decoration: none; letter-spacing: 0.02em; line-height: 1; }\n\n.rail[_ngcontent-%COMP%]   ol[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: flex-end; list-style: none;\n           margin: 0; padding: 0; }\n@media (min-width: 900px) { .rail[_ngcontent-%COMP%]   ol[_ngcontent-%COMP%] { justify-content: center; } }\n\n.rail[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2);\n           font-size: var(--%NS%t-xs); text-transform: uppercase;\n           letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   The[_ngcontent-%COMP%]   connector[_ngcontent-%COMP%]   belongs[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   step[_ngcontent-%COMP%]   it[_ngcontent-%COMP%]   leads[_ngcontent-%COMP%]   into[_ngcontent-%COMP%], so[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   line[_ngcontent-%COMP%]   between[_ngcontent-%COMP%]   two\n//[_ngcontent-%COMP%]   steps[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   filled[_ngcontent-%COMP%]   exactly[_ngcontent-%COMP%]   when[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   later[_ngcontent-%COMP%]   one[_ngcontent-%COMP%]   has[_ngcontent-%COMP%]   been[_ngcontent-%COMP%]   reached.\n.rail[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before { content: ''; width: 2rem; height: 1px;\n                        background: var(--%NS%c-border-strong); margin-inline: var(--%NS%s-3); }\n@media (min-width: 700px) { .rail[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before { width: 5rem; } }\n\n.dot[_ngcontent-%COMP%] { width: 8px; height: 8px; border-radius: 50%;\n       border: 1px solid var(--%NS%c-border-strong); background: var(--%NS%c-surface); }\n\n.rail[_ngcontent-%COMP%]   li[data-state='current'][_ngcontent-%COMP%] { color: var(--%NS%c-accent); font-weight: var(--%NS%w-semibold); }\n.rail[_ngcontent-%COMP%]   li[data-state='current'][_ngcontent-%COMP%]   .dot[_ngcontent-%COMP%] { background: var(--%NS%c-accent); border-color: var(--%NS%c-accent); }\n.rail[_ngcontent-%COMP%]   li[data-state='done'][_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); }\n.rail[_ngcontent-%COMP%]   li[data-state='done'][_ngcontent-%COMP%]   .dot[_ngcontent-%COMP%] { background: var(--%NS%c-ink-soft); border-color: var(--%NS%c-ink-soft); }\n.rail[_ngcontent-%COMP%]   li[data-state='done'][_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before, \n.rail[_ngcontent-%COMP%]   li[data-state='current'][_ngcontent-%COMP%]    + li[_ngcontent-%COMP%]::before { background: var(--%NS%c-border-strong); }\n.rail[_ngcontent-%COMP%]   li[data-state='done'][_ngcontent-%COMP%]    + li[data-state='done'][_ngcontent-%COMP%]::before, \n.rail[_ngcontent-%COMP%]   li[data-state='done'][_ngcontent-%COMP%]    + li[data-state='current'][_ngcontent-%COMP%]::before { background: var(--%NS%c-ink-soft); }\n\n.secure[_ngcontent-%COMP%] { display: none; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted);\n          text-align: end; }\n@media (min-width: 900px) { .secure[_ngcontent-%COMP%] { display: block; } }\n.lock[_ngcontent-%COMP%] { font-size: 10px; }\n\n.sr[_ngcontent-%COMP%] { position: absolute; width: 1px; height: 1px; overflow: hidden;\n      clip-path: inset(50%); white-space: nowrap; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CheckoutHeaderComponent, [{
        type: Component,
        args: [{ selector: 'app-checkout-header', changeDetection: ChangeDetectionStrategy.OnPush, template: "<header class=\"bar\">\n  <div class=\"inner\">\n    <a class=\"wordmark\" [href]=\"home\" aria-label=\"Kal\u0101 \u2014 home\">Kal\u0101</a>\n\n    <nav class=\"rail\" aria-label=\"Checkout progress\">\n      <ol>\n        @for (item of stages; track item.id) {\n          <li [attr.data-state]=\"state(item.id)\"\n              [attr.aria-current]=\"state(item.id) === 'current' ? 'step' : null\">\n            <span class=\"dot\" aria-hidden=\"true\"></span>\n            <span class=\"label\">{{ item.label }}</span>\n            @if (state(item.id) === 'done') {\n              <span class=\"sr\">completed</span>\n            }\n          </li>\n        }\n      </ol>\n    </nav>\n\n    <p class=\"secure\">\n      <span class=\"lock\" aria-hidden=\"true\">\uD83D\uDD12</span> Secure checkout\n    </p>\n  </div>\n</header>\n", styles: [".bar { position: sticky; top: 0; z-index: 20; background: var(--c-surface);\n       border-bottom: 1px solid var(--c-border); }\n.inner { max-width: var(--container); margin-inline: auto;\n         padding: var(--s-4) var(--s-5);\n         display: grid; grid-template-columns: auto 1fr; align-items: center;\n         gap: var(--s-5); }\n@media (min-width: 900px) { .inner { grid-template-columns: 12rem 1fr 12rem; } }\n\n.wordmark { font-family: var(--f-display); font-size: var(--t-2xl); color: var(--c-accent);\n            text-decoration: none; letter-spacing: 0.02em; line-height: 1; }\n\n.rail ol { display: flex; align-items: center; justify-content: flex-end; list-style: none;\n           margin: 0; padding: 0; }\n@media (min-width: 900px) { .rail ol { justify-content: center; } }\n\n.rail li { display: flex; align-items: center; gap: var(--s-2);\n           font-size: var(--t-xs); text-transform: uppercase;\n           letter-spacing: var(--track-wide); color: var(--c-ink-muted); }\n\n// The connector belongs to the step it leads into, so the line between two\n// steps is filled exactly when the later one has been reached.\n.rail li + li::before { content: ''; width: 2rem; height: 1px;\n                        background: var(--c-border-strong); margin-inline: var(--s-3); }\n@media (min-width: 700px) { .rail li + li::before { width: 5rem; } }\n\n.dot { width: 8px; height: 8px; border-radius: 50%;\n       border: 1px solid var(--c-border-strong); background: var(--c-surface); }\n\n.rail li[data-state='current'] { color: var(--c-accent); font-weight: var(--w-semibold); }\n.rail li[data-state='current'] .dot { background: var(--c-accent); border-color: var(--c-accent); }\n.rail li[data-state='done'] { color: var(--c-ink-soft); }\n.rail li[data-state='done'] .dot { background: var(--c-ink-soft); border-color: var(--c-ink-soft); }\n.rail li[data-state='done'] + li::before,\n.rail li[data-state='current'] + li::before { background: var(--c-border-strong); }\n.rail li[data-state='done'] + li[data-state='done']::before,\n.rail li[data-state='done'] + li[data-state='current']::before { background: var(--c-ink-soft); }\n\n.secure { display: none; font-size: var(--t-xs); color: var(--c-ink-muted);\n          text-align: end; }\n@media (min-width: 900px) { .secure { display: block; } }\n.lock { font-size: 10px; }\n\n.sr { position: absolute; width: 1px; height: 1px; overflow: hidden;\n      clip-path: inset(50%); white-space: nowrap; }\n"] }]
    }], null, { stage: [{ type: i0.Input, args: [{ isSignal: true, alias: "stage", required: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(CheckoutHeaderComponent, { className: "CheckoutHeaderComponent", filePath: "src/app/shared/checkout-header/checkout-header.ts", lineNumber: 21 }); })();
