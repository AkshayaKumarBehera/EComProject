import { Component, ChangeDetectionStrategy, input, output } from '@angular/core';
import * as i0 from "@angular/core";
/** Prev/next paging, shared by every list — admin or storefront — that returns a page + a total count. */
export class PagerComponent {
    page = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "page" }] : /* istanbul ignore next */ []));
    size = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "size" }] : /* istanbul ignore next */ []));
    totalCount = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "totalCount" }] : /* istanbul ignore next */ []));
    pageChange = output();
    totalPages() {
        return Math.max(1, Math.ceil(this.totalCount() / this.size()));
    }
    static ɵfac = function PagerComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || PagerComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: PagerComponent, selectors: [["app-pager"]], inputs: { page: [1, "page"], size: [1, "size"], totalCount: [1, "totalCount"] }, outputs: { pageChange: "pageChange" }, decls: 7, vars: 5, consts: [[1, "pager"], ["type", "button", 3, "click", "disabled"]], template: function PagerComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "div", 0)(1, "button", 1);
            i0.ɵɵdomListener("click", function PagerComponent_Template_button_click_1_listener() { return ctx.pageChange.emit(ctx.page() - 1); });
            i0.ɵɵtext(2, " \u2190 Prev ");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(3, "span");
            i0.ɵɵtext(4);
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(5, "button", 1);
            i0.ɵɵdomListener("click", function PagerComponent_Template_button_click_5_listener() { return ctx.pageChange.emit(ctx.page() + 1); });
            i0.ɵɵtext(6, " Next \u2192 ");
            i0.ɵɵdomElementEnd()();
        } if (rf & 2) {
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("disabled", ctx.page() === 0);
            i0.ɵɵadvance(3);
            i0.ɵɵtextInterpolate3("Page ", ctx.page() + 1, " of ", ctx.totalPages(), " \u00B7 ", ctx.totalCount(), " total");
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("disabled", ctx.page() + 1 >= ctx.totalPages());
        } }, styles: [".pager[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-4); margin-top: var(--%NS%s-4);\n             font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n    button[_ngcontent-%COMP%] { font: inherit; font-size: var(--%NS%t-xs); padding: var(--%NS%s-1) var(--%NS%s-3);\n             border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n             background: var(--%NS%c-surface); cursor: pointer; }\n    button[_ngcontent-%COMP%]:disabled { opacity: 0.4; cursor: default; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(PagerComponent, [{
        type: Component,
        args: [{ selector: 'app-pager', changeDetection: ChangeDetectionStrategy.OnPush, template: `
    <div class="pager">
      <button type="button" [disabled]="page() === 0" (click)="pageChange.emit(page() - 1)">
        ← Prev
      </button>
      <span>Page {{ page() + 1 }} of {{ totalPages() }} · {{ totalCount() }} total</span>
      <button type="button" [disabled]="page() + 1 >= totalPages()" (click)="pageChange.emit(page() + 1)">
        Next →
      </button>
    </div>
  `, styles: ["\n    .pager { display: flex; align-items: center; gap: var(--s-4); margin-top: var(--s-4);\n             font-size: var(--t-xs); color: var(--c-ink-muted); }\n    button { font: inherit; font-size: var(--t-xs); padding: var(--s-1) var(--s-3);\n             border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n             background: var(--c-surface); cursor: pointer; }\n    button:disabled { opacity: 0.4; cursor: default; }\n  "] }]
    }], null, { page: [{ type: i0.Input, args: [{ isSignal: true, alias: "page", required: true }] }], size: [{ type: i0.Input, args: [{ isSignal: true, alias: "size", required: true }] }], totalCount: [{ type: i0.Input, args: [{ isSignal: true, alias: "totalCount", required: true }] }], pageChange: [{ type: i0.Output, args: ["pageChange"] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(PagerComponent, { className: "PagerComponent", filePath: "src/app/shared/pager/pager.ts", lineNumber: 27 }); })();
