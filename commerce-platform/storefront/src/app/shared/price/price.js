import { Component, ChangeDetectionStrategy, input, computed, inject } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { formatMoney, discountPercent } from '../../core/money';
import * as i0 from "@angular/core";
function PriceComponent_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 1);
    i0.ɵɵtext(1, "from");
    i0.ɵɵdomElementEnd();
} }
function PriceComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 3);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "span", 4);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", ctx_r0.off(), "% off");
} }
/**
 * The price block: current price, struck MRP, and the saving.
 *
 * <p>Three rules that are specific to this market and easy to get wrong:
 * <ul>
 *   <li>Prices are GST-inclusive, so this is the amount charged — no "+ taxes".</li>
 *   <li>A style whose SKUs differ in price shows "from ₹X"; a single figure would
 *       disagree with the product page and the customer notices at checkout.</li>
 *   <li>The saving is shown as a percentage, which is what Indian shoppers
 *       compare on, rather than as an absolute amount.</li>
 * </ul>
 */
export class PriceComponent {
    range = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "range" }] : /* istanbul ignore next */ []));
    context = inject(StoreContextService);
    now = computed(() => formatMoney(this.range().from, this.range().currency, this.context.locale()), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "now" }] : /* istanbul ignore next */ []));
    was = computed(() => {
        const mrp = this.range().highestMrp;
        return mrp && mrp > this.range().from
            ? formatMoney(mrp, this.range().currency, this.context.locale())
            : null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "was" }] : /* istanbul ignore next */ []));
    off = computed(() => discountPercent(this.range().from, this.range().highestMrp), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "off" }] : /* istanbul ignore next */ []));
    static ɵfac = function PriceComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || PriceComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: PriceComponent, selectors: [["app-price"]], inputs: { range: [1, "range"] }, decls: 5, vars: 3, consts: [[1, "price"], [1, "from"], [1, "now"], [1, "was"], [1, "off"]], template: function PriceComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "p", 0);
            i0.ɵɵconditionalCreate(1, PriceComponent_Conditional_1_Template, 2, 0, "span", 1);
            i0.ɵɵdomElementStart(2, "span", 2);
            i0.ɵɵtext(3);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(4, PriceComponent_Conditional_4_Template, 4, 2);
            i0.ɵɵdomElementEnd();
        } if (rf & 2) {
            let tmp_2_0;
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.range().varies ? 1 : -1);
            i0.ɵɵadvance(2);
            i0.ɵɵtextInterpolate(ctx.now());
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_2_0 = ctx.was()) ? 4 : -1, tmp_2_0);
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.price[_ngcontent-%COMP%] { display: flex; align-items: baseline; flex-wrap: wrap; gap: var(--%NS%s-2); }\n.from[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.now[_ngcontent-%COMP%]  { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold); color: var(--%NS%c-price); }\n.was[_ngcontent-%COMP%]  { font-size: var(--%NS%t-sm); color: var(--%NS%c-price-was); text-decoration: line-through; }\n.off[_ngcontent-%COMP%]  { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium); color: var(--%NS%c-discount); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(PriceComponent, [{
        type: Component,
        args: [{ selector: 'app-price', changeDetection: ChangeDetectionStrategy.OnPush, template: "<p class=\"price\">\n  @if (range().varies) {\n    <span class=\"from\">from</span>\n  }\n  <span class=\"now\">{{ now() }}</span>\n  @if (was(); as wasPrice) {\n    <span class=\"was\">{{ wasPrice }}</span>\n    <span class=\"off\">{{ off() }}% off</span>\n  }\n</p>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.price { display: flex; align-items: baseline; flex-wrap: wrap; gap: var(--s-2); }\n.from { font-size: var(--t-xs); color: var(--c-ink-muted); }\n.now  { font-size: var(--t-base); font-weight: var(--w-semibold); color: var(--c-price); }\n.was  { font-size: var(--t-sm); color: var(--c-price-was); text-decoration: line-through; }\n.off  { font-size: var(--t-sm); font-weight: var(--w-medium); color: var(--c-discount); }\n"] }]
    }], null, { range: [{ type: i0.Input, args: [{ isSignal: true, alias: "range", required: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(PriceComponent, { className: "PriceComponent", filePath: "src/app/shared/price/price.ts", lineNumber: 24 }); })();
