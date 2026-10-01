import { Component, ChangeDetectionStrategy, inject, input, signal } from '@angular/core';
import { StoreContextService } from '../../../core/store-context';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.code;
function MegaMenuComponent_For_3_Conditional_3_For_3_Conditional_4_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li")(1, "a", 8);
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const leaf_r4 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(5);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("href", ctx_r2.href(leaf_r4), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(leaf_r4.name);
} }
function MegaMenuComponent_For_3_Conditional_3_For_3_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "ul");
    i0.ɵɵrepeaterCreate(1, MegaMenuComponent_For_3_Conditional_3_For_3_Conditional_4_For_2_Template, 3, 2, "li", null, _forTrack0);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const group_r5 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵrepeater(group_r5.children);
} }
function MegaMenuComponent_For_3_Conditional_3_For_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "section", 7)(1, "h3")(2, "a", 8);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵconditionalCreate(4, MegaMenuComponent_For_3_Conditional_3_For_3_Conditional_4_Template, 3, 0, "ul");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const group_r5 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(2);
    i0.ɵɵdomProperty("href", ctx_r2.href(group_r5), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(group_r5.name);
    i0.ɵɵadvance();
    i0.ɵɵconditional(group_r5.children.length ? 4 : -1);
} }
function MegaMenuComponent_For_3_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "div", 5)(1, "div", 6);
    i0.ɵɵrepeaterCreate(2, MegaMenuComponent_For_3_Conditional_3_For_3_Template, 5, 3, "section", 7, _forTrack0);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const department_r2 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(department_r2.children);
} }
function MegaMenuComponent_For_3_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "div", 3);
    i0.ɵɵdomListener("mouseenter", function MegaMenuComponent_For_3_Template_div_mouseenter_0_listener() { const department_r2 = i0.ɵɵrestoreView(_r1).$implicit; const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.open.set(department_r2.code)); })("mouseleave", function MegaMenuComponent_For_3_Template_div_mouseleave_0_listener() { i0.ɵɵrestoreView(_r1); const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.open.set(null)); });
    i0.ɵɵdomElementStart(1, "a", 4);
    i0.ɵɵdomListener("focus", function MegaMenuComponent_For_3_Template_a_focus_1_listener() { const department_r2 = i0.ɵɵrestoreView(_r1).$implicit; const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.open.set(department_r2.code)); })("click", function MegaMenuComponent_For_3_Template_a_click_1_listener($event) { const department_r2 = i0.ɵɵrestoreView(_r1).$implicit; const ctx_r2 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r2.toggle($event, department_r2)); });
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(3, MegaMenuComponent_For_3_Conditional_3_Template, 4, 0, "div", 5);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const department_r2 = ctx.$implicit;
    const ctx_r2 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵclassProp("sale", department_r2.code === "sale");
    i0.ɵɵdomProperty("href", ctx_r2.href(department_r2), i0.ɵɵsanitizeUrl);
    i0.ɵɵattribute("aria-expanded", department_r2.children.length ? ctx_r2.open() === department_r2.code : null);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(department_r2.name);
    i0.ɵɵadvance();
    i0.ɵɵconditional(department_r2.children.length && ctx_r2.open() === department_r2.code ? 3 : -1);
} }
/**
 * The main navigation with its drop-down panels.
 *
 * <p>Every department and every column heading is a real link, not just a hover
 * target. A customer who wants "Women" wholesale must be able to click it, and a
 * menu whose top level only opens a panel is a well-known way to strand people —
 * and to hide half the taxonomy from search.
 *
 * <p>Opens on hover for pointers and on click for everything else, because a
 * hover-only menu is unreachable by keyboard and unusable on a touchscreen.
 */
