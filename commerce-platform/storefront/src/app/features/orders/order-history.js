import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { OrdersApi } from './orders.api';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.orderNumber;
function OrderHistoryComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 3);
    i0.ɵɵtext(1, "You have not placed an order yet.");
    i0.ɵɵdomElementEnd();
} }
function OrderHistoryComponent_Conditional_5_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li", 5)(1, "a", 6)(2, "p", 7);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "p", 8);
    i0.ɵɵtext(5);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(6, "span", 9);
    i0.ɵɵtext(7);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(8, "p", 10);
    i0.ɵɵtext(9);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const order_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("href", ctx_r1.link(order_r1), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(order_r1.orderNumber);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.placedOn(order_r1));
    i0.ɵɵadvance();
    i0.ɵɵclassProp("done", ctx_r1.isComplete(order_r1));
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx_r1.statusOf(order_r1));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.money(order_r1.grandTotal));
} }
function OrderHistoryComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "ul", 4);
    i0.ɵɵrepeaterCreate(1, OrderHistoryComponent_Conditional_5_For_2_Template, 10, 7, "li", 5, _forTrack0);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.orders());
} }
/**
 * Recent orders.
 *
 * <p>Status is shown as a plain phrase rather than the enum: `IN_FULFILMENT`
 * means nothing to a customer, and a storefront that leaks internal state names
 * is a storefront nobody proofread.
 */
export class OrderHistoryComponent {
    api = inject(OrdersApi);
    context = inject(StoreContextService);
    orders = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "orders" }] : /* istanbul ignore next */ []));
    async load() {
        try {
            this.orders.set(await this.api.history());
        }
        catch {
            this.orders.set([]);
        }
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    link(order) {
        return this.context.path('orders', order.orderNumber);
    }
    placedOn(order) {
        return new Intl.DateTimeFormat(this.context.locale(), { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(order.placedAt));
    }
    isComplete(order) {
        return order.status === 'DELIVERED' || order.status === 'COMPLETED';
    }
    /** Internal state names are never shown to a customer. */
    statusOf(order) {
        const labels = {
            PLACED: 'Placed',
            AWAITING_PAYMENT: 'Awaiting payment',
            PAYMENT_FAILED: 'Payment failed',
            CONFIRMED: 'Confirmed',
            IN_FULFILMENT: 'Being packed',
            PARTIALLY_SHIPPED: 'Partly shipped',
            SHIPPED: 'On its way',
            DELIVERED: 'Delivered',
            COMPLETED: 'Completed',
            CANCELLED: 'Cancelled',
        };
        return labels[order.status] ?? 'Processing';
    }
    static ɵfac = function OrderHistoryComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || OrderHistoryComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: OrderHistoryComponent, selectors: [["app-order-history"]], decls: 6, vars: 1, consts: [["aria-labelledby", "orders-h", 1, "block"], [1, "block-head"], ["id", "orders-h"], [1, "empty"], [1, "rows"], [1, "row"], [1, "meta", 3, "href"], [1, "number"], [1, "date"], [1, "status"], [1, "total"]], template: function OrderHistoryComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "section", 0)(1, "header", 1)(2, "h2", 2);
            i0.ɵɵtext(3, "Orders");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵconditionalCreate(4, OrderHistoryComponent_Conditional_4_Template, 2, 0, "p", 3)(5, OrderHistoryComponent_Conditional_5_Template, 3, 0, "ul", 4);
            i0.ɵɵdomElementEnd();
        } if (rf & 2) {
            i0.ɵɵadvance(4);
            i0.ɵɵconditional(ctx.orders().length === 0 ? 4 : 5);
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.block[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n         padding: var(--%NS%s-6); }\n.block-head[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-5); }\n.block-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-xl);\n                 font-weight: var(--%NS%w-regular); }\n\n.rows[_ngcontent-%COMP%] { display: grid; }\n.row[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr auto auto; gap: var(--%NS%s-4);\n       align-items: center; padding-block: var(--%NS%s-4);\n       border-bottom: 1px solid var(--%NS%c-border); }\n.row[_ngcontent-%COMP%]:last-child { border-bottom: 0; }\n.meta[_ngcontent-%COMP%] { display: block; color: inherit; text-decoration: none; }\n.meta[_ngcontent-%COMP%]:hover   .number[_ngcontent-%COMP%] { color: var(--%NS%c-accent); text-decoration: underline;\n                       text-underline-offset: 3px; }\n.number[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium); }\n.date[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.status[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); border: 1px solid var(--%NS%c-border-strong);\n          padding: 2px var(--%NS%s-2); color: var(--%NS%c-ink-soft); white-space: nowrap; }\n.status.done[_ngcontent-%COMP%] { border-color: var(--%NS%c-success); color: var(--%NS%c-success); }\n\n.total[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold);\n         font-variant-numeric: tabular-nums; }\n.empty[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(OrderHistoryComponent, [{
        type: Component,
        args: [{ selector: 'app-order-history', changeDetection: ChangeDetectionStrategy.OnPush, template: "<section class=\"block\" aria-labelledby=\"orders-h\">\n  <header class=\"block-head\">\n    <h2 id=\"orders-h\">Orders</h2>\n  </header>\n\n  @if (orders().length === 0) {\n    <p class=\"empty\">You have not placed an order yet.</p>\n  } @else {\n    <ul class=\"rows\">\n      @for (order of orders(); track order.orderNumber) {\n        <li class=\"row\">\n          <a class=\"meta\" [href]=\"link(order)\">\n            <p class=\"number\">{{ order.orderNumber }}</p>\n            <p class=\"date\">{{ placedOn(order) }}</p>\n          </a>\n          <span class=\"status\" [class.done]=\"isComplete(order)\">{{ statusOf(order) }}</span>\n          <p class=\"total\">{{ money(order.grandTotal) }}</p>\n        </li>\n      }\n    </ul>\n  }\n</section>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.block { background: var(--c-surface); border: 1px solid var(--c-border);\n         padding: var(--s-6); }\n.block-head { margin-bottom: var(--s-5); }\n.block-head h2 { font-family: var(--f-display); font-size: var(--t-xl);\n                 font-weight: var(--w-regular); }\n\n.rows { display: grid; }\n.row { display: grid; grid-template-columns: 1fr auto auto; gap: var(--s-4);\n       align-items: center; padding-block: var(--s-4);\n       border-bottom: 1px solid var(--c-border); }\n.row:last-child { border-bottom: 0; }\n.meta { display: block; color: inherit; text-decoration: none; }\n.meta:hover .number { color: var(--c-accent); text-decoration: underline;\n                       text-underline-offset: 3px; }\n.number { font-size: var(--t-sm); font-weight: var(--w-medium); }\n.date { font-size: var(--t-xs); color: var(--c-ink-muted); }\n.status { font-size: var(--t-xs); border: 1px solid var(--c-border-strong);\n          padding: 2px var(--s-2); color: var(--c-ink-soft); white-space: nowrap; }\n.status.done { border-color: var(--c-success); color: var(--c-success); }\n/* Totals line up as a column, so tabular figures stop them jittering. */\n.total { font-size: var(--t-sm); font-weight: var(--w-semibold);\n         font-variant-numeric: tabular-nums; }\n.empty { font-size: var(--t-sm); color: var(--c-ink-muted); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(OrderHistoryComponent, { className: "OrderHistoryComponent", filePath: "src/app/features/orders/order-history.ts", lineNumber: 19 }); })();
