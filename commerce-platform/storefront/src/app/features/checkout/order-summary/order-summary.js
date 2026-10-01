import { Component, ChangeDetectionStrategy, inject, computed } from '@angular/core';
import { StoreContextService } from '../../../core/store-context';
import { formatMoney } from '../../../core/money';
import { CartStore } from '../../cart/cart.store';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.entryId;
function OrderSummaryComponent_For_6_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElement(0, "img", 7);
} if (rf & 2) {
    const line_r1 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵdomProperty("src", ctx, i0.ɵɵsanitizeUrl)("alt", ctx_r1.displayName(line_r1));
} }
function OrderSummaryComponent_For_6_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElement(0, "span", 8);
} }
function OrderSummaryComponent_For_6_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "em", 10);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Arrives by ", ctx_r1.arrivesOn(ctx.estimatedDelivery));
} }
function OrderSummaryComponent_For_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li");
    i0.ɵɵconditionalCreate(1, OrderSummaryComponent_For_6_Conditional_1_Template, 1, 2, "img", 7)(2, OrderSummaryComponent_For_6_Conditional_2_Template, 1, 0, "span", 8);
    i0.ɵɵdomElementStart(3, "span", 9);
    i0.ɵɵtext(4);
    i0.ɵɵconditionalCreate(5, OrderSummaryComponent_For_6_Conditional_5_Template, 2, 1, "em", 10);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(6, "span", 11);
    i0.ɵɵtext(7);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    let tmp_10_0;
    let tmp_12_0;
    const line_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_10_0 = line_r1.imageUrl) ? 1 : 2, tmp_10_0);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1(" ", ctx_r1.displayName(line_r1), " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_12_0 = ctx_r1.delivery()) ? 5 : -1, tmp_12_0);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Qty ", line_r1.quantity);
} }
function OrderSummaryComponent_Conditional_17_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "dt");
    i0.ɵɵtext(1, "Discount");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "dd", 12);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("\u2212", ctx_r1.money(ctx_r1.cart.cart().discountTotal));
} }
function OrderSummaryComponent_Conditional_21_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "s");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "span", 13);
    i0.ɵɵtext(3, "FREE");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r1.money(ctx));
} }
function OrderSummaryComponent_Conditional_22_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵtextInterpolate1(" ", (ctx_r1.cart.cart()?.deliveryCost ?? 0) === 0 ? "Free" : ctx_r1.money(ctx_r1.cart.cart().deliveryCost), " ");
} }
function OrderSummaryComponent_Conditional_23_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "dt");
    i0.ɵɵtext(1, "Cash on delivery");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "dd");
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(ctx_r1.money(ctx_r1.cart.cart().codSurcharge));
} }
/**
 * The right-hand rail: what is in the bag, when it arrives, and what is owed.
 *
 * <p>Present on both checkout steps and unchanged between them, because the
 * amount must not appear to shift as the customer moves through the funnel.
 * Every figure is read from the server's cart — nothing here adds anything up.
 */
