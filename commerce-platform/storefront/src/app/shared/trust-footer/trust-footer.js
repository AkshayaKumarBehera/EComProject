import { Component, ChangeDetectionStrategy } from '@angular/core';
import * as i0 from "@angular/core";
function TrustFooterComponent_For_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const mark_r1 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(mark_r1);
} }
/**
 * The reassurance strip under the bag and checkout pages.
 *
 * <p>Payment marks are set as wordmarks rather than brand logo files. A logo
 * would have to be an inlined asset under the storefront's CSP, and shipping
 * third-party brand artwork is a licensing question, not a styling one. The
 * strip's job — showing that the familiar ways to pay are accepted — is done
 * either way, and only lists methods this store can actually take.
 */
export class TrustFooterComponent {
    marks = [
        'UPI', 'RuPay', 'VISA', 'Mastercard', 'Amex',
        'Net banking', 'Wallets', 'Cash on delivery',
    ];
    static ɵfac = function TrustFooterComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || TrustFooterComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: TrustFooterComponent, selectors: [["app-trust-footer"]], decls: 13, vars: 0, consts: [[1, "strip"], [1, "inner"], ["aria-label", "Accepted payment methods", 1, "marks"], [1, "assurance"], ["aria-hidden", "true"], [1, "help"], ["href", "mailto:care@example.com"]], template: function TrustFooterComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "footer", 0)(1, "div", 1)(2, "ul", 2);
            i0.ɵɵrepeaterCreate(3, TrustFooterComponent_For_4_Template, 2, 1, "li", null, i0.ɵɵrepeaterTrackByIdentity);
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(5, "p", 3)(6, "span", 4);
            i0.ɵɵtext(7, "\uD83D\uDD12");
            i0.ɵɵdomElementEnd();
            i0.ɵɵtext(8, " 256-bit encrypted \u00B7 Card details are never stored on our servers ");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(9, "p", 5);
            i0.ɵɵtext(10, " Need help? ");
            i0.ɵɵdomElementStart(11, "a", 6);
            i0.ɵɵtext(12, "Contact us");
            i0.ɵɵdomElementEnd()()()();
        } if (rf & 2) {
            i0.ɵɵadvance(3);
            i0.ɵɵrepeater(ctx.marks);
        } }, styles: [".strip[_ngcontent-%COMP%] { margin-top: var(--%NS%s-16); background: var(--%NS%c-surface-sunk);\n         border-top: 1px solid var(--%NS%c-border); }\n.inner[_ngcontent-%COMP%] { max-width: var(--%NS%container); margin-inline: auto;\n         padding: var(--%NS%s-6) var(--%NS%s-5);\n         display: grid; gap: var(--%NS%s-4); justify-items: center; text-align: center; }\n@media (min-width: 900px) {\n  .inner[_ngcontent-%COMP%] { grid-template-columns: 1fr auto; justify-items: start; text-align: start;\n           align-items: center; gap: var(--%NS%s-3) var(--%NS%s-8); }\n  .help[_ngcontent-%COMP%] { grid-column: 2; grid-row: 1 / span 2; justify-self: end; }\n}\n\n.marks[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); list-style: none;\n         margin: 0; padding: 0; justify-content: center; }\n@media (min-width: 900px) { .marks[_ngcontent-%COMP%] { justify-content: flex-start; } }\n\n.marks[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { font-size: 10px; text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n            color: var(--%NS%c-ink-soft); background: var(--%NS%c-surface);\n            border: 1px solid var(--%NS%c-border); border-radius: var(--%NS%radius);\n            padding: var(--%NS%s-2) var(--%NS%s-3); }\n\n.assurance[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin: 0; }\n.help[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin: 0; }\n.help[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(TrustFooterComponent, [{
        type: Component,
        args: [{ selector: 'app-trust-footer', changeDetection: ChangeDetectionStrategy.OnPush, template: "<footer class=\"strip\">\n  <div class=\"inner\">\n    <ul class=\"marks\" aria-label=\"Accepted payment methods\">\n      @for (mark of marks; track mark) {\n        <li>{{ mark }}</li>\n      }\n    </ul>\n\n    <p class=\"assurance\">\n      <span aria-hidden=\"true\">\uD83D\uDD12</span>\n      256-bit encrypted \u00B7 Card details are never stored on our servers\n    </p>\n\n    <p class=\"help\">\n      Need help? <a href=\"mailto:care&#64;example.com\">Contact us</a>\n    </p>\n  </div>\n</footer>\n", styles: [".strip { margin-top: var(--s-16); background: var(--c-surface-sunk);\n         border-top: 1px solid var(--c-border); }\n.inner { max-width: var(--container); margin-inline: auto;\n         padding: var(--s-6) var(--s-5);\n         display: grid; gap: var(--s-4); justify-items: center; text-align: center; }\n@media (min-width: 900px) {\n  .inner { grid-template-columns: 1fr auto; justify-items: start; text-align: start;\n           align-items: center; gap: var(--s-3) var(--s-8); }\n  .help { grid-column: 2; grid-row: 1 / span 2; justify-self: end; }\n}\n\n.marks { display: flex; flex-wrap: wrap; gap: var(--s-2); list-style: none;\n         margin: 0; padding: 0; justify-content: center; }\n@media (min-width: 900px) { .marks { justify-content: flex-start; } }\n\n.marks li { font-size: 10px; text-transform: uppercase; letter-spacing: var(--track-wide);\n            color: var(--c-ink-soft); background: var(--c-surface);\n            border: 1px solid var(--c-border); border-radius: var(--radius);\n            padding: var(--s-2) var(--s-3); }\n\n.assurance { font-size: var(--t-xs); color: var(--c-ink-muted); margin: 0; }\n.help { font-size: var(--t-sm); color: var(--c-ink-soft); margin: 0; }\n.help a { color: var(--c-accent); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(TrustFooterComponent, { className: "TrustFooterComponent", filePath: "src/app/shared/trust-footer/trust-footer.ts", lineNumber: 18 }); })();
