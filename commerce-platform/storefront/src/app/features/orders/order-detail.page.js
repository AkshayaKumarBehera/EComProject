import { Component, ChangeDetectionStrategy, inject, input, signal, effect } from '@angular/core';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { formatMoney } from '../../core/money';
import { OrdersApi } from './orders.api';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.sku;
const _forTrack1 = ($index, $item) => $item.id;
function OrderDetailPageComponent_Conditional_2_For_24_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "img", 24);
} if (rf & 2) {
    const line_r1 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵproperty("src", ctx, i0.ɵɵsanitizeUrl)("alt", line_r1.productName);
} }
function OrderDetailPageComponent_Conditional_2_For_24_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "span", 25);
} }
function OrderDetailPageComponent_Conditional_2_For_24_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 29);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const line_r1 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("\u2212", ctx_r1.money(line_r1.discountAmount), " discount");
} }
function OrderDetailPageComponent_Conditional_2_For_24_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li", 14);
    i0.ɵɵconditionalCreate(1, OrderDetailPageComponent_Conditional_2_For_24_Conditional_1_Template, 1, 2, "img", 24)(2, OrderDetailPageComponent_Conditional_2_For_24_Conditional_2_Template, 1, 0, "span", 25);
    i0.ɵɵelementStart(3, "div", 26)(4, "p", 17);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(6, "p", 27);
    i0.ɵɵtext(7);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(8, "p", 28);
    i0.ɵɵtext(9);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(10, OrderDetailPageComponent_Conditional_2_For_24_Conditional_10_Template, 2, 1, "p", 29);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(11, "p", 30);
    i0.ɵɵtext(12);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    let tmp_12_0;
    const line_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_12_0 = line_r1.imageUrl) ? 1 : 2, tmp_12_0);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(line_r1.productName);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(line_r1.sku);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate2("Qty ", line_r1.quantity, " \u00D7 ", ctx_r1.money(line_r1.unitPrice));
    i0.ɵɵadvance();
    i0.ɵɵconditional(line_r1.discountAmount > 0 ? 10 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.money(line_r1.lineTotal));
} }
function OrderDetailPageComponent_Conditional_2_Conditional_44_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "dt");
    i0.ɵɵtext(1, "Discount");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "dd", 31);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const o_r3 = i0.ɵɵnextContext();
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("\u2212", ctx_r1.money(o_r3.discountTotal));
} }
function OrderDetailPageComponent_Conditional_2_Conditional_49_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "dt");
    i0.ɵɵtext(1, "Cash on delivery fee");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "dd");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const o_r3 = i0.ɵɵnextContext();
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(ctx_r1.money(o_r3.codSurcharge));
} }
function OrderDetailPageComponent_Conditional_2_Conditional_60_For_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 33);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const c_r4 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Invoice ", c_r4.invoiceNumber);
} }
function OrderDetailPageComponent_Conditional_2_Conditional_60_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 32);
    i0.ɵɵtext(1);
    i0.ɵɵconditionalCreate(2, OrderDetailPageComponent_Conditional_2_Conditional_60_For_2_Conditional_2_Template, 2, 1, "span", 33);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const c_r4 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2(" ", c_r4.code, " \u2014 ", ctx_r1.statusLabel(c_r4.status), " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(c_r4.invoiceNumber ? 2 : -1);
} }
function OrderDetailPageComponent_Conditional_2_Conditional_60_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 23);
    i0.ɵɵrepeaterCreate(1, OrderDetailPageComponent_Conditional_2_Conditional_60_For_2_Template, 3, 3, "p", 32, _forTrack1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const o_r3 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(o_r3.consignments);
} }
function OrderDetailPageComponent_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "nav", 3)(1, "a", 4);
    i0.ɵɵtext(2, "Home");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3, " / ");
    i0.ɵɵelementStart(4, "a", 4);
    i0.ɵɵtext(5, "My Account");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(6, " / ");
    i0.ɵɵelementStart(7, "span", 5);
    i0.ɵɵtext(8);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(9, "header", 6)(10, "div")(11, "p", 7);
    i0.ɵɵtext(12);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(13, "h1");
    i0.ɵɵtext(14);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(15, "p", 8);
    i0.ɵɵtext(16);
    i0.ɵɵelementEnd()()();
    i0.ɵɵelementStart(17, "div", 9)(18, "section", 10)(19, "header", 11)(20, "h2", 12);
    i0.ɵɵtext(21, "Items");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(22, "ul", 13);
    i0.ɵɵrepeaterCreate(23, OrderDetailPageComponent_Conditional_2_For_24_Template, 13, 7, "li", 14, _forTrack0);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(25, "section", 15)(26, "header", 11)(27, "h2", 16);
    i0.ɵɵtext(28, "Delivery address");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(29, "p", 17);
    i0.ɵɵtext(30);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(31, "p");
    i0.ɵɵtext(32);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(33, "p", 18);
    i0.ɵɵtext(34);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(35, "section", 19)(36, "header", 11)(37, "h2", 20);
    i0.ɵɵtext(38, "Order summary");
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(39, "dl")(40, "dt");
    i0.ɵɵtext(41, "Subtotal");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(42, "dd");
    i0.ɵɵtext(43);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(44, OrderDetailPageComponent_Conditional_2_Conditional_44_Template, 4, 1);
    i0.ɵɵelementStart(45, "dt");
    i0.ɵɵtext(46, "Delivery charges");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(47, "dd");
    i0.ɵɵtext(48);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(49, OrderDetailPageComponent_Conditional_2_Conditional_49_Template, 4, 1);
    i0.ɵɵelementStart(50, "dt");
    i0.ɵɵtext(51, "Tax");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(52, "dd");
    i0.ɵɵtext(53);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(54, "dt", 21);
    i0.ɵɵtext(55, "Order total");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(56, "dd", 21);
    i0.ɵɵtext(57);
    i0.ɵɵelementEnd()();
    i0.ɵɵelementStart(58, "p", 22);
    i0.ɵɵtext(59);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(60, OrderDetailPageComponent_Conditional_2_Conditional_60_Template, 3, 0, "div", 23);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const o_r3 = ctx;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵproperty("href", ctx_r1.link(""), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(3);
    i0.ɵɵproperty("href", ctx_r1.link("account"), i0.ɵɵsanitizeUrl);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(o_r3.orderNumber);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate1("Order ", o_r3.orderNumber);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.statusLabel(o_r3.status));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Placed on ", ctx_r1.placedOn(o_r3));
    i0.ɵɵadvance(7);
    i0.ɵɵrepeater(o_r3.lines);
    i0.ɵɵadvance(7);
    i0.ɵɵtextInterpolate(o_r3.shipping.recipientName);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.shippingLines(o_r3));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Mobile - ", o_r3.shipping.phone);
    i0.ɵɵadvance(9);
    i0.ɵɵtextInterpolate(ctx_r1.money(o_r3.subtotal));
    i0.ɵɵadvance();
    i0.ɵɵconditional(o_r3.discountTotal > 0 ? 44 : -1);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(o_r3.deliveryCost === 0 ? "Free" : ctx_r1.money(o_r3.deliveryCost));
    i0.ɵɵadvance();
    i0.ɵɵconditional(o_r3.codSurcharge > 0 ? 49 : -1);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(ctx_r1.money(o_r3.taxTotal));
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate(ctx_r1.money(o_r3.grandTotal));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("Paid via ", ctx_r1.paymentLabel(o_r3.paymentMethod));
    i0.ɵɵadvance();
    i0.ɵɵconditional(o_r3.consignments.length ? 60 : -1);
} }
function OrderDetailPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 1);
    i0.ɵɵtext(1, "We could not find that order.");
    i0.ɵɵelementEnd();
} }
function OrderDetailPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 2);
    i0.ɵɵtext(1, "Loading your order\u2026");
    i0.ɵɵelementEnd();
} }
/**
 * One order, in full — what was bought, what it cost, where it's going.
 *
 * <p>Client-rendered like the rest of the account area: it's per-customer and
 * behind a token, so there's nothing to prerender and nothing a crawler
 * should see.
 */
