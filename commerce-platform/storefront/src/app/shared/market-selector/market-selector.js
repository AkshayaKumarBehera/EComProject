import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { CommerceContextService } from '../../core/commerce-context';
import { CartStore } from '../../features/cart/cart.store';
import { StoreContextService } from '../../core/store-context';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.code;
const _forTrack1 = ($index, $item) => $item.cartEntryId;
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_1_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "label", 13)(1, "input", 14);
    i0.ɵɵdomListener("change", function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_1_For_5_Template_input_change_1_listener() { const option_r5 = i0.ɵɵrestoreView(_r4).$implicit; const ctx_r1 = i0.ɵɵnextContext(4); return i0.ɵɵresetView(ctx_r1.chooseCountry(option_r5)); });
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "span", 15);
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "span", 16);
    i0.ɵɵtext(5);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const option_r5 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("value", option_r5.code)("checked", option_r5.code === ctx_r1.country());
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(option_r5.name);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(option_r5.currency);
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "fieldset")(1, "legend");
    i0.ɵɵtext(2, "Shipping to");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "div", 12);
    i0.ɵɵrepeaterCreate(4, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_1_For_5_Template, 6, 4, "label", 13, _forTrack0);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(ctx_r1.countries());
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_2_For_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "option", 18);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const code_r7 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵdomProperty("value", code_r7)("selected", code_r7 === ctx_r1.currency());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(code_r7);
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    const _r6 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "label", 7)(1, "span");
    i0.ɵɵtext(2, "Currency");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "select", 17);
    i0.ɵɵdomListener("change", function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_2_Template_select_change_3_listener($event) { i0.ɵɵrestoreView(_r6); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.draftCurrency.set($event.target.value)); });
    i0.ɵɵrepeaterCreate(4, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_2_For_5_Template, 2, 3, "option", 18, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.currency());
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.currencies());
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_3_For_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "option", 18);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const code_r9 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(4);
    i0.ɵɵdomProperty("value", code_r9)("selected", code_r9 === ctx_r1.language());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(code_r9);
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r8 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "label", 7)(1, "span");
    i0.ɵɵtext(2, "Language");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "select", 17);
    i0.ɵɵdomListener("change", function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_3_Template_select_change_3_listener($event) { i0.ɵɵrestoreView(_r8); const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.draftLanguage.set($event.target.value)); });
    i0.ɵɵrepeaterCreate(4, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_3_For_5_Template, 2, 3, "option", 18, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(3);
    i0.ɵɵdomProperty("value", ctx_r1.language());
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.languages());
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 8);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function MarketSelectorComponent_Conditional_0_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "div", 5);
    i0.ɵɵconditionalCreate(1, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_1_Template, 6, 0, "fieldset");
    i0.ɵɵconditionalCreate(2, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_2_Template, 6, 1, "label", 7);
    i0.ɵɵconditionalCreate(3, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_3_Template, 6, 1, "label", 7);
    i0.ɵɵconditionalCreate(4, MarketSelectorComponent_Conditional_0_Conditional_9_Conditional_4_Template, 2, 1, "p", 8);
    i0.ɵɵdomElementStart(5, "div", 9)(6, "button", 10);
    i0.ɵɵdomListener("click", function MarketSelectorComponent_Conditional_0_Conditional_9_Template_button_click_6_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.apply()); });
    i0.ɵɵtext(7);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(8, "button", 11);
    i0.ɵɵdomListener("click", function MarketSelectorComponent_Conditional_0_Conditional_9_Template_button_click_8_listener() { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.open.set(false)); });
    i0.ɵɵtext(9, "Cancel");
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    let tmp_5_0;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.countries().length > 1 ? 1 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.currencies().length > 1 ? 2 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.languages().length > 1 ? 3 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_5_0 = ctx_r1.commerce.error()) ? 4 : -1, tmp_5_0);
    i0.ɵɵadvance(2);
    i0.ɵɵdomProperty("disabled", ctx_r1.commerce.busy());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.commerce.busy() ? "Applying\u2026" : "Apply", " ");
} }
function MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 24);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const line_r11 = i0.ɵɵnextContext(2).$implicit;
    const changed_r12 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate4(" ", changed_r12.fromCurrency, " ", line_r11.previousAmount, " \u2192 ", changed_r12.toCurrency, " ", line_r11.newAmount, " ");
} }
function MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 24);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const line_r11 = i0.ɵɵnextContext(2).$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("", line_r11.availableQuantity, " available");
} }
function MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li")(1, "span", 22);
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "span", 23);
    i0.ɵɵtext(4);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(5, MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Conditional_5_Template, 2, 4, "span", 24);
    i0.ɵɵconditionalCreate(6, MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Conditional_6_Template, 2, 1, "span", 24);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const line_r11 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵclassMap(line_r11.outcome.toLowerCase());
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(line_r11.sku);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.outcomeLabel(line_r11.outcome));
    i0.ɵɵadvance();
    i0.ɵɵconditional(line_r11.outcome === "REPRICED" ? 5 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional(line_r11.outcome === "OUT_OF_STOCK" ? 6 : -1);
} }
function MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Conditional_0_Template, 7, 6, "li", 21);
} if (rf & 2) {
    const line_r11 = ctx.$implicit;
    i0.ɵɵconditional(line_r11.outcome !== "KEPT" ? 0 : -1);
} }
function MarketSelectorComponent_Conditional_0_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    const _r10 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "div", 6)(1, "div", 19)(2, "h2");
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "ul");
    i0.ɵɵrepeaterCreate(5, MarketSelectorComponent_Conditional_0_Conditional_10_For_6_Template, 1, 1, null, null, _forTrack1);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(7, "button", 20);
    i0.ɵɵdomListener("click", function MarketSelectorComponent_Conditional_0_Conditional_10_Template_button_click_7_listener() { i0.ɵɵrestoreView(_r10); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.acknowledge()); });
    i0.ɵɵtext(8, "Review my bag");
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const changed_r12 = ctx;
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("Your bag was repriced in ", changed_r12.toCurrency);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(changed_r12.lines);
} }
function MarketSelectorComponent_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "div", 0)(1, "button", 1);
    i0.ɵɵdomListener("click", function MarketSelectorComponent_Conditional_0_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r1); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.toggle()); });
    i0.ɵɵdomElementStart(2, "span", 2);
    i0.ɵɵtext(3, "\u2316");
    i0.ɵɵdomElementEnd();
    i0.ɵɵtext(4);
    i0.ɵɵdomElementStart(5, "span", 3);
    i0.ɵɵtext(6, "\u25BE");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(7, "span", 4);
    i0.ɵɵtext(8, "Change shipping country, currency and language");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵconditionalCreate(9, MarketSelectorComponent_Conditional_0_Conditional_9_Template, 10, 6, "div", 5);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(10, MarketSelectorComponent_Conditional_0_Conditional_10_Template, 9, 1, "div", 6);
} if (rf & 2) {
    let tmp_4_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵattribute("aria-expanded", ctx_r1.open());
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1(" ", ctx_r1.summary(), " ");
    i0.ɵɵadvance(5);
    i0.ɵɵconditional(ctx_r1.open() ? 9 : -1);
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_4_0 = ctx_r1.impact()) ? 10 : -1, tmp_4_0);
} }
/**
 * Where the shopper says where they are buying from.
 *
 * <p>Distinct from the site switcher beside it: that one changes brand and
 * navigates to another storefront's URL; this one stays on this storefront and
 * changes what it costs. Keeping them apart is the difference between "show me
 * the electronics site" and "price this in pounds".
 *
 * <h2>The bag is not a detail</h2>
 *
 * A market switch reprices an existing cart, and lines can become unavailable in
 * the new market. This component refuses to hide that: when anything changed,
 * the shopper sees exactly which lines and how, and the page only re-renders
 * once they have acknowledged it. A switcher that silently dropped a line would
 * send a shopper to checkout believing they were buying something that is no
 * longer in the bag.
 */
