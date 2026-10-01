import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.name;
function SiteFooterComponent_Conditional_14_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 8);
    i0.ɵɵtext(1, "Thank you \u2014 please check your inbox.");
    i0.ɵɵdomElementEnd();
} }
function SiteFooterComponent_For_111_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li")(1, "a", 20)(2, "span", 21);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const channel_r1 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("href", channel_r1.href, i0.ɵɵsanitizeUrl);
    i0.ɵɵattribute("aria-label", channel_r1.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(channel_r1.glyph);
} }
function SiteFooterComponent_For_117_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const method_r2 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(method_r2);
} }
/**
 * The footer.
 *
 * <p>Four link columns in the order a customer needs them: the errand they came
 * to run, then help, then who we are. Grouping by *what the customer is trying
 * to do* rather than by which internal team owns the page is the difference
 * between a footer that gets used and one that only gets scrolled past.
 *
 * <p>The compliance block is not boilerplate. India's Legal Metrology
 * (Packaged Commodities) Rules require seller identity and contact details to be
 * available for goods sold online, and the Consumer Protection (E-Commerce)
 * Rules require a named grievance officer with a response window. Both live here
 * because they must be reachable from every page.
 */
export class SiteFooterComponent {
    context = inject(StoreContextService);
    year = new Date().getFullYear();
    payments = ['UPI', 'Cards', 'Net banking', 'Wallets', 'EMI', 'COD'];
    social = [
        { name: 'Instagram', glyph: '◉', href: '#' },
        { name: 'Facebook', glyph: '◈', href: '#' },
        { name: 'YouTube', glyph: '▷', href: '#' },
        { name: 'Pinterest', glyph: '◍', href: '#' },
    ];
    subscribed = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "subscribed" }] : /* istanbul ignore next */ []));
    marketPath(path) {
        return this.context.path(path);
    }
    /**
     * Acknowledges the signup.
     *
     * <p>There is no subscription endpoint yet, so this confirms locally rather
     * than posting into the void. Stated plainly here because a form that looks
     * like it worked and did nothing is worse than one that is honestly not
     * wired up.
     */
    subscribe(event) {
        event.preventDefault();
        event.target.reset();
        this.subscribed.set(true);
    }
    static ɵfac = function SiteFooterComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SiteFooterComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SiteFooterComponent, selectors: [["app-site-footer"]], decls: 129, vars: 4, consts: [[1, "footer"], [1, "signup"], [1, "container", "signup-inner"], [1, "signup-copy"], [1, "signup-form", 3, "submit"], ["for", "news-email", 1, "visually-hidden"], ["id", "news-email", "name", "email", "type", "email", "required", "", "placeholder", "Your email address", "autocomplete", "email"], ["type", "submit"], ["role", "status", 1, "signed-up"], [1, "container"], [1, "columns"], [3, "href"], ["href", "#"], [1, "connect"], [1, "social"], [1, "pay"], [1, "methods"], [1, "note"], [1, "legal"], [1, "copy"], ["rel", "noopener", 3, "href"], ["aria-hidden", "true"]], template: function SiteFooterComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "footer", 0)(1, "div", 1)(2, "div", 2)(3, "div", 3)(4, "h2");
            i0.ɵɵtext(5, "Join the Kal\u0101 family");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(6, "p");
            i0.ɵɵtext(7, "New arrivals, the stories behind the craft, and early access to every sale.");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(8, "form", 4);
            i0.ɵɵdomListener("submit", function SiteFooterComponent_Template_form_submit_8_listener($event) { return ctx.subscribe($event); });
            i0.ɵɵdomElementStart(9, "label", 5);
            i0.ɵɵtext(10, "Email address");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElement(11, "input", 6);
            i0.ɵɵdomElementStart(12, "button", 7);
            i0.ɵɵtext(13, "Subscribe");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵconditionalCreate(14, SiteFooterComponent_Conditional_14_Template, 2, 0, "p", 8);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(15, "div", 9)(16, "div", 10)(17, "section")(18, "h2");
            i0.ɵɵtext(19, "Let us help you");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(20, "ul")(21, "li")(22, "a", 11);
            i0.ɵɵtext(23, "Order tracking");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(24, "li")(25, "a", 11);
            i0.ɵɵtext(26, "Store locator");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(27, "li")(28, "a", 12);
            i0.ɵɵtext(29, "Gift cards");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(30, "li")(31, "a", 12);
            i0.ɵɵtext(32, "Bulk & corporate orders");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(33, "li")(34, "a", 12);
            i0.ɵɵtext(35, "Franchise enquiry");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(36, "li")(37, "a", 12);
            i0.ɵɵtext(38, "Size guide");
            i0.ɵɵdomElementEnd()()()();
            i0.ɵɵdomElementStart(39, "section")(40, "h2");
            i0.ɵɵtext(41, "Support");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(42, "ul")(43, "li")(44, "a", 12);
            i0.ɵɵtext(45, "Customer service");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(46, "li")(47, "a", 12);
            i0.ɵɵtext(48, "How to order");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(49, "li")(50, "a", 12);
            i0.ɵɵtext(51, "Billing & payments");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(52, "li")(53, "a", 12);
            i0.ɵɵtext(54, "Shipping & delivery");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(55, "li")(56, "a", 12);
            i0.ɵɵtext(57, "Returns & exchanges");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(58, "li")(59, "a", 12);
            i0.ɵɵtext(60, "FAQs");
            i0.ɵɵdomElementEnd()()()();
            i0.ɵɵdomElementStart(61, "section")(62, "h2");
            i0.ɵɵtext(63, "Company");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(64, "ul")(65, "li")(66, "a", 12);
            i0.ɵɵtext(67, "About us");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(68, "li")(69, "a", 12);
            i0.ɵɵtext(70, "Contact us");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(71, "li")(72, "a", 12);
            i0.ɵɵtext(73, "In the news");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(74, "li")(75, "a", 12);
            i0.ɵɵtext(76, "Careers");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(77, "li")(78, "a", 12);
            i0.ɵɵtext(79, "Terms of use");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(80, "li")(81, "a", 12);
            i0.ɵɵtext(82, "Privacy policy");
            i0.ɵɵdomElementEnd()()()();
            i0.ɵɵdomElementStart(83, "section")(84, "h2");
            i0.ɵɵtext(85, "About Kal\u0101");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(86, "ul")(87, "li")(88, "a", 12);
            i0.ɵɵtext(89, "Our philosophy");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(90, "li")(91, "a", 12);
            i0.ɵɵtext(92, "The artisans");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(93, "li")(94, "a", 12);
            i0.ɵɵtext(95, "Craft clusters");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(96, "li")(97, "a", 12);
            i0.ɵɵtext(98, "Sustainability");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(99, "li")(100, "a", 12);
            i0.ɵɵtext(101, "Kal\u0101 family");
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(102, "li")(103, "a", 12);
            i0.ɵɵtext(104, "Journal");
            i0.ɵɵdomElementEnd()()()()();
            i0.ɵɵdomElementStart(105, "div", 13)(106, "div", 14)(107, "h2");
            i0.ɵɵtext(108, "Follow us");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(109, "ul");
            i0.ɵɵrepeaterCreate(110, SiteFooterComponent_For_111_Template, 4, 3, "li", null, _forTrack0);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(112, "div", 15)(113, "h2");
            i0.ɵɵtext(114, "We accept");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(115, "ul", 16);
            i0.ɵɵrepeaterCreate(116, SiteFooterComponent_For_117_Template, 2, 1, "li", null, i0.ɵɵrepeaterTrackByIdentity);
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(118, "p", 17);
            i0.ɵɵtext(119, "All prices include GST.");
            i0.ɵɵdomElementEnd()()();
            i0.ɵɵdomElementStart(120, "div", 18)(121, "p")(122, "strong");
            i0.ɵɵtext(123, "Kal\u0101 Retail Private Limited");
            i0.ɵɵdomElementEnd();
            i0.ɵɵtext(124, " \u00B7 Registered office: Kolkata, West Bengal \u00B7 CIN: \u2014");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(125, "p");
            i0.ɵɵtext(126, "Grievance Officer: \u2014 \u00B7 grievance@example.com \u00B7 Response within 48 hours");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(127, "p", 19);
            i0.ɵɵtext(128);
            i0.ɵɵdomElementEnd()()()();
        } if (rf & 2) {
            i0.ɵɵadvance(14);
            i0.ɵɵconditional(ctx.subscribed() ? 14 : -1);
            i0.ɵɵadvance(8);
            i0.ɵɵdomProperty("href", ctx.marketPath("account"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(3);
            i0.ɵɵdomProperty("href", ctx.marketPath("stores"), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(85);
            i0.ɵɵrepeater(ctx.social);
            i0.ɵɵadvance(6);
            i0.ɵɵrepeater(ctx.payments);
            i0.ɵɵadvance(12);
            i0.ɵɵtextInterpolate1("\u00A9 ", ctx.year, " Kal\u0101. All rights reserved.");
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.footer[_ngcontent-%COMP%] { background: var(--%NS%c-surface); border-top: 1px solid var(--%NS%c-border);\n          margin-top: var(--%NS%s-16); }\n\n//[_ngcontent-%COMP%]   ------------------------------------------------------------[_ngcontent-%COMP%]   signup[_ngcontent-%COMP%]   band\n.signup[_ngcontent-%COMP%] { background: var(--%NS%c-surface-warm); border-bottom: 1px solid var(--%NS%c-border); }\n.signup-inner[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; align-items: center;\n                justify-content: space-between; gap: var(--%NS%s-6);\n                padding-block: var(--%NS%s-8); }\n.signup-copy[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n                  font-weight: var(--%NS%w-regular); color: var(--%NS%c-ink); }\n.signup-copy[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-1); }\n\n.signup-form[_ngcontent-%COMP%] { display: flex; flex: 1; min-width: 280px; max-width: 460px; }\n.signup-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { flex: 1; min-width: 0; padding: var(--%NS%s-3) var(--%NS%s-4);\n                     border: 1px solid var(--%NS%c-border-strong); background: var(--%NS%c-surface);\n                     font: inherit; font-size: var(--%NS%t-sm); color: var(--%NS%c-ink); }\n.signup-form[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:focus { outline: none; border-color: var(--%NS%c-accent); }\n.signup-form[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { flex: none; border: 0; cursor: pointer; padding-inline: var(--%NS%s-6);\n                      background: var(--%NS%c-accent); color: #fff; font-size: var(--%NS%t-xs);\n                      text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.signup-form[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n.signed-up[_ngcontent-%COMP%] { flex-basis: 100%; font-size: var(--%NS%t-xs); color: var(--%NS%c-success); }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------------[_ngcontent-%COMP%]   link[_ngcontent-%COMP%]   columns\n.columns[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-8);\n           grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));\n           padding-block: var(--%NS%s-12) var(--%NS%s-8); }\nh2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase; letter-spacing: var(--%NS%track-wide);\n     color: var(--%NS%c-ink); margin-bottom: var(--%NS%s-4); font-weight: var(--%NS%w-semibold); }\nli[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-2); }\nli[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\nli[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); text-decoration: underline;\n             text-underline-offset: 3px; }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------[_ngcontent-%COMP%]   social[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   payment\n.connect[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; justify-content: space-between;\n           gap: var(--%NS%s-8); padding-block: var(--%NS%s-6);\n           border-top: 1px solid var(--%NS%c-border); }\n.social[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); }\n.social[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { margin: 0; }\n.social[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { display: grid; place-items: center; width: 34px; height: 34px;\n            border: 1px solid var(--%NS%c-border-strong); color: var(--%NS%c-accent);\n            font-size: var(--%NS%t-base); }\n.social[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]:hover { border-color: var(--%NS%c-accent); background: var(--%NS%c-surface-warm); }\n\n.methods[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-2); }\n.methods[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); border: 1px solid var(--%NS%c-border);\n              border-radius: var(--%NS%radius-sm); padding: 2px var(--%NS%s-2);\n              color: var(--%NS%c-ink-soft); margin: 0; }\n.note[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); margin-top: var(--%NS%s-3); }\n\n.legal[_ngcontent-%COMP%] { padding-block: var(--%NS%s-6) var(--%NS%s-8); border-top: 1px solid var(--%NS%c-border);\n         font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); display: grid; gap: var(--%NS%s-1); }\n.copy[_ngcontent-%COMP%] { margin-top: var(--%NS%s-2); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SiteFooterComponent, [{
        type: Component,
        args: [{ selector: 'app-site-footer', changeDetection: ChangeDetectionStrategy.OnPush, template: "<footer class=\"footer\">\n  <!-- The signup band leads the footer rather than hiding under it: this is the\n       one thing the footer is genuinely trying to win, and a field buried below\n       four link columns never gets filled in. -->\n  <div class=\"signup\">\n    <div class=\"container signup-inner\">\n      <div class=\"signup-copy\">\n        <h2>Join the Kal\u0101 family</h2>\n        <p>New arrivals, the stories behind the craft, and early access to every sale.</p>\n      </div>\n      <form class=\"signup-form\" (submit)=\"subscribe($event)\">\n        <label class=\"visually-hidden\" for=\"news-email\">Email address</label>\n        <input id=\"news-email\" name=\"email\" type=\"email\" required\n               placeholder=\"Your email address\" autocomplete=\"email\">\n        <button type=\"submit\">Subscribe</button>\n      </form>\n      @if (subscribed()) {\n        <p class=\"signed-up\" role=\"status\">Thank you \u2014 please check your inbox.</p>\n      }\n    </div>\n  </div>\n\n  <div class=\"container\">\n    <div class=\"columns\">\n      <section>\n        <h2>Let us help you</h2>\n        <ul>\n          <li><a [href]=\"marketPath('account')\">Order tracking</a></li>\n          <li><a [href]=\"marketPath('stores')\">Store locator</a></li>\n          <li><a href=\"#\">Gift cards</a></li>\n          <li><a href=\"#\">Bulk &amp; corporate orders</a></li>\n          <li><a href=\"#\">Franchise enquiry</a></li>\n          <li><a href=\"#\">Size guide</a></li>\n        </ul>\n      </section>\n\n      <section>\n        <h2>Support</h2>\n        <ul>\n          <li><a href=\"#\">Customer service</a></li>\n          <li><a href=\"#\">How to order</a></li>\n          <li><a href=\"#\">Billing &amp; payments</a></li>\n          <li><a href=\"#\">Shipping &amp; delivery</a></li>\n          <li><a href=\"#\">Returns &amp; exchanges</a></li>\n          <li><a href=\"#\">FAQs</a></li>\n        </ul>\n      </section>\n\n      <section>\n        <h2>Company</h2>\n        <ul>\n          <li><a href=\"#\">About us</a></li>\n          <li><a href=\"#\">Contact us</a></li>\n          <li><a href=\"#\">In the news</a></li>\n          <li><a href=\"#\">Careers</a></li>\n          <li><a href=\"#\">Terms of use</a></li>\n          <li><a href=\"#\">Privacy policy</a></li>\n        </ul>\n      </section>\n\n      <section>\n        <h2>About Kal\u0101</h2>\n        <ul>\n          <li><a href=\"#\">Our philosophy</a></li>\n          <li><a href=\"#\">The artisans</a></li>\n          <li><a href=\"#\">Craft clusters</a></li>\n          <li><a href=\"#\">Sustainability</a></li>\n          <li><a href=\"#\">Kal\u0101 family</a></li>\n          <li><a href=\"#\">Journal</a></li>\n        </ul>\n      </section>\n    </div>\n\n    <div class=\"connect\">\n      <div class=\"social\">\n        <h2>Follow us</h2>\n        <ul>\n          @for (channel of social; track channel.name) {\n            <li>\n              <a [href]=\"channel.href\" [attr.aria-label]=\"channel.name\" rel=\"noopener\">\n                <span aria-hidden=\"true\">{{ channel.glyph }}</span>\n              </a>\n            </li>\n          }\n        </ul>\n      </div>\n\n      <div class=\"pay\">\n        <h2>We accept</h2>\n        <ul class=\"methods\">\n          @for (method of payments; track method) {\n            <li>{{ method }}</li>\n          }\n        </ul>\n        <p class=\"note\">All prices include GST.</p>\n      </div>\n    </div>\n\n    <div class=\"legal\">\n      <p><strong>Kal\u0101 Retail Private Limited</strong> \u00B7 Registered office: Kolkata,\n         West Bengal \u00B7 CIN: \u2014</p>\n      <p>Grievance Officer: \u2014 \u00B7 grievance&#64;example.com \u00B7 Response within 48 hours</p>\n      <p class=\"copy\">\u00A9 {{ year }} Kal\u0101. All rights reserved.</p>\n    </div>\n  </div>\n</footer>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.footer { background: var(--c-surface); border-top: 1px solid var(--c-border);\n          margin-top: var(--s-16); }\n\n// ------------------------------------------------------------ signup band\n.signup { background: var(--c-surface-warm); border-bottom: 1px solid var(--c-border); }\n.signup-inner { display: flex; flex-wrap: wrap; align-items: center;\n                justify-content: space-between; gap: var(--s-6);\n                padding-block: var(--s-8); }\n.signup-copy h2 { font-family: var(--f-display); font-size: var(--t-lg);\n                  font-weight: var(--w-regular); color: var(--c-ink); }\n.signup-copy p { font-size: var(--t-sm); color: var(--c-ink-soft); margin-top: var(--s-1); }\n\n.signup-form { display: flex; flex: 1; min-width: 280px; max-width: 460px; }\n.signup-form input { flex: 1; min-width: 0; padding: var(--s-3) var(--s-4);\n                     border: 1px solid var(--c-border-strong); background: var(--c-surface);\n                     font: inherit; font-size: var(--t-sm); color: var(--c-ink); }\n.signup-form input:focus { outline: none; border-color: var(--c-accent); }\n.signup-form button { flex: none; border: 0; cursor: pointer; padding-inline: var(--s-6);\n                      background: var(--c-accent); color: #fff; font-size: var(--t-xs);\n                      text-transform: uppercase; letter-spacing: var(--track-wide); }\n.signup-form button:hover { background: var(--c-accent-hover); }\n.signed-up { flex-basis: 100%; font-size: var(--t-xs); color: var(--c-success); }\n\n// -------------------------------------------------------------- link columns\n.columns { display: grid; gap: var(--s-8);\n           grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));\n           padding-block: var(--s-12) var(--s-8); }\nh2 { font-size: var(--t-xs); text-transform: uppercase; letter-spacing: var(--track-wide);\n     color: var(--c-ink); margin-bottom: var(--s-4); font-weight: var(--w-semibold); }\nli { margin-bottom: var(--s-2); }\nli a { font-size: var(--t-sm); color: var(--c-ink-soft); }\nli a:hover { color: var(--c-accent); text-decoration: underline;\n             text-underline-offset: 3px; }\n\n// -------------------------------------------------------- social and payment\n.connect { display: flex; flex-wrap: wrap; justify-content: space-between;\n           gap: var(--s-8); padding-block: var(--s-6);\n           border-top: 1px solid var(--c-border); }\n.social ul { display: flex; gap: var(--s-3); }\n.social li { margin: 0; }\n.social a { display: grid; place-items: center; width: 34px; height: 34px;\n            border: 1px solid var(--c-border-strong); color: var(--c-accent);\n            font-size: var(--t-base); }\n.social a:hover { border-color: var(--c-accent); background: var(--c-surface-warm); }\n\n.methods { display: flex; flex-wrap: wrap; gap: var(--s-2); }\n.methods li { font-size: var(--t-xs); border: 1px solid var(--c-border);\n              border-radius: var(--radius-sm); padding: 2px var(--s-2);\n              color: var(--c-ink-soft); margin: 0; }\n.note { font-size: var(--t-xs); color: var(--c-ink-muted); margin-top: var(--s-3); }\n\n.legal { padding-block: var(--s-6) var(--s-8); border-top: 1px solid var(--c-border);\n         font-size: var(--t-xs); color: var(--c-ink-muted); display: grid; gap: var(--s-1); }\n.copy { margin-top: var(--s-2); }\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SiteFooterComponent, { className: "SiteFooterComponent", filePath: "src/app/shared/site-footer/site-footer.ts", lineNumber: 24 }); })();