export class OrderDetailPageComponent {
    /** Bound from the :orderNumber route param via withComponentInputBinding. */
    orderNumber = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "orderNumber" }] : /* istanbul ignore next */ []));
    api = inject(OrdersApi);
    context = inject(StoreContextService);
    order = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "order" }] : /* istanbul ignore next */ []));
    notFound = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "notFound" }] : /* istanbul ignore next */ []));
    constructor() {
        // Not called directly: `orderNumber` is a required input bound from the
        // route, and isn't set yet when the constructor runs. An effect defers
        // the read until Angular has actually assigned it.
        effect(() => { void this.load(this.orderNumber()); });
    }
    async load(orderNumber) {
        try {
            this.order.set(await this.api.byNumber(orderNumber));
        }
        catch {
            this.notFound.set(true);
        }
    }
    link(path) {
        return this.context.path(path);
    }
    money(amount) {
        return formatMoney(amount, this.context.currency(), this.context.locale());
    }
    placedOn(order) {
        return new Intl.DateTimeFormat(this.context.locale(), { day: 'numeric', month: 'long', year: 'numeric' }).format(new Date(order.placedAt));
    }
    shippingLines(order) {
        const a = order.shipping;
        return [a.line1, a.line2, `${a.city}, ${a.state} ${a.postalCode}`]
            .filter(Boolean).join(', ');
    }
    /** Internal state names are never shown to a customer. */
    statusLabel(status) {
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
        return labels[status] ?? 'Processing';
    }
    paymentLabel(method) {
        return method === 'COD' ? 'Cash on delivery' : 'Prepaid';
    }
    static ɵfac = function OrderDetailPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || OrderDetailPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: OrderDetailPageComponent, selectors: [["app-order-detail-page"]], inputs: { orderNumber: [1, "orderNumber"] }, decls: 6, vars: 1, consts: [["id", "main", 1, "container"], [1, "missing"], [1, "loading"], ["aria-label", "Breadcrumb", 1, "crumbs"], [3, "href"], ["aria-current", "page"], [1, "head"], [1, "eyebrow"], [1, "placed"], [1, "layout"], ["aria-labelledby", "items-h", 1, "block", "items"], [1, "block-head"], ["id", "items-h"], [1, "lines"], [1, "line"], ["aria-labelledby", "address-h", 1, "block", "address"], ["id", "address-h"], [1, "name"], [1, "phone"], ["aria-labelledby", "summary-h", 1, "block", "summary"], ["id", "summary-h"], [1, "grand"], [1, "payment"], [1, "consignments"], ["width", "72", "height", "96", "loading", "lazy", "decoding", "async", 3, "src", "alt"], ["aria-hidden", "true", 1, "ph"], [1, "detail"], [1, "sku"], [1, "qty"], [1, "discount"], [1, "total"], [1, "save"], [1, "consignment"], [1, "invoice"]], template: function OrderDetailPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 0);
            i0.ɵɵconditionalCreate(2, OrderDetailPageComponent_Conditional_2_Template, 61, 17)(3, OrderDetailPageComponent_Conditional_3_Template, 2, 0, "p", 1)(4, OrderDetailPageComponent_Conditional_4_Template, 2, 0, "p", 2);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(5, "app-site-footer");
        } if (rf & 2) {
            let tmp_0_0;
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_0_0 = ctx.order()) ? 2 : ctx.notFound() ? 3 : 4, tmp_0_0);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.crumbs[_ngcontent-%COMP%] { padding-block: var(--%NS%s-5) var(--%NS%s-4); font-size: var(--%NS%t-xs);\n          color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n.crumbs[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.crumbs[_ngcontent-%COMP%]   [aria-current][_ngcontent-%COMP%] { color: var(--%NS%c-ink); }\n\n.head[_ngcontent-%COMP%] { padding-block: 0 var(--%NS%s-6); }\n.eyebrow[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n           letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted); margin: 0; }\n.head[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl);\n           font-weight: var(--%NS%w-regular); margin: var(--%NS%s-1) 0 0; }\n.placed[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin: var(--%NS%s-1) 0 0; }\n\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5); grid-template-columns: 1fr; padding-bottom: var(--%NS%s-10); }\n@media (min-width: 900px) {\n  .layout[_ngcontent-%COMP%] { grid-template-columns: 2fr 1fr; }\n  .items[_ngcontent-%COMP%] { grid-column: 1; grid-row: 1 / 3; }\n}\n\n.block[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border); padding: var(--%NS%s-6); }\n.block-head[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-5); }\n.block-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n                 font-weight: var(--%NS%w-regular); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------------[_ngcontent-%COMP%]   items\n.lines[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--%NS%s-5); }\n.line[_ngcontent-%COMP%] { display: grid; grid-template-columns: 72px 1fr auto; gap: var(--%NS%s-4); align-items: start; }\n.line[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { width: 72px; height: 96px; object-fit: cover; border-radius: var(--%NS%radius); }\n.ph[_ngcontent-%COMP%] { width: 72px; height: 96px; background: var(--%NS%c-surface-deep); border-radius: var(--%NS%radius); }\n\n.name[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold); margin: 0; }\n.sku[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin: 2px 0 0; }\n.qty[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); margin: var(--%NS%s-1) 0 0; }\n.discount[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-discount); margin: 2px 0 0; }\n.total[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold);\n         font-variant-numeric: tabular-nums; margin: 0; }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   address\n.address[_ngcontent-%COMP%]   .name[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-1); }\n.address[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin: 0 0 var(--%NS%s-1); }\n.address[_ngcontent-%COMP%]   .phone[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   -----------------------------------------------------------------[_ngcontent-%COMP%]   summary\ndl[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr auto; gap: var(--%NS%s-2) var(--%NS%s-4);\n     font-size: var(--%NS%t-sm); margin: 0; }\ndd[_ngcontent-%COMP%] { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\n.save[_ngcontent-%COMP%] { color: var(--%NS%c-discount); }\n.grand[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold);\n         padding-top: var(--%NS%s-3); border-top: 1px solid var(--%NS%c-border); }\n\n.payment[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin: var(--%NS%s-4) 0 0; }\n\n.consignments[_ngcontent-%COMP%] { margin-top: var(--%NS%s-4); padding-top: var(--%NS%s-4); border-top: 1px solid var(--%NS%c-border);\n                display: grid; gap: var(--%NS%s-2); }\n.consignment[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); margin: 0; }\n.invoice[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); margin-inline-start: var(--%NS%s-2); }\n\n.missing[_ngcontent-%COMP%], .loading[_ngcontent-%COMP%] { padding-block: var(--%NS%s-16); text-align: center; color: var(--%NS%c-ink-muted); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(OrderDetailPageComponent, [{
        type: Component,
        args: [{ selector: 'app-order-detail-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  @if (order(); as o) {\n    <nav class=\"crumbs\" aria-label=\"Breadcrumb\">\n      <a [href]=\"link('')\">Home</a> /\n      <a [href]=\"link('account')\">My Account</a> /\n      <span aria-current=\"page\">{{ o.orderNumber }}</span>\n    </nav>\n\n    <header class=\"head\">\n      <div>\n        <p class=\"eyebrow\">Order {{ o.orderNumber }}</p>\n        <h1>{{ statusLabel(o.status) }}</h1>\n        <p class=\"placed\">Placed on {{ placedOn(o) }}</p>\n      </div>\n    </header>\n\n    <div class=\"layout\">\n      <section class=\"block items\" aria-labelledby=\"items-h\">\n        <header class=\"block-head\"><h2 id=\"items-h\">Items</h2></header>\n\n        <ul class=\"lines\">\n          @for (line of o.lines; track line.sku) {\n            <li class=\"line\">\n              @if (line.imageUrl; as image) {\n                <img [src]=\"image\" [alt]=\"line.productName\" width=\"72\" height=\"96\"\n                     loading=\"lazy\" decoding=\"async\">\n              } @else {\n                <span class=\"ph\" aria-hidden=\"true\"></span>\n              }\n              <div class=\"detail\">\n                <p class=\"name\">{{ line.productName }}</p>\n                <p class=\"sku\">{{ line.sku }}</p>\n                <p class=\"qty\">Qty {{ line.quantity }} &times; {{ money(line.unitPrice) }}</p>\n                @if (line.discountAmount > 0) {\n                  <p class=\"discount\">\u2212{{ money(line.discountAmount) }} discount</p>\n                }\n              </div>\n              <p class=\"total\">{{ money(line.lineTotal) }}</p>\n            </li>\n          }\n        </ul>\n      </section>\n\n      <section class=\"block address\" aria-labelledby=\"address-h\">\n        <header class=\"block-head\"><h2 id=\"address-h\">Delivery address</h2></header>\n        <p class=\"name\">{{ o.shipping.recipientName }}</p>\n        <p>{{ shippingLines(o) }}</p>\n        <p class=\"phone\">Mobile - {{ o.shipping.phone }}</p>\n      </section>\n\n      <section class=\"block summary\" aria-labelledby=\"summary-h\">\n        <header class=\"block-head\"><h2 id=\"summary-h\">Order summary</h2></header>\n\n        <dl>\n          <dt>Subtotal</dt>\n          <dd>{{ money(o.subtotal) }}</dd>\n\n          @if (o.discountTotal > 0) {\n            <dt>Discount</dt>\n            <dd class=\"save\">\u2212{{ money(o.discountTotal) }}</dd>\n          }\n\n          <dt>Delivery charges</dt>\n          <dd>{{ o.deliveryCost === 0 ? 'Free' : money(o.deliveryCost) }}</dd>\n\n          @if (o.codSurcharge > 0) {\n            <dt>Cash on delivery fee</dt>\n            <dd>{{ money(o.codSurcharge) }}</dd>\n          }\n\n          <dt>Tax</dt>\n          <dd>{{ money(o.taxTotal) }}</dd>\n\n          <dt class=\"grand\">Order total</dt>\n          <dd class=\"grand\">{{ money(o.grandTotal) }}</dd>\n        </dl>\n\n        <p class=\"payment\">Paid via {{ paymentLabel(o.paymentMethod) }}</p>\n\n        @if (o.consignments.length) {\n          <div class=\"consignments\">\n            @for (c of o.consignments; track c.id) {\n              <p class=\"consignment\">\n                {{ c.code }} \u2014 {{ statusLabel(c.status) }}\n                @if (c.invoiceNumber) { <span class=\"invoice\">Invoice {{ c.invoiceNumber }}</span> }\n              </p>\n            }\n          </div>\n        }\n      </section>\n    </div>\n  } @else if (notFound()) {\n    <p class=\"missing\">We could not find that order.</p>\n  } @else {\n    <p class=\"loading\">Loading your order\u2026</p>\n  }\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.crumbs { padding-block: var(--s-5) var(--s-4); font-size: var(--t-xs);\n          color: var(--c-ink-muted); }\n.crumbs a { color: var(--c-ink-muted); }\n.crumbs a:hover { color: var(--c-accent); }\n.crumbs [aria-current] { color: var(--c-ink); }\n\n.head { padding-block: 0 var(--s-6); }\n.eyebrow { font-size: var(--t-xs); text-transform: uppercase;\n           letter-spacing: var(--track-wide); color: var(--c-ink-muted); margin: 0; }\n.head h1 { font-family: var(--f-display); font-size: var(--t-2xl);\n           font-weight: var(--w-regular); margin: var(--s-1) 0 0; }\n.placed { font-size: var(--t-sm); color: var(--c-ink-soft); margin: var(--s-1) 0 0; }\n\n.layout { display: grid; gap: var(--s-5); grid-template-columns: 1fr; padding-bottom: var(--s-10); }\n@media (min-width: 900px) {\n  .layout { grid-template-columns: 2fr 1fr; }\n  .items { grid-column: 1; grid-row: 1 / 3; }\n}\n\n.block { background: var(--c-surface); border: 1px solid var(--c-border); padding: var(--s-6); }\n.block-head { margin-bottom: var(--s-5); }\n.block-head h2 { font-family: var(--f-display); font-size: var(--t-lg);\n                 font-weight: var(--w-regular); }\n\n// ------------------------------------------------------------------- items\n.lines { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-5); }\n.line { display: grid; grid-template-columns: 72px 1fr auto; gap: var(--s-4); align-items: start; }\n.line img { width: 72px; height: 96px; object-fit: cover; border-radius: var(--radius); }\n.ph { width: 72px; height: 96px; background: var(--c-surface-deep); border-radius: var(--radius); }\n\n.name { font-size: var(--t-sm); font-weight: var(--w-semibold); margin: 0; }\n.sku { font-size: var(--t-xs); color: var(--c-ink-muted); margin: 2px 0 0; }\n.qty { font-size: var(--t-xs); color: var(--c-ink-soft); margin: var(--s-1) 0 0; }\n.discount { font-size: var(--t-xs); color: var(--c-discount); margin: 2px 0 0; }\n.total { font-size: var(--t-sm); font-weight: var(--w-semibold);\n         font-variant-numeric: tabular-nums; margin: 0; }\n\n// ----------------------------------------------------------------- address\n.address .name { margin-bottom: var(--s-1); }\n.address p { font-size: var(--t-sm); color: var(--c-ink-soft); margin: 0 0 var(--s-1); }\n.address .phone { color: var(--c-ink-muted); }\n\n// ----------------------------------------------------------------- summary\ndl { display: grid; grid-template-columns: 1fr auto; gap: var(--s-2) var(--s-4);\n     font-size: var(--t-sm); margin: 0; }\ndd { margin: 0; text-align: end; font-variant-numeric: tabular-nums; }\n.save { color: var(--c-discount); }\n.grand { font-size: var(--t-base); font-weight: var(--w-semibold);\n         padding-top: var(--s-3); border-top: 1px solid var(--c-border); }\n\n.payment { font-size: var(--t-xs); color: var(--c-ink-muted); margin: var(--s-4) 0 0; }\n\n.consignments { margin-top: var(--s-4); padding-top: var(--s-4); border-top: 1px solid var(--c-border);\n                display: grid; gap: var(--s-2); }\n.consignment { font-size: var(--t-xs); color: var(--c-ink-soft); margin: 0; }\n.invoice { color: var(--c-ink-muted); margin-inline-start: var(--s-2); }\n\n.missing, .loading { padding-block: var(--s-16); text-align: center; color: var(--c-ink-muted); }\n"] }]
    }], () => [], { orderNumber: [{ type: i0.Input, args: [{ isSignal: true, alias: "orderNumber", required: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(OrderDetailPageComponent, { className: "OrderDetailPageComponent", filePath: "src/app/features/orders/order-detail.page.ts", lineNumber: 22 }); })();