export class MarketSelectorComponent {
    commerce = inject(CommerceContextService);
    cart = inject(CartStore);
    store = inject(StoreContextService);
    open = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "open" }] : /* istanbul ignore next */ []));
    impact = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "impact" }] : /* istanbul ignore next */ []));
    /** Drafts, so nothing is applied until the shopper commits to the whole selection. */
    draftMarket = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "draftMarket" }] : /* istanbul ignore next */ []));
    draftCountry = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "draftCountry" }] : /* istanbul ignore next */ []));
    draftCurrency = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "draftCurrency" }] : /* istanbul ignore next */ []));
    draftLanguage = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "draftLanguage" }] : /* istanbul ignore next */ []));
    market = computed(() => this.draftMarket() ?? this.commerce.marketCode(), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "market" }] : /* istanbul ignore next */ []));
    country = computed(() => this.draftCountry() ?? this.commerce.country(), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "country" }] : /* istanbul ignore next */ []));
    currency = computed(() => {
        if (this.draftCurrency())
            return this.draftCurrency();
        const drafted = this.draftMarket();
        if (drafted && drafted !== this.commerce.marketCode()) {
            return this.commerce.markets().find(option => option.code === drafted)?.currency
                ?? this.commerce.currency();
        }
        return this.commerce.currency();
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "currency" }] : /* istanbul ignore next */ []));
    language = computed(() => this.draftLanguage() ?? this.commerce.language(), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "language" }] : /* istanbul ignore next */ []));
    /**
     * The currencies the *drafted* market offers, not the current one.
     *
     * <p>Falls back to the current market's set until the shopper has drafted a
     * different market — the option list for an unpicked market is not known until
     * the server resolves it, and guessing would offer a currency that is then
     * refused on apply.
     */
    currencies = computed(() => {
        const drafted = this.draftMarket();
        if (!drafted || drafted === this.commerce.marketCode())
            return this.commerce.currencies();
        const option = this.commerce.markets().find(m => m.code === drafted);
        return option ? [option.currency] : this.commerce.currencies();
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "currencies" }] : /* istanbul ignore next */ []));
    languages = computed(() => this.commerce.languages(), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "languages" }] : /* istanbul ignore next */ []));
    /**
     * Every country served by every active WebsiteMarket, flattened for shoppers.
     * Market remains implementation detail carried behind the choice: public URLs
     * are country-scoped, and labels such as "Gulf" are not delivery countries.
     */
    countries = computed(() => {
        const seen = new Set();
        const choices = [];
        for (const market of this.commerce.markets()) {
            for (const code of market.countries) {
                const normalized = code.toUpperCase();
                if (seen.has(normalized))
                    continue;
                seen.add(normalized);
                choices.push({
                    code: normalized,
                    // This storefront's navigation is English. Using the selected
                    // commerce locale here made country names unexpectedly change to
                    // "Indien", "Australien", etc. when a stale de-DE selection was
                    // restored, even though the rest of the page remained English.
                    name: countryName(normalized),
                    marketCode: market.code,
                    currency: market.currency,
                });
            }
        }
        return choices;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "countries" }] : /* istanbul ignore next */ []));
    /** Only worth showing where there is more than one of something to pick. */
    hasChoices = computed(() => this.commerce.resolved()
        && (this.countries().length > 1 || this.commerce.currencies().length > 1
            || this.commerce.languages().length > 1), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "hasChoices" }] : /* istanbul ignore next */ []));
    summary = computed(() => {
        const selected = this.countries().find(option => option.code === this.commerce.country());
        const parts = [selected?.name ?? this.commerce.country() ?? '', this.commerce.currency()];
        return parts.filter(Boolean).join(' · ');
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "summary" }] : /* istanbul ignore next */ []));
    toggle() {
        const opening = !this.open();
        this.open.set(opening);
        if (opening)
            this.resetDrafts();
    }
    chooseCountry(option) {
        this.draftCountry.set(option.code);
        this.draftMarket.set(option.marketCode);
        // Country choices carry their market's commercial currency. Set it
        // explicitly even when the market code is unchanged: that repairs a stale
        // India/AUD browser selection rather than preserving it just because both
        // contexts happen to use the INDIA market code.
        this.draftCurrency.set(option.currency);
    }
    async apply() {
        const impact = await this.commerce.select({
            marketCode: this.market() ?? undefined,
            country: this.country() ?? undefined,
            currency: this.currency() || undefined,
            // A different market may not support the current market's language.
            // Send a language only when the shopper explicitly drafted one; otherwise
            // let the target market resolve its own default.
            language: this.draftLanguage() ?? undefined,
            cartId: this.cart.cart()?.id,
        }).catch(() => undefined);
        // `select` has already put the message on `commerce.error()`; leaving the
        // panel open is what lets the shopper read it and pick something else.
        if (impact === undefined)
            return;
        this.open.set(false);
        if (impact?.requiresConfirmation) {
            this.impact.set(impact);
            return;
        }
        this.reload();
    }
    acknowledge() {
        this.impact.set(null);
        this.commerce.acknowledgeCartImpact();
        this.reload();
    }
    outcomeLabel(outcome) {
        switch (outcome) {
            case 'REPRICED': return 'Price changed';
            case 'UNAVAILABLE': return 'Not sold here';
            case 'OUT_OF_STOCK': return 'Out of stock here';
            default: return 'Unchanged';
        }
    }
    resetDrafts() {
        this.draftMarket.set(null);
        this.draftCountry.set(null);
        this.draftCurrency.set(null);
        this.draftLanguage.set(null);
    }
    /**
     * A full reload rather than a targeted refresh.
     *
     * <p>Every price, every delivery estimate and every promotion on the page was
     * resolved server-side under the old market, and they are spread across
     * components that each fetched their own. Re-rendering only some of them is
     * how a page ends up showing ₹ next to £ — the thing this whole feature exists
     * to prevent.
     */
    reload() {
        location.assign(this.store.path(...StoreContextService.tailOf(location.pathname)));
    }
    static ɵfac = function MarketSelectorComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || MarketSelectorComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: MarketSelectorComponent, selectors: [["app-market-selector"]], decls: 1, vars: 1, consts: [[1, "selector"], ["type", "button", 1, "selector-toggle", 3, "click"], ["aria-hidden", "true", 1, "pin"], ["aria-hidden", "true", 1, "caret"], [1, "visually-hidden"], ["role", "dialog", "aria-label", "Shipping country, currency and language", 1, "panel"], ["role", "alertdialog", "aria-label", "Your bag changed", 1, "impact"], [1, "field"], ["role", "alert", 1, "error"], [1, "actions"], ["type", "button", 1, "apply", 3, "click", "disabled"], ["type", "button", 1, "cancel", 3, "click"], [1, "country-list"], [1, "choice"], ["type", "radio", "name", "country", 3, "change", "value", "checked"], [1, "name"], [1, "meta"], [3, "change", "value"], [3, "value", "selected"], [1, "impact-inner"], ["type", "button", 1, "apply", 3, "click"], [3, "class"], [1, "sku"], [1, "what"], [1, "amounts"]], template: function MarketSelectorComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵconditionalCreate(0, MarketSelectorComponent_Conditional_0_Template, 11, 4);
        } if (rf & 2) {
            i0.ɵɵconditional(ctx.hasChoices() ? 0 : -1);
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime[_ngcontent-%COMP%]   without\n//[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here[_ngcontent-%COMP%]   \u2014[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   same[_ngcontent-%COMP%]   arrangement[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   site[_ngcontent-%COMP%]   header[_ngcontent-%COMP%]   uses.\n\n.selector[_ngcontent-%COMP%] { position: relative; }\n\n//[_ngcontent-%COMP%]   Matches[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   site[_ngcontent-%COMP%]   switcher[_ngcontent-%COMP%]   beside[_ngcontent-%COMP%]   it[_ngcontent-%COMP%]   deliberately[_ngcontent-%COMP%]:   the[_ngcontent-%COMP%]   two[_ngcontent-%COMP%]   controls[_ngcontent-%COMP%]   sit[_ngcontent-%COMP%]   next[_ngcontent-%COMP%]   to\n//[_ngcontent-%COMP%]   each[_ngcontent-%COMP%]   other[_ngcontent-%COMP%]   in[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   utility[_ngcontent-%COMP%]   band[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   do[_ngcontent-%COMP%]   related[_ngcontent-%COMP%]   things[_ngcontent-%COMP%], so[_ngcontent-%COMP%]   styling[_ngcontent-%COMP%]   one[_ngcontent-%COMP%]   as[_ngcontent-%COMP%]   the\n//[_ngcontent-%COMP%]   louder[_ngcontent-%COMP%]   of[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   pair[_ngcontent-%COMP%]   would[_ngcontent-%COMP%]   suggest[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   hierarchy[_ngcontent-%COMP%]   that[_ngcontent-%COMP%]   does[_ngcontent-%COMP%]   not[_ngcontent-%COMP%]   exist.\n.selector-toggle[_ngcontent-%COMP%] {\n  display: flex; align-items: center; gap: var(--%NS%s-2);\n  background: none; border: 0; cursor: pointer;\n  font-family: inherit; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft);\n}\n.selector-toggle[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.pin[_ngcontent-%COMP%] { color: var(--%NS%c-accent); font-size: var(--%NS%t-sm); }\n.caret[_ngcontent-%COMP%] { font-size: 9px; }\n\n.panel[_ngcontent-%COMP%] {\n  position: absolute; inset-inline-end: 0; margin-top: var(--%NS%s-2); z-index: 30;\n  width: min(420px, calc(100vw - 2 * var(--%NS%s-4))); padding: var(--%NS%s-4);\n  display: grid; gap: var(--%NS%s-4);\n  background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n  box-shadow: var(--%NS%shadow); text-align: start;\n}\n\nfieldset[_ngcontent-%COMP%] { border: 0; padding: 0; margin: 0; display: grid; gap: var(--%NS%s-1); }\n.country-list[_ngcontent-%COMP%] {\n  display: grid; gap: var(--%NS%s-1); max-height: min(420px, 55vh);\n  overflow-y: auto; overscroll-behavior: contain;\n}\nlegend[_ngcontent-%COMP%] {\n  padding: 0 0 var(--%NS%s-2); font-size: var(--%NS%t-xs); text-transform: uppercase;\n  letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted);\n}\n\n.choice[_ngcontent-%COMP%] {\n  display: grid; grid-template-columns: auto 1fr auto; align-items: center;\n  gap: var(--%NS%s-3); padding: var(--%NS%s-2); cursor: pointer; font-size: var(--%NS%t-sm);\n}\n.choice[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-warm); }\n.choice[_ngcontent-%COMP%]   .meta[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); font-size: var(--%NS%t-xs); }\n\n.field[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); font-size: var(--%NS%t-sm); }\n.field[_ngcontent-%COMP%]    > span[_ngcontent-%COMP%] {\n  font-size: var(--%NS%t-xs); text-transform: uppercase;\n  letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-muted);\n}\nselect[_ngcontent-%COMP%] {\n  font: inherit; padding: var(--%NS%s-2) var(--%NS%s-3);\n  border: 1px solid var(--%NS%c-border); background: var(--%NS%c-surface); color: var(--%NS%c-ink);\n}\n\n.error[_ngcontent-%COMP%] { margin: 0; font-size: var(--%NS%t-xs); color: var(--%NS%c-danger, #b3261e); }\n\n.actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); }\n.apply[_ngcontent-%COMP%] {\n  font: inherit; font-size: var(--%NS%t-sm); cursor: pointer;\n  padding: var(--%NS%s-2) var(--%NS%s-4);\n  background: var(--%NS%c-accent); color: var(--%NS%c-on-accent, #fff); border: 0;\n}\n.apply[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: progress; }\n.cancel[_ngcontent-%COMP%] {\n  font: inherit; font-size: var(--%NS%t-sm); cursor: pointer;\n  padding: var(--%NS%s-2) var(--%NS%s-4);\n  background: none; border: 1px solid var(--%NS%c-border); color: var(--%NS%c-ink-soft);\n}\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------[_ngcontent-%COMP%]   bag[_ngcontent-%COMP%]   impact[_ngcontent-%COMP%]   notice\n\n\n\n.impact[_ngcontent-%COMP%] {\n  position: fixed; inset: 0; z-index: 100;\n  display: grid; place-items: center;\n  background: color-mix(in srgb, #000 45%, transparent);\n  padding: var(--%NS%s-4);\n}\n.impact-inner[_ngcontent-%COMP%] {\n  max-width: 460px; width: 100%; padding: var(--%NS%s-6);\n  background: var(--%NS%c-surface); box-shadow: var(--%NS%shadow);\n  display: grid; gap: var(--%NS%s-4); text-align: start;\n}\n.impact[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { margin: 0; font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg); }\n.impact[_ngcontent-%COMP%]   ul[_ngcontent-%COMP%] { margin: 0; padding: 0; list-style: none; display: grid; gap: var(--%NS%s-3); }\n.impact[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] {\n  display: grid; gap: 2px; font-size: var(--%NS%t-sm);\n  padding-inline-start: var(--%NS%s-3); border-inline-start: 2px solid var(--%NS%c-border);\n}\n//[_ngcontent-%COMP%]   The[_ngcontent-%COMP%]   two[_ngcontent-%COMP%]   outcomes[_ngcontent-%COMP%]   that[_ngcontent-%COMP%]   cost[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   shopper[_ngcontent-%COMP%]   something[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   ones[_ngcontent-%COMP%]   that[_ngcontent-%COMP%]   get[_ngcontent-%COMP%]   colour.\n.impact[_ngcontent-%COMP%]   li.unavailable[_ngcontent-%COMP%], .impact[_ngcontent-%COMP%]   li.out_of_stock[_ngcontent-%COMP%] { border-inline-start-color: var(--%NS%c-danger, #b3261e); }\n.impact[_ngcontent-%COMP%]   .sku[_ngcontent-%COMP%] { font-weight: var(--%NS%w-semibold); }\n.impact[_ngcontent-%COMP%]   .what[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); }\n.impact[_ngcontent-%COMP%]   .amounts[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); font-size: var(--%NS%t-xs); }\n\n.visually-hidden[_ngcontent-%COMP%] {\n  position: absolute; width: 1px; height: 1px; overflow: hidden;\n  clip-path: inset(50%); white-space: nowrap;\n}"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(MarketSelectorComponent, [{
        type: Component,
        args: [{ selector: 'app-market-selector', changeDetection: ChangeDetectionStrategy.OnPush, template: "<!-- Hidden where there is nothing to choose: a selector with one option is a\n     control that cannot do anything, and it invites a click that does nothing. -->\n@if (hasChoices()) {\n  <div class=\"selector\">\n    <button type=\"button\" class=\"selector-toggle\"\n            [attr.aria-expanded]=\"open()\" (click)=\"toggle()\">\n      <span class=\"pin\" aria-hidden=\"true\">\u2316</span>\n      {{ summary() }}\n      <span class=\"caret\" aria-hidden=\"true\">\u25BE</span>\n      <span class=\"visually-hidden\">Change shipping country, currency and language</span>\n    </button>\n\n    @if (open()) {\n      <div class=\"panel\" role=\"dialog\" aria-label=\"Shipping country, currency and language\">\n        @if (countries().length > 1) {\n          <fieldset>\n            <legend>Shipping to</legend>\n            <div class=\"country-list\">\n            @for (option of countries(); track option.code) {\n              <label class=\"choice\">\n                <input type=\"radio\" name=\"country\" [value]=\"option.code\"\n                       [checked]=\"option.code === country()\"\n                       (change)=\"chooseCountry(option)\">\n                <span class=\"name\">{{ option.name }}</span>\n                <span class=\"meta\">{{ option.currency }}</span>\n              </label>\n            }\n            </div>\n          </fieldset>\n        }\n\n        @if (currencies().length > 1) {\n          <label class=\"field\">\n            <span>Currency</span>\n            <select [value]=\"currency()\"\n                    (change)=\"draftCurrency.set($any($event.target).value)\">\n              @for (code of currencies(); track code) {\n                <option [value]=\"code\" [selected]=\"code === currency()\">{{ code }}</option>\n              }\n            </select>\n          </label>\n        }\n\n        @if (languages().length > 1) {\n          <label class=\"field\">\n            <span>Language</span>\n            <select [value]=\"language()\"\n                    (change)=\"draftLanguage.set($any($event.target).value)\">\n              @for (code of languages(); track code) {\n                <option [value]=\"code\" [selected]=\"code === language()\">{{ code }}</option>\n              }\n            </select>\n          </label>\n        }\n\n        @if (commerce.error(); as message) {\n          <p class=\"error\" role=\"alert\">{{ message }}</p>\n        }\n\n        <div class=\"actions\">\n          <button type=\"button\" class=\"apply\" [disabled]=\"commerce.busy()\" (click)=\"apply()\">\n            {{ commerce.busy() ? 'Applying\u2026' : 'Apply' }}\n          </button>\n          <button type=\"button\" class=\"cancel\" (click)=\"open.set(false)\">Cancel</button>\n        </div>\n      </div>\n    }\n  </div>\n\n  <!-- Shown only when something in the bag actually changed. Nothing is removed\n       on the shopper's behalf; this says what happened and lets them look. -->\n  @if (impact(); as changed) {\n    <div class=\"impact\" role=\"alertdialog\" aria-label=\"Your bag changed\">\n      <div class=\"impact-inner\">\n        <h2>Your bag was repriced in {{ changed.toCurrency }}</h2>\n        <ul>\n          @for (line of changed.lines; track line.cartEntryId) {\n            @if (line.outcome !== 'KEPT') {\n              <li [class]=\"line.outcome.toLowerCase()\">\n                <span class=\"sku\">{{ line.sku }}</span>\n                <span class=\"what\">{{ outcomeLabel(line.outcome) }}</span>\n                @if (line.outcome === 'REPRICED') {\n                  <span class=\"amounts\">\n                    {{ changed.fromCurrency }} {{ line.previousAmount }}\n                    \u2192 {{ changed.toCurrency }} {{ line.newAmount }}\n                  </span>\n                }\n                @if (line.outcome === 'OUT_OF_STOCK') {\n                  <span class=\"amounts\">{{ line.availableQuantity }} available</span>\n                }\n              </li>\n            }\n          }\n        </ul>\n        <button type=\"button\" class=\"apply\" (click)=\"acknowledge()\">Review my bag</button>\n      </div>\n    </div>\n  }\n}\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime without\n// importing anything here \u2014 the same arrangement the site header uses.\n\n.selector { position: relative; }\n\n// Matches the site switcher beside it deliberately: the two controls sit next to\n// each other in the utility band and do related things, so styling one as the\n// louder of the pair would suggest a hierarchy that does not exist.\n.selector-toggle {\n  display: flex; align-items: center; gap: var(--s-2);\n  background: none; border: 0; cursor: pointer;\n  font-family: inherit; font-size: var(--t-xs); color: var(--c-ink-soft);\n}\n.selector-toggle:hover { color: var(--c-accent); }\n.pin { color: var(--c-accent); font-size: var(--t-sm); }\n.caret { font-size: 9px; }\n\n.panel {\n  position: absolute; inset-inline-end: 0; margin-top: var(--s-2); z-index: 30;\n  width: min(420px, calc(100vw - 2 * var(--s-4))); padding: var(--s-4);\n  display: grid; gap: var(--s-4);\n  background: var(--c-surface); border: 1px solid var(--c-border);\n  box-shadow: var(--shadow); text-align: start;\n}\n\nfieldset { border: 0; padding: 0; margin: 0; display: grid; gap: var(--s-1); }\n.country-list {\n  display: grid; gap: var(--s-1); max-height: min(420px, 55vh);\n  overflow-y: auto; overscroll-behavior: contain;\n}\nlegend {\n  padding: 0 0 var(--s-2); font-size: var(--t-xs); text-transform: uppercase;\n  letter-spacing: var(--track-wide); color: var(--c-ink-muted);\n}\n\n.choice {\n  display: grid; grid-template-columns: auto 1fr auto; align-items: center;\n  gap: var(--s-3); padding: var(--s-2); cursor: pointer; font-size: var(--t-sm);\n}\n.choice:hover { background: var(--c-surface-warm); }\n.choice .meta { color: var(--c-ink-muted); font-size: var(--t-xs); }\n\n.field { display: grid; gap: var(--s-2); font-size: var(--t-sm); }\n.field > span {\n  font-size: var(--t-xs); text-transform: uppercase;\n  letter-spacing: var(--track-wide); color: var(--c-ink-muted);\n}\nselect {\n  font: inherit; padding: var(--s-2) var(--s-3);\n  border: 1px solid var(--c-border); background: var(--c-surface); color: var(--c-ink);\n}\n\n.error { margin: 0; font-size: var(--t-xs); color: var(--c-danger, #b3261e); }\n\n.actions { display: flex; gap: var(--s-3); }\n.apply {\n  font: inherit; font-size: var(--t-sm); cursor: pointer;\n  padding: var(--s-2) var(--s-4);\n  background: var(--c-accent); color: var(--c-on-accent, #fff); border: 0;\n}\n.apply:disabled { opacity: 0.6; cursor: progress; }\n.cancel {\n  font: inherit; font-size: var(--t-sm); cursor: pointer;\n  padding: var(--s-2) var(--s-4);\n  background: none; border: 1px solid var(--c-border); color: var(--c-ink-soft);\n}\n\n// ------------------------------------------------------- bag impact notice\n/* A modal, and deliberately so. Everything behind it is priced in the market the\n   shopper has just left, so letting them carry on shopping over the top of it\n   would mean acting on figures that are already wrong. */\n.impact {\n  position: fixed; inset: 0; z-index: 100;\n  display: grid; place-items: center;\n  background: color-mix(in srgb, #000 45%, transparent);\n  padding: var(--s-4);\n}\n.impact-inner {\n  max-width: 460px; width: 100%; padding: var(--s-6);\n  background: var(--c-surface); box-shadow: var(--shadow);\n  display: grid; gap: var(--s-4); text-align: start;\n}\n.impact h2 { margin: 0; font-family: var(--f-display); font-size: var(--t-lg); }\n.impact ul { margin: 0; padding: 0; list-style: none; display: grid; gap: var(--s-3); }\n.impact li {\n  display: grid; gap: 2px; font-size: var(--t-sm);\n  padding-inline-start: var(--s-3); border-inline-start: 2px solid var(--c-border);\n}\n// The two outcomes that cost the shopper something are the ones that get colour.\n.impact li.unavailable, .impact li.out_of_stock { border-inline-start-color: var(--c-danger, #b3261e); }\n.impact .sku { font-weight: var(--w-semibold); }\n.impact .what { color: var(--c-ink-soft); }\n.impact .amounts { color: var(--c-ink-muted); font-size: var(--t-xs); }\n\n.visually-hidden {\n  position: absolute; width: 1px; height: 1px; overflow: hidden;\n  clip-path: inset(50%); white-space: nowrap;\n}\n"] }]
    }], null, null); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(MarketSelectorComponent, { className: "MarketSelectorComponent", filePath: "src/app/shared/market-selector/market-selector.ts", lineNumber: 37 }); })();
function countryName(code) {
    try {
        return new Intl.DisplayNames(['en'], { type: 'region' }).of(code) ?? code;
    }
    catch {
        return code;
    }
}