export class OrderSummaryComponent {
    cart = inject(CartStore);
    context = inject(StoreContextService);
    lines = this.cart.lines;
    /** The chosen mode's quote, which is what carries the arrival date. */
    delivery = computed(() => {
        const code = this.cart.cart()?.deliveryModeCode;
        const options = this.cart.deliveryOptions();
        return options.find(o => o.code === code) ?? options[0] ?? null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "delivery" }] : /* istanbul ignore next */ []));
    /**
     * The "was" price, shown struck through only when it is genuinely a saving.
     * When delivery is charged, or when the mode is free for every order anyway,
     * there is nothing to strike and claiming otherwise would be an invented
     * discount.
     */
    deliveryWas = computed(() => {
        const quote = this.delivery();
        return quote && quote.free && quote.baseCost > 0 ? quote.baseCost : null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "deliveryWas" }] : /* istanbul ignore next */ []));
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    arrivesOn(iso) {
        return new Date(iso + 'T00:00:00').toLocaleDateString(this.context.locale(), { day: 'numeric', month: 'short' });
    }
    /**
     * The name the server resolved for this line, or — for the rare variant the
     * catalogue can no longer find — a readable fallback built from the SKU
     * rather than a blank heading.
     */
    displayName(line) {
        return line.name
            ?? line.sku.replace(/-/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
    }
    static ɵfac = function OrderSummaryComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || OrderSummaryComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: OrderSummaryComponent, selectors: [["app-order-summary"]], decls: 30, vars: 7, consts: [["aria-labelledby", "summary-h", 1, "rail"], [1, "block"], ["id", "summary-h"], [1, "items"], [1, "count"], [1, "grand"], [1, "tax"], ["width", "44", "height", "59", "loading", "lazy", "decoding", "async", 1, "thumb", 3, "src", "alt"], ["aria-hidden", "true", 1, "thumb"], [1, "name"], [1, "eta"], [1, "qty"], [1, "save"], [1, "free"]], template: function OrderSummaryComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "aside", 0)(1, "section", 1)(2, "h2", 2);
            i0.ɵɵtext(3, "Bag details");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(4, "ul", 3);
            i0.ɵɵrepeaterCreate(5, OrderSummaryComponent_For_6_Template, 8, 4, "li", null, _forTrack0);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(7, "section", 1)(8, "h2");
            i0.ɵɵtext(9, "Order summary ");
            i0.ɵɵdomElementStart(10, "span", 4);
            i0.ɵɵtext(11);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(12, "dl")(13, "dt");
            i0.ɵɵtext(14, "Total MRP");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(15, "dd");
            i0.ɵɵtext(16);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(17, OrderSummaryComponent_Conditional_17_Template, 4, 1);
            i0.ɵɵdomElementStart(18, "dt");
            i0.ɵɵtext(19, "Delivery charges");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(20, "dd");
            i0.ɵɵconditionalCreate(21, OrderSummaryComponent_Conditional_21_Template, 4, 1)(22, OrderSummaryComponent_Conditional_22_Template, 1, 1);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(23, OrderSummaryComponent_Conditional_23_Template, 4, 1);
            i0.ɵɵdomElementStart(24, "dt", 5);
            i0.ɵɵtext(25, "Amount payable");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(26, "dd", 5);
            i0.ɵɵtext(27);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(28, "p", 6);
            i0.ɵɵtext(29);
            i0.ɵɵdomElementEnd()()();
        } if (rf & 2) {
            let tmp_4_0;
            i0.ɵɵadvance(5);
            i0.ɵɵrepeater(ctx.lines());
            i0.ɵɵadvance(6);
            i0.ɵɵtextInterpolate1("(", ctx.cart.itemCount(), " items)");
            i0.ɵɵadvance(5);
            i0.ɵɵtextInterpolate(ctx.money(ctx.cart.cart()?.subtotal ?? 0));
            i0.ɵɵadvance();
            i0.ɵɵconditional((ctx.cart.cart()?.discountTotal ?? 0) > 0 ? 17 : -1);
            i0.ɵɵadvance(4);
            i0.ɵɵconditional((tmp_4_0 = ctx.deliveryWas()) ? 21 : 22, tmp_4_0);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((ctx.cart.cart()?.codSurcharge ?? 0) > 0 ? 23 : -1);
            i0.ɵɵadvance(4);
            i0.ɵɵtextInterpolate(ctx.money(ctx.cart.cart()?.grandTotal ?? 0));
            i0.ɵɵadvance(2);
            i0.ɵɵtextInterpolate1("Inclusive of ", ctx.money(ctx.cart.cart()?.taxTotal ?? 0), " GST");
        } }, styles: [".rail[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-4); align-content: start; }\n\n.block[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n         padding: var(--%NS%s-5); }\n.block[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n            letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n            font-weight: var(--%NS%w-semibold); padding-bottom: var(--%NS%s-3);\n            border-bottom: 1px solid var(--%NS%c-border); margin-bottom: var(--%NS%s-4); }\n.count[_ngcontent-%COMP%] { font-weight: var(--%NS%w-regular); text-transform: none; letter-spacing: 0; }\n\n.items[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--%NS%s-4); }\n.items[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { display: grid; grid-template-columns: 44px 1fr auto; gap: var(--%NS%s-3);\n            align-items: start; font-size: var(--%NS%t-sm); }\n.thumb[_ngcontent-%COMP%] { aspect-ratio: 3 / 4; width: 44px; height: auto; object-fit: cover;\n         background: var(--%NS%c-surface-deep); border-radius: var(--%NS%radius); }\n.name[_ngcontent-%COMP%] { display: grid; gap: 2px; }\n.eta[_ngcontent-%COMP%] { font-style: italic; font-size: var(--%NS%t-xs); color: var(--%NS%c-accent); }\n.qty[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); font-size: var(--%NS%t-xs); white-space: nowrap; }\n\ndl[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr auto; gap: var(--%NS%s-3) var(--%NS%s-4);\n     font-size: var(--%NS%t-sm); margin: 0; }\ndd[_ngcontent-%COMP%] { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\ns[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); margin-inline-end: var(--%NS%s-2); }\n.free[_ngcontent-%COMP%] { color: var(--%NS%c-success); font-weight: var(--%NS%w-semibold); }\n.save[_ngcontent-%COMP%] { color: var(--%NS%c-discount); }\n.grand[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold);\n         padding-top: var(--%NS%s-3); border-top: 1px solid var(--%NS%c-border); }\n.tax[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-3); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(OrderSummaryComponent, [{
        type: Component,
        args: [{ selector: 'app-order-summary', changeDetection: ChangeDetectionStrategy.OnPush, template: "<aside class=\"rail\" aria-labelledby=\"summary-h\">\n  <section class=\"block\">\n    <h2 id=\"summary-h\">Bag details</h2>\n\n    <ul class=\"items\">\n      @for (line of lines(); track line.entryId) {\n        <li>\n          @if (line.imageUrl; as image) {\n            <img class=\"thumb\" [src]=\"image\" [alt]=\"displayName(line)\"\n                 width=\"44\" height=\"59\" loading=\"lazy\" decoding=\"async\">\n          } @else {\n            <span class=\"thumb\" aria-hidden=\"true\"></span>\n          }\n          <span class=\"name\">\n            {{ displayName(line) }}\n            @if (delivery(); as quote) {\n              <em class=\"eta\">Arrives by {{ arrivesOn(quote.estimatedDelivery) }}</em>\n            }\n          </span>\n          <span class=\"qty\">Qty {{ line.quantity }}</span>\n        </li>\n      }\n    </ul>\n  </section>\n\n  <section class=\"block\">\n    <h2>Order summary <span class=\"count\">({{ cart.itemCount() }} items)</span></h2>\n\n    <dl>\n      <dt>Total MRP</dt>\n      <dd>{{ money(cart.cart()?.subtotal ?? 0) }}</dd>\n\n      @if ((cart.cart()?.discountTotal ?? 0) > 0) {\n        <dt>Discount</dt>\n        <dd class=\"save\">\u2212{{ money(cart.cart()!.discountTotal) }}</dd>\n      }\n\n      <dt>Delivery charges</dt>\n      <dd>\n        @if (deliveryWas(); as was) {\n          <s>{{ money(was) }}</s> <span class=\"free\">FREE</span>\n        } @else {\n          {{ (cart.cart()?.deliveryCost ?? 0) === 0\n             ? 'Free' : money(cart.cart()!.deliveryCost) }}\n        }\n      </dd>\n\n      @if ((cart.cart()?.codSurcharge ?? 0) > 0) {\n        <dt>Cash on delivery</dt>\n        <dd>{{ money(cart.cart()!.codSurcharge) }}</dd>\n      }\n\n      <dt class=\"grand\">Amount payable</dt>\n      <dd class=\"grand\">{{ money(cart.cart()?.grandTotal ?? 0) }}</dd>\n    </dl>\n\n    <!-- Prices are GST-inclusive, so this is the amount charged, not a\n         preview of it. Saying so here removes the \"+ taxes at checkout\"\n         question entirely. -->\n    <p class=\"tax\">Inclusive of {{ money(cart.cart()?.taxTotal ?? 0) }} GST</p>\n  </section>\n</aside>\n", styles: [".rail { display: grid; gap: var(--s-4); align-content: start; }\n\n.block { background: var(--c-surface); border: 1px solid var(--c-border);\n         padding: var(--s-5); }\n.block h2 { font-size: var(--t-xs); text-transform: uppercase;\n            letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n            font-weight: var(--w-semibold); padding-bottom: var(--s-3);\n            border-bottom: 1px solid var(--c-border); margin-bottom: var(--s-4); }\n.count { font-weight: var(--w-regular); text-transform: none; letter-spacing: 0; }\n\n.items { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-4); }\n.items li { display: grid; grid-template-columns: 44px 1fr auto; gap: var(--s-3);\n            align-items: start; font-size: var(--t-sm); }\n.thumb { aspect-ratio: 3 / 4; width: 44px; height: auto; object-fit: cover;\n         background: var(--c-surface-deep); border-radius: var(--radius); }\n.name { display: grid; gap: 2px; }\n.eta { font-style: italic; font-size: var(--t-xs); color: var(--c-accent); }\n.qty { color: var(--c-ink-muted); font-size: var(--t-xs); white-space: nowrap; }\n\ndl { display: grid; grid-template-columns: 1fr auto; gap: var(--s-3) var(--s-4);\n     font-size: var(--t-sm); margin: 0; }\ndd { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\ns { color: var(--c-ink-muted); margin-inline-end: var(--s-2); }\n.free { color: var(--c-success); font-weight: var(--w-semibold); }\n.save { color: var(--c-discount); }\n.grand { font-size: var(--t-base); font-weight: var(--w-semibold);\n         padding-top: var(--s-3); border-top: 1px solid var(--c-border); }\n.tax { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-3); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(OrderSummaryComponent, { className: "OrderSummaryComponent", filePath: "src/app/features/checkout/order-summary/order-summary.ts", lineNumber: 20 }); })();