export class MegaMenuComponent {
    tree = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "tree" }] : /* istanbul ignore next */ []));
    context = inject(StoreContextService);
    open = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "open" }] : /* istanbul ignore next */ []));
    /**
     * Built through the store context rather than from a `marketPrefix` input.
     *
     * <p>The input defaulted to the literal `'in'`, so a deployment that is not
     * India rendered a whole navigation tree pointing at a market it does not
     * have — and passing the prefix down meant this component built links its own
     * way, which is exactly what {@link StoreContextService#path} exists to stop.
     */
    href(node) {
        return this.context.path('c', node.code);
    }
    /**
     * On a touchscreen the first tap opens the panel instead of navigating; a
     * second tap on the same item follows the link. Pointer users get the panel on
     * hover, so their click always navigates.
     */
    toggle(event, node) {
        if (!node.children.length)
            return;
        const coarsePointer = typeof matchMedia === 'function'
            && matchMedia('(hover: none)').matches;
        if (coarsePointer && this.open() !== node.code) {
            event.preventDefault();
            this.open.set(node.code);
        }
    }
    static ɵfac = function MegaMenuComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || MegaMenuComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: MegaMenuComponent, selectors: [["app-mega-menu"]], inputs: { tree: [1, "tree"] }, decls: 4, vars: 0, consts: [["aria-label", "Main", 1, "mainnav"], [1, "container", "mainnav-inner"], [1, "item"], [1, "item", 3, "mouseenter", "mouseleave"], [1, "top", 3, "focus", "click", "href"], [1, "panel"], [1, "container", "panel-inner"], [1, "group"], [3, "href"]], template: function MegaMenuComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "nav", 0)(1, "div", 1);
            i0.ɵɵrepeaterCreate(2, MegaMenuComponent_For_3_Template, 4, 6, "div", 2, _forTrack0);
            i0.ɵɵdomElementEnd()();
        } if (rf & 2) {
            i0.ɵɵadvance(2);
            i0.ɵɵrepeater(ctx.tree());
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.mainnav[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border-block: 1px solid var(--%NS%c-border);\n           position: sticky; top: 0; z-index: 20; }\n.mainnav-inner[_ngcontent-%COMP%] { display: flex; justify-content: center; gap: var(--%NS%s-8);\n                 overflow-x: auto; scrollbar-width: none; }\n.mainnav-inner[_ngcontent-%COMP%]::-webkit-scrollbar { display: none; }\n\n\n\n\n.item[_ngcontent-%COMP%] { position: static; }\n.top[_ngcontent-%COMP%] { display: block; font-size: var(--%NS%t-xs); padding-block: var(--%NS%s-4);\n       white-space: nowrap; border-bottom: 2px solid transparent; color: var(--%NS%c-ink);\n       text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n       font-weight: var(--%NS%w-medium); }\n.top[_ngcontent-%COMP%]:hover, .top[aria-expanded=\"true\"][_ngcontent-%COMP%] { color: var(--%NS%c-accent);\n                                         border-bottom-color: var(--%NS%c-accent); }\n.sale[_ngcontent-%COMP%] { color: var(--%NS%c-urgent); font-weight: var(--%NS%w-semibold); }\n\n\n\n\n.panel[_ngcontent-%COMP%] { position: absolute; inset-inline: 0; background: var(--%NS%c-surface);\n         border-bottom: 1px solid var(--%NS%c-border); box-shadow: var(--%NS%shadow); }\n.panel-inner[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-8) var(--%NS%s-10);\n               grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));\n               padding-block: var(--%NS%s-8); }\n\n.group[_ngcontent-%COMP%]   h3[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n            letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted);\n            margin-bottom: var(--%NS%s-3); font-weight: var(--%NS%w-semibold); }\n.group[_ngcontent-%COMP%]   h3[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.group[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-2); }\n.group[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); }\n.group[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); text-decoration: underline;\n                    text-underline-offset: 3px; }\n\n@media (max-width: 720px) { .panel[_ngcontent-%COMP%] { display: none; } }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(MegaMenuComponent, [{
        type: Component,
        args: [{ selector: 'app-mega-menu', changeDetection: ChangeDetectionStrategy.OnPush, template: "<nav class=\"mainnav\" aria-label=\"Main\">\n  <div class=\"container mainnav-inner\">\n    @for (department of tree(); track department.code) {\n      <div class=\"item\"\n           (mouseenter)=\"open.set(department.code)\"\n           (mouseleave)=\"open.set(null)\">\n        <a class=\"top\" [href]=\"href(department)\"\n           [class.sale]=\"department.code === 'sale'\"\n           [attr.aria-expanded]=\"department.children.length ? open() === department.code : null\"\n           (focus)=\"open.set(department.code)\"\n           (click)=\"toggle($event, department)\">{{ department.name }}</a>\n\n        @if (department.children.length && open() === department.code) {\n          <div class=\"panel\">\n            <div class=\"container panel-inner\">\n              @for (group of department.children; track group.code) {\n                <section class=\"group\">\n                  <h3><a [href]=\"href(group)\">{{ group.name }}</a></h3>\n                  @if (group.children.length) {\n                    <ul>\n                      @for (leaf of group.children; track leaf.code) {\n                        <li><a [href]=\"href(leaf)\">{{ leaf.name }}</a></li>\n                      }\n                    </ul>\n                  }\n                </section>\n              }\n            </div>\n          </div>\n        }\n      </div>\n    }\n  </div>\n</nav>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.mainnav { background: var(--c-surface); border-block: 1px solid var(--c-border);\n           position: sticky; top: 0; z-index: 20; }\n.mainnav-inner { display: flex; justify-content: center; gap: var(--s-8);\n                 overflow-x: auto; scrollbar-width: none; }\n.mainnav-inner::-webkit-scrollbar { display: none; }\n\n/* Uppercase and tracked out. Departments are signage, not prose: at this size\n   the wider letterforms are what separate a navigation bar from a sentence,\n   and it is the single strongest visual cue that this is a shop's masthead. */\n.item { position: static; }\n.top { display: block; font-size: var(--t-xs); padding-block: var(--s-4);\n       white-space: nowrap; border-bottom: 2px solid transparent; color: var(--c-ink);\n       text-transform: uppercase; letter-spacing: var(--track-wide);\n       font-weight: var(--w-medium); }\n.top:hover, .top[aria-expanded=\"true\"] { color: var(--c-accent);\n                                         border-bottom-color: var(--c-accent); }\n.sale { color: var(--c-urgent); font-weight: var(--w-semibold); }\n\n/* Full-bleed panel anchored to the nav bar rather than the item: a three\n   column taxonomy needs the page width, and per-item positioning pushes the\n   last department's panel off-screen. */\n.panel { position: absolute; inset-inline: 0; background: var(--c-surface);\n         border-bottom: 1px solid var(--c-border); box-shadow: var(--shadow); }\n.panel-inner { display: grid; gap: var(--s-8) var(--s-10);\n               grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));\n               padding-block: var(--s-8); }\n\n.group h3 { font-size: var(--t-xs); text-transform: uppercase;\n            letter-spacing: var(--track-wide); color: var(--c-ink-muted);\n            margin-bottom: var(--s-3); font-weight: var(--w-semibold); }\n.group h3 a:hover { color: var(--c-accent); }\n.group li { margin-bottom: var(--s-2); }\n.group li a { font-size: var(--t-sm); }\n.group li a:hover { color: var(--c-accent); text-decoration: underline;\n                    text-underline-offset: 3px; }\n\n@media (max-width: 720px) { .panel { display: none; } }\n"] }]
    }], null, { tree: [{ type: i0.Input, args: [{ isSignal: true, alias: "tree", required: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(MegaMenuComponent, { className: "MegaMenuComponent", filePath: "src/app/shared/site-header/mega-menu/mega-menu.ts", lineNumber: 22 }); })();
