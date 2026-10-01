import { Component, ChangeDetectionStrategy, input, inject, computed, signal, HostListener } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { PriceComponent } from '../price/price';
import { ProductApi } from '../../features/product/product.api';
import { CartStore } from '../../features/cart/cart.store';
import { WishlistStore } from '../../features/wishlist/wishlist.store';
import { AuthStore } from '../../features/user/auth.store';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.code;
const _forTrack1 = ($index, $item) => $item.value;
function ProductCardComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "span", 5);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductCardComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 7);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductCardComponent_Conditional_11_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "li");
} if (rf & 2) {
    const swatch_r1 = ctx.$implicit;
    i0.ɵɵstyleProp("background", swatch_r1);
} }
function ProductCardComponent_Conditional_11_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li", 18);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("+", ctx_r1.product().swatches.length - 5);
} }
function ProductCardComponent_Conditional_11_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 10);
    i0.ɵɵrepeaterCreate(1, ProductCardComponent_Conditional_11_For_2_Template, 1, 2, "li", 17, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵconditionalCreate(3, ProductCardComponent_Conditional_11_Conditional_3_Template, 2, 1, "li", 18);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵattribute("aria-label", ctx_r1.product().swatches.length + " colours available");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.product().swatches.slice(0, 5));
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r1.product().swatches.length > 5 ? 3 : -1);
} }
function ProductCardComponent_Conditional_12_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 11)(1, "span", 19);
    i0.ɵɵtext(2, "\u2605");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3);
    i0.ɵɵelementStart(4, "span", 20);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate1("", ctx, " ");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("(", ctx_r1.product().reviewCount, ")");
} }
function ProductCardComponent_Conditional_18_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 21);
    i0.ɵɵtext(1, "Loading options\u2026");
    i0.ɵɵelementEnd();
} }
function ProductCardComponent_Conditional_18_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 22);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductCardComponent_Conditional_18_Conditional_3_For_1_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 27)(1, "input", 28);
    i0.ɵɵlistener("change", function ProductCardComponent_Conditional_18_Conditional_3_For_1_For_5_Template_input_change_1_listener() { const option_r5 = i0.ɵɵrestoreView(_r4).$implicit; const axis_r6 = i0.ɵɵnextContext().$implicit; const ctx_r1 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r1.choose(axis_r6.code, option_r5.value)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span");
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const option_r5 = ctx.$implicit;
    const axis_r6 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵclassProp("selected", ctx_r1.chosen()[axis_r6.code] === option_r5.value)("out", !option_r5.inStock);
    i0.ɵɵadvance();
    i0.ɵɵproperty("name", axis_r6.code + "-" + ctx_r1.product().code)("value", option_r5.value)("disabled", !option_r5.inStock)("checked", ctx_r1.chosen()[axis_r6.code] === option_r5.value);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.label(option_r5.value));
} }
function ProductCardComponent_Conditional_18_Conditional_3_For_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "fieldset", 23)(1, "legend");
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 25);
    i0.ɵɵrepeaterCreate(4, ProductCardComponent_Conditional_18_Conditional_3_For_1_For_5_Template, 4, 9, "label", 26, _forTrack1);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const axis_r6 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.label(axis_r6.code));
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(axis_r6.options);
} }
function ProductCardComponent_Conditional_18_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    const _r3 = i0.ɵɵgetCurrentView();
    i0.ɵɵrepeaterCreate(0, ProductCardComponent_Conditional_18_Conditional_3_For_1_Template, 6, 1, "fieldset", 23, _forTrack0);
    i0.ɵɵelementStart(2, "button", 24);
    i0.ɵɵlistener("click", function ProductCardComponent_Conditional_18_Conditional_3_Template_button_click_2_listener($event) { i0.ɵɵrestoreView(_r3); const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.confirmAdd($event)); });
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵrepeater(ctx_r1.axes());
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("disabled", !ctx_r1.selectedVariant()?.inStock || ctx_r1.adding());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.selectedVariant() ? "Add to bag" : ctx_r1.prompt(), " ");
} }
function ProductCardComponent_Conditional_18_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "div", 15);
    i0.ɵɵconditionalCreate(1, ProductCardComponent_Conditional_18_Conditional_1_Template, 2, 0, "p", 21)(2, ProductCardComponent_Conditional_18_Conditional_2_Template, 2, 1, "p", 22)(3, ProductCardComponent_Conditional_18_Conditional_3_Template, 4, 2);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    let tmp_2_0;
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵattribute("aria-label", "Add " + ctx_r1.product().name + " to bag");
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.quickAddLoading() ? 1 : (tmp_2_0 = ctx_r1.quickAddError()) ? 2 : 3, tmp_2_0);
} }
function ProductCardComponent_Conditional_19_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 16);
    i0.ɵɵtext(1, " Added to your bag. ");
    i0.ɵɵelementStart(2, "a", 29);
    i0.ɵɵtext(3, "View bag");
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵproperty("href", ctx_r1.cartHref(), i0.ɵɵsanitizeUrl);
} }
/**
 * One product tile — or, in list view, one product row.
 *
 * <p>The image carries a fixed 3:4 aspect ratio and explicit dimensions so the
 * grid never reflows as photography loads — layout shift on a product grid is
 * both a ranking penalty and the reason people tap the wrong item.
 *
 * <p>The link carries the country/storefront scope. Every route below the root is
 * `:market/...`, so a bare `/p/CODE` matches nothing and every tile on the site
 * led to an empty page.
 *
 * <p>Colour and size are not on the listing payload — a page of twenty tiles
 * would otherwise ship a full variant matrix for every one of them, most of
 * which nobody opens. "Add to bag" instead fetches this one product's full
 * detail (the same call the product page makes) only when the shopper
 * actually clicks it, and only once per card.
 */
export class ProductCardComponent {
    product = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "product" }] : /* istanbul ignore next */ []));
    /** Grid tile by default; a horizontal row when the shopper switches to list view. */
    layout = input('grid', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "layout" }] : /* istanbul ignore next */ []));
    context = inject(StoreContextService);
    api = inject(ProductApi);
    cart = inject(CartStore);
    wishlist = inject(WishlistStore);
    auth = inject(AuthStore);
    href = computed(() => this.context.path('p', this.product().code), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "href" }] : /* istanbul ignore next */ []));
    cartHref = computed(() => this.context.path('cart'), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "cartHref" }] : /* istanbul ignore next */ []));
    /** Checked against the default list only — a card has no "which list" of its own. */
    saved = computed(() => this.wishlist.saved()(this.product().code, null), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "saved" }] : /* istanbul ignore next */ []));
    // ------------------------------------------------------------ add to bag
    quickAddOpen = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "quickAddOpen" }] : /* istanbul ignore next */ []));
    quickAddLoading = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "quickAddLoading" }] : /* istanbul ignore next */ []));
    quickAddError = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "quickAddError" }] : /* istanbul ignore next */ []));
    quickAddDetail = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "quickAddDetail" }] : /* istanbul ignore next */ []));
    /** What the shopper has picked so far, keyed by axis code — mirrors the product page's own picker. */
    chosen = signal({}, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "chosen" }] : /* istanbul ignore next */ []));
    adding = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "adding" }] : /* istanbul ignore next */ []));
    added = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "added" }] : /* istanbul ignore next */ []));
    /** The axes this product varies by, each with its selectable, stock-aware values. */
    axes = computed(() => {
        const variants = this.quickAddDetail()?.variants ?? [];
        const codes = [];
        for (const variant of variants) {
            for (const code of Object.keys(variant.axes)) {
                if (!codes.includes(code))
                    codes.push(code);
            }
        }
        return codes.map(code => {
            const seen = [];
            for (const variant of variants) {
                const value = variant.axes[code];
                if (value && !seen.includes(value))
                    seen.push(value);
            }
            return {
                code,
                options: seen.map(value => ({
                    value,
                    inStock: variants.some(v => v.axes[code] === value && v.inStock && this.matchesOtherAxes(v, code)),
                })),
            };
        });
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "axes" }] : /* istanbul ignore next */ []));
    /** The one variant matching every chosen axis, once all are chosen (or the product's only one). */
    selectedVariant = computed(() => {
        const variants = this.quickAddDetail()?.variants ?? [];
        const picked = this.chosen();
        const codes = this.axes().map(a => a.code);
        if (codes.length === 0)
            return variants.length === 1 ? variants[0] : null;
        if (codes.some(code => !picked[code]))
            return null;
        return variants.find(v => codes.every(code => v.axes[code] === picked[code])) ?? null;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "selectedVariant" }] : /* istanbul ignore next */ []));
    matchesOtherAxes(variant, exceptCode) {
        const picked = this.chosen();
        return Object.entries(picked).every(([code, value]) => code === exceptCode || variant.axes[code] === value);
    }
    /**
     * Fetches this product's variants on first click, then either adds straight
     * to the bag (nothing left to choose) or opens the picker.
     */
    async onAddToBag(event) {
        event.preventDefault();
        event.stopPropagation();
        if (this.adding())
            return;
        if (!this.quickAddDetail()) {
            this.quickAddLoading.set(true);
            this.quickAddError.set(null);
            try {
                const detail = await this.api.detail(this.product().code);
                this.quickAddDetail.set(detail);
                const sellable = detail.variants.filter(v => v.inStock);
                if (sellable.length === 1)
                    this.chosen.set({ ...sellable[0].axes });
            }
            catch {
                this.quickAddLoading.set(false);
                this.quickAddError.set('Could not load options. Please try again.');
                this.quickAddOpen.set(true);
                return;
            }
            this.quickAddLoading.set(false);
        }
        // Nothing to choose — no axes, or the picker already resolved to the one
        // in-stock variant — so a picker showing one pre-picked option would be a
        // click that exists only to be clicked.
        const variant = this.selectedVariant();
        if (this.axes().length === 0 && variant) {
            await this.addVariant(variant);
            return;
        }
        this.quickAddOpen.set(true);
    }
    closeQuickAdd() {
        this.quickAddOpen.set(false);
    }
    choose(axisCode, value) {
        this.chosen.update(current => ({ ...current, [axisCode]: value }));
        this.quickAddError.set(null);
    }
    async confirmAdd(event) {
        event.preventDefault();
        event.stopPropagation();
        const variant = this.selectedVariant();
        if (!variant?.inStock || this.adding())
            return;
        await this.addVariant(variant);
    }
    async addVariant(variant) {
        this.adding.set(true);
        this.quickAddError.set(null);
        const ok = await this.cart.add(variant.id, 1);
        this.adding.set(false);
        if (ok) {
            this.added.set(true);
            this.quickAddOpen.set(false);
            setTimeout(() => this.added.set(false), 2000);
        }
        else {
            this.quickAddError.set(this.cart.error() ?? 'We could not add that to your bag.');
        }
    }
    /** Same wording as the product page's own button — including that a
     *  successful add does not change it. Confirmation is a separate line
     *  there, not a relabelled button, and the card matches that rather than
     *  inventing its own "Added" state. */
    buttonLabel() {
        if (this.quickAddLoading() || this.adding())
            return 'Adding…';
        return 'Add to bag';
    }
    prompt() {
        const missing = this.axes().filter(a => !this.chosen()[a.code]).map(a => this.label(a.code));
        return missing.length ? `Select ${missing.join(' and ').toLowerCase()}` : 'Add to bag';
    }
    /** Same overrides as the product page's picker — codes are data, labels are copy. */
    label(code) {
        const overrides = {
            color: 'Colour',
            size: 'Size',
            'navy-blue': 'Navy blue',
            'off-white': 'Off white',
            'FREE-SIZE': 'Free Size',
        };
        return overrides[code] ?? code.replace(/[-_]/g, ' ').replace(/^./, c => c.toUpperCase());
    }
    /** A popover closes on an outside click, the same as any menu would. */
    onDocumentClick(event) {
        if (!this.quickAddOpen())
            return;
        if (!event.target.closest('.quick-add'))
            this.closeQuickAdd();
    }
    // ------------------------------------------------------------- wishlist
    /**
     * Flips the heart. A card has no "save to which list" picker of its own —
     * that choice belongs to the product page, where there is room for one —
     * so this always targets the default list, the same list the heart icon
     * reflects.
     */
    async toggleWishlist(event) {
        event.preventDefault();
        event.stopPropagation();
        if (!this.auth.isSignedIn()) {
            location.href = this.context.path('sign-in');
            return;
        }
        await this.wishlist.toggleDefault(this.product().code, null);
    }
    static ɵfac = function ProductCardComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ProductCardComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: ProductCardComponent, selectors: [["app-product-card"]], hostBindings: function ProductCardComponent_HostBindings(rf, ctx) { if (rf & 1) {
            i0.ɵɵlistener("click", function ProductCardComponent_click_HostBindingHandler($event) { return ctx.onDocumentClick($event); }, i0.ɵɵresolveDocument);
        } }, inputs: { product: [1, "product"], layout: [1, "layout"] }, decls: 20, vars: 20, consts: [[1, "card"], [1, "frame"], [1, "link", 3, "href"], [1, "media"], ["width", "360", "height", "480", "loading", "lazy", "decoding", "async", 3, "src", "alt"], [1, "badge"], [1, "body"], [1, "brand"], [1, "name"], [3, "range"], [1, "swatches"], [1, "rating"], ["type", "button", 1, "wishlist-btn", 3, "click"], [1, "quick-add"], ["type", "button", 1, "add-btn", 3, "click", "disabled"], ["role", "dialog", 1, "popover"], ["role", "status", 1, "confirm"], [3, "background"], [1, "more"], ["aria-hidden", "true", 1, "star"], [1, "count"], [1, "state"], [1, "state", "error"], [1, "picker"], ["type", "button", 1, "btn", "primary", 3, "click", "disabled"], [1, "chips"], [1, "chip", 3, "selected", "out"], [1, "chip"], ["type", "radio", 3, "change", "name", "value", "disabled", "checked"], [3, "href"]], template: function ProductCardComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelementStart(0, "div", 0)(1, "div", 1)(2, "a", 2)(3, "figure", 3);
            i0.ɵɵelement(4, "img", 4);
            i0.ɵɵconditionalCreate(5, ProductCardComponent_Conditional_5_Template, 2, 1, "span", 5);
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(6, "div", 6);
            i0.ɵɵconditionalCreate(7, ProductCardComponent_Conditional_7_Template, 2, 1, "p", 7);
            i0.ɵɵelementStart(8, "h3", 8);
            i0.ɵɵtext(9);
            i0.ɵɵelementEnd();
            i0.ɵɵelement(10, "app-price", 9);
            i0.ɵɵconditionalCreate(11, ProductCardComponent_Conditional_11_Template, 4, 2, "ul", 10);
            i0.ɵɵconditionalCreate(12, ProductCardComponent_Conditional_12_Template, 6, 2, "p", 11);
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(13, "button", 12);
            i0.ɵɵlistener("click", function ProductCardComponent_Template_button_click_13_listener($event) { return ctx.toggleWishlist($event); });
            i0.ɵɵtext(14);
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(15, "div", 13)(16, "button", 14);
            i0.ɵɵlistener("click", function ProductCardComponent_Template_button_click_16_listener($event) { return ctx.onAddToBag($event); });
            i0.ɵɵtext(17);
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(18, ProductCardComponent_Conditional_18_Template, 4, 2, "div", 15);
            i0.ɵɵconditionalCreate(19, ProductCardComponent_Conditional_19_Template, 4, 1, "p", 16);
            i0.ɵɵelementEnd()();
        } if (rf & 2) {
            let tmp_4_0;
            let tmp_5_0;
            let tmp_9_0;
            i0.ɵɵclassProp("list", ctx.layout() === "list");
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("href", ctx.href(), i0.ɵɵsanitizeUrl);
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("src", ctx.product().imageUrl, i0.ɵɵsanitizeUrl)("alt", ctx.product().name);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_4_0 = ctx.product().badge) ? 5 : -1, tmp_4_0);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional((tmp_5_0 = ctx.product().brand) ? 7 : -1, tmp_5_0);
            i0.ɵɵadvance(2);
            i0.ɵɵtextInterpolate(ctx.product().name);
            i0.ɵɵadvance();
            i0.ɵɵproperty("range", ctx.product().price);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.product().swatches.length > 1 ? 11 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_9_0 = ctx.product().rating) ? 12 : -1, tmp_9_0);
            i0.ɵɵadvance();
            i0.ɵɵclassProp("on", ctx.saved());
            i0.ɵɵattribute("aria-pressed", ctx.saved())("aria-label", ctx.saved() ? "Remove from wishlist" : "Save to wishlist");
            i0.ɵɵadvance();
            i0.ɵɵtextInterpolate1(" ", ctx.saved() ? "\u2665" : "\u2661", " ");
            i0.ɵɵadvance(2);
            i0.ɵɵproperty("disabled", ctx.adding() || ctx.quickAddLoading());
            i0.ɵɵadvance();
            i0.ɵɵtextInterpolate1(" ", ctx.buttonLabel(), " ");
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.quickAddOpen() ? 18 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.added() ? 19 : -1);
        } }, dependencies: [PriceComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.card[_ngcontent-%COMP%] { display: block; background: var(--%NS%c-surface); border-radius: var(--%NS%radius);\n        overflow: visible; }\n.frame[_ngcontent-%COMP%] { position: relative; border-radius: var(--%NS%radius); overflow: hidden;\n         transition: box-shadow 160ms var(--%NS%ease); }\n.frame[_ngcontent-%COMP%]:hover { box-shadow: var(--%NS%shadow); }\n\n.link[_ngcontent-%COMP%] { display: block; color: inherit; text-decoration: none; }\n\n.media[_ngcontent-%COMP%] { position: relative; margin: 0; background: var(--%NS%c-surface-sunk); }\n.media[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { aspect-ratio: 3 / 4; object-fit: cover; width: 100%; height: auto; }\n\n.badge[_ngcontent-%COMP%] { position: absolute; inset-block-start: var(--%NS%s-2); inset-inline-start: var(--%NS%s-2);\n         background: var(--%NS%c-accent); color: #fff; font-size: var(--%NS%t-xs);\n         font-weight: var(--%NS%w-medium); padding: 2px var(--%NS%s-2);\n         border-radius: var(--%NS%radius-sm); letter-spacing: 0.02em; }\n\n.body[_ngcontent-%COMP%] { padding: var(--%NS%s-3); display: grid; gap: var(--%NS%s-2); }\n.brand[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); font-weight: var(--%NS%w-medium); color: var(--%NS%c-ink-soft);\n         text-transform: uppercase; letter-spacing: 0.04em; }\n.name[_ngcontent-%COMP%]  { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-regular); color: var(--%NS%c-ink);\n         \n         display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;\n         overflow: hidden; min-height: 2.6em; }\n\n.swatches[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-1); align-items: center; }\n.swatches[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { width: 14px; height: 14px; border-radius: 50%;\n               border: 1px solid var(--%NS%c-border-strong); }\n.swatches[_ngcontent-%COMP%]   .more[_ngcontent-%COMP%] { width: auto; height: auto; border: 0; font-size: var(--%NS%t-xs);\n                  color: var(--%NS%c-ink-muted); }\n\n.rating[_ngcontent-%COMP%] { display: flex; align-items: center; gap: 2px; font-size: var(--%NS%t-xs);\n          color: var(--%NS%c-ink-soft); }\n.star[_ngcontent-%COMP%] { color: var(--%NS%c-urgent); }\n.count[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------------[_ngcontent-%COMP%]   wishlist\n.wishlist-btn[_ngcontent-%COMP%] { position: absolute; inset-block-start: var(--%NS%s-2); inset-inline-end: var(--%NS%s-2);\n                width: 30px; height: 30px; display: grid; place-items: center;\n                background: var(--%NS%c-surface); border: 0; border-radius: 50%;\n                font-size: var(--%NS%t-base); line-height: 1; color: var(--%NS%c-ink-soft);\n                cursor: pointer; box-shadow: var(--%NS%shadow-sm); }\n.wishlist-btn[_ngcontent-%COMP%]:hover { color: var(--%NS%c-accent); }\n.wishlist-btn.on[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------------[_ngcontent-%COMP%]   quick[_ngcontent-%COMP%]   add\n.quick-add[_ngcontent-%COMP%] { position: relative; padding: 0 var(--%NS%s-3) var(--%NS%s-3); }\n.card[_ngcontent-%COMP%]:not(.list)   .quick-add[_ngcontent-%COMP%] { padding-top: var(--%NS%s-2); }\n\n.add-btn[_ngcontent-%COMP%] { width: 100%; border: 1px solid var(--%NS%c-border-strong); background: var(--%NS%c-surface);\n           color: var(--%NS%c-ink); cursor: pointer; padding: var(--%NS%s-2) var(--%NS%s-3);\n           font-size: var(--%NS%t-xs); text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.add-btn[_ngcontent-%COMP%]:hover:not(:disabled) { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent); }\n.add-btn[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }\n\n.popover[_ngcontent-%COMP%] { position: absolute; top: calc(100% + var(--%NS%s-2)); inset-inline: var(--%NS%s-3); z-index: 20;\n           background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n           box-shadow: var(--%NS%shadow); padding: var(--%NS%s-3); display: grid; gap: var(--%NS%s-3); }\n.state[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); text-align: center; padding: var(--%NS%s-2) 0; }\n.state.error[_ngcontent-%COMP%] { color: var(--%NS%c-urgent); }\n\n.picker[_ngcontent-%COMP%] { border: 0; padding: 0; margin: 0; display: grid; gap: var(--%NS%s-2); }\n.picker[_ngcontent-%COMP%]   legend[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n                 letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft); padding: 0; }\n.chips[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-1); }\n.chip[_ngcontent-%COMP%] { position: relative; cursor: pointer; }\n.chip[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { position: absolute; opacity: 0; inset: 0; cursor: pointer; }\n.chip[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { display: grid; place-items: center; min-width: 36px; padding: var(--%NS%s-1) var(--%NS%s-2);\n             border: 1px solid var(--%NS%c-border-strong); font-size: var(--%NS%t-xs); }\n.chip[_ngcontent-%COMP%]:hover   span[_ngcontent-%COMP%] { border-color: var(--%NS%c-ink); }\n.chip.selected[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { border-color: var(--%NS%c-accent); color: var(--%NS%c-accent);\n                      box-shadow: inset 0 0 0 1px var(--%NS%c-accent); }\n.chip.out[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); border-style: dashed;\n                 background: repeating-linear-gradient(135deg, transparent 0 5px,\n                             var(--%NS%c-surface-deep) 5px 6px); cursor: not-allowed; }\n.chip[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:focus-visible    + span[_ngcontent-%COMP%] { outline: 2px solid var(--%NS%c-accent); outline-offset: 2px; }\n\n.btn[_ngcontent-%COMP%] { border: 0; cursor: pointer; padding: var(--%NS%s-2) var(--%NS%s-3);\n       font-size: var(--%NS%t-xs); text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }\n.primary[_ngcontent-%COMP%] { background: var(--%NS%c-accent); color: #fff; }\n.primary[_ngcontent-%COMP%]:hover:not(:disabled) { background: var(--%NS%c-accent-hover); }\n.primary[_ngcontent-%COMP%]:disabled { opacity: 0.5; cursor: default; }\n\n.confirm[_ngcontent-%COMP%] { margin-top: var(--%NS%s-2); font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }\n.confirm[_ngcontent-%COMP%]   a[_ngcontent-%COMP%] { color: var(--%NS%c-accent); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   list[_ngcontent-%COMP%]   view\n//[_ngcontent-%COMP%]   A[_ngcontent-%COMP%]   horizontal[_ngcontent-%COMP%]   row[_ngcontent-%COMP%]:   image[_ngcontent-%COMP%]   fixed-width[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   left[_ngcontent-%COMP%], everything[_ngcontent-%COMP%]   else[_ngcontent-%COMP%]   flowing\n//[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   right[_ngcontent-%COMP%], so[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   longer[_ngcontent-%COMP%]   name[_ngcontent-%COMP%]   or[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   wider[_ngcontent-%COMP%]   price[_ngcontent-%COMP%]   range[_ngcontent-%COMP%]   never[_ngcontent-%COMP%]   fights[_ngcontent-%COMP%]   the\n//[_ngcontent-%COMP%]   photo[_ngcontent-%COMP%]   for[_ngcontent-%COMP%]   space[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   way[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   narrow[_ngcontent-%COMP%]   grid[_ngcontent-%COMP%]   tile[_ngcontent-%COMP%]   would.\n.card.list[_ngcontent-%COMP%] { display: flex; align-items: stretch; border: 1px solid var(--%NS%c-border); }\n.card.list[_ngcontent-%COMP%]   .frame[_ngcontent-%COMP%] { display: flex; flex: 1; min-width: 0; }\n.card.list[_ngcontent-%COMP%]   .link[_ngcontent-%COMP%] { display: flex; flex: 1; min-width: 0; }\n.card.list[_ngcontent-%COMP%]   .media[_ngcontent-%COMP%] { flex: 0 0 120px; }\n.card.list[_ngcontent-%COMP%]   .media[_ngcontent-%COMP%]   img[_ngcontent-%COMP%] { aspect-ratio: 3 / 4; height: 100%; }\n.card.list[_ngcontent-%COMP%]   .body[_ngcontent-%COMP%] { flex: 1; min-width: 0; align-content: start; }\n.card.list[_ngcontent-%COMP%]   .name[_ngcontent-%COMP%] { -webkit-line-clamp: 1; min-height: 0; }\n.card.list[_ngcontent-%COMP%]   .wishlist-btn[_ngcontent-%COMP%] { position: static; margin: var(--%NS%s-3) var(--%NS%s-3) 0 0;\n                            align-self: flex-start; box-shadow: none; border: 1px solid var(--%NS%c-border); }\n.card.list[_ngcontent-%COMP%]   .quick-add[_ngcontent-%COMP%] { flex: 0 0 180px; padding: var(--%NS%s-3); align-self: center; }\n.card.list[_ngcontent-%COMP%]   .popover[_ngcontent-%COMP%] { inset-inline: auto; inset-inline-end: 0; width: 220px; }\n\n@media (min-width: 600px) {\n  .card.list[_ngcontent-%COMP%]   .media[_ngcontent-%COMP%] { flex-basis: 160px; }\n}"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ProductCardComponent, [{
        type: Component,
        args: [{ selector: 'app-product-card', changeDetection: ChangeDetectionStrategy.OnPush, imports: [PriceComponent], template: "<div class=\"card\" [class.list]=\"layout() === 'list'\">\n  <div class=\"frame\">\n    <a class=\"link\" [href]=\"href()\">\n      <figure class=\"media\">\n        <img [src]=\"product().imageUrl\" [alt]=\"product().name\"\n             width=\"360\" height=\"480\" loading=\"lazy\" decoding=\"async\">\n        @if (product().badge; as badge) {\n          <span class=\"badge\">{{ badge }}</span>\n        }\n      </figure>\n\n      <div class=\"body\">\n        @if (product().brand; as brand) {\n          <p class=\"brand\">{{ brand }}</p>\n        }\n        <h3 class=\"name\">{{ product().name }}</h3>\n\n        <app-price [range]=\"product().price\" />\n\n        @if (product().swatches.length > 1) {\n          <ul class=\"swatches\" [attr.aria-label]=\"product().swatches.length + ' colours available'\">\n            @for (swatch of product().swatches.slice(0, 5); track swatch) {\n              <li [style.background]=\"swatch\"></li>\n            }\n            @if (product().swatches.length > 5) {\n              <li class=\"more\">+{{ product().swatches.length - 5 }}</li>\n            }\n          </ul>\n        }\n\n        @if (product().rating; as rating) {\n          <p class=\"rating\">\n            <span class=\"star\" aria-hidden=\"true\">\u2605</span>{{ rating }}\n            <span class=\"count\">({{ product().reviewCount }})</span>\n          </p>\n        }\n      </div>\n    </a>\n\n    <button type=\"button\" class=\"wishlist-btn\" [class.on]=\"saved()\"\n            [attr.aria-pressed]=\"saved()\"\n            [attr.aria-label]=\"saved() ? 'Remove from wishlist' : 'Save to wishlist'\"\n            (click)=\"toggleWishlist($event)\">\n      {{ saved() ? '\u2665' : '\u2661' }}\n    </button>\n  </div>\n\n  <div class=\"quick-add\">\n    <button type=\"button\" class=\"add-btn\" [disabled]=\"adding() || quickAddLoading()\"\n            (click)=\"onAddToBag($event)\">\n      {{ buttonLabel() }}\n    </button>\n\n    @if (quickAddOpen()) {\n      <div class=\"popover\" role=\"dialog\" [attr.aria-label]=\"'Add ' + product().name + ' to bag'\">\n        @if (quickAddLoading()) {\n          <p class=\"state\">Loading options\u2026</p>\n        } @else if (quickAddError(); as message) {\n          <p class=\"state error\">{{ message }}</p>\n        } @else {\n          @for (axis of axes(); track axis.code) {\n            <fieldset class=\"picker\">\n              <legend>{{ label(axis.code) }}</legend>\n              <div class=\"chips\">\n                @for (option of axis.options; track option.value) {\n                  <label class=\"chip\" [class.selected]=\"chosen()[axis.code] === option.value\"\n                         [class.out]=\"!option.inStock\">\n                    <input type=\"radio\" [name]=\"axis.code + '-' + product().code\" [value]=\"option.value\"\n                           [disabled]=\"!option.inStock\"\n                           [checked]=\"chosen()[axis.code] === option.value\"\n                           (change)=\"choose(axis.code, option.value)\">\n                    <span>{{ label(option.value) }}</span>\n                  </label>\n                }\n              </div>\n            </fieldset>\n          }\n\n          <button type=\"button\" class=\"btn primary\" [disabled]=\"!selectedVariant()?.inStock || adding()\"\n                  (click)=\"confirmAdd($event)\">\n            {{ selectedVariant() ? 'Add to bag' : prompt() }}\n          </button>\n        }\n      </div>\n    }\n\n    <!-- Confirmed here rather than by navigating to the bag: a shopper still\n         browsing the grid should not be pulled off it. Same wording as the\n         product page's own confirmation. -->\n    @if (added()) {\n      <p class=\"confirm\" role=\"status\">\n        Added to your bag. <a [href]=\"cartHref()\">View bag</a>\n      </p>\n    }\n  </div>\n</div>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.card { display: block; background: var(--c-surface); border-radius: var(--radius);\n        overflow: visible; }\n.frame { position: relative; border-radius: var(--radius); overflow: hidden;\n         transition: box-shadow 160ms var(--ease); }\n.frame:hover { box-shadow: var(--shadow); }\n\n.link { display: block; color: inherit; text-decoration: none; }\n\n.media { position: relative; margin: 0; background: var(--c-surface-sunk); }\n.media img { aspect-ratio: 3 / 4; object-fit: cover; width: 100%; height: auto; }\n\n.badge { position: absolute; inset-block-start: var(--s-2); inset-inline-start: var(--s-2);\n         background: var(--c-accent); color: #fff; font-size: var(--t-xs);\n         font-weight: var(--w-medium); padding: 2px var(--s-2);\n         border-radius: var(--radius-sm); letter-spacing: 0.02em; }\n\n.body { padding: var(--s-3); display: grid; gap: var(--s-2); }\n.brand { font-size: var(--t-xs); font-weight: var(--w-medium); color: var(--c-ink-soft);\n         text-transform: uppercase; letter-spacing: 0.04em; }\n.name  { font-size: var(--t-sm); font-weight: var(--w-regular); color: var(--c-ink);\n         /* Two lines then ellipsis: uneven tile heights make a grid look broken. */\n         display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;\n         overflow: hidden; min-height: 2.6em; }\n\n.swatches { display: flex; gap: var(--s-1); align-items: center; }\n.swatches li { width: 14px; height: 14px; border-radius: 50%;\n               border: 1px solid var(--c-border-strong); }\n.swatches .more { width: auto; height: auto; border: 0; font-size: var(--t-xs);\n                  color: var(--c-ink-muted); }\n\n.rating { display: flex; align-items: center; gap: 2px; font-size: var(--t-xs);\n          color: var(--c-ink-soft); }\n.star { color: var(--c-urgent); }\n.count { color: var(--c-ink-muted); }\n\n// -------------------------------------------------------------- wishlist\n.wishlist-btn { position: absolute; inset-block-start: var(--s-2); inset-inline-end: var(--s-2);\n                width: 30px; height: 30px; display: grid; place-items: center;\n                background: var(--c-surface); border: 0; border-radius: 50%;\n                font-size: var(--t-base); line-height: 1; color: var(--c-ink-soft);\n                cursor: pointer; box-shadow: var(--shadow-sm); }\n.wishlist-btn:hover { color: var(--c-accent); }\n.wishlist-btn.on { color: var(--c-accent); }\n\n// -------------------------------------------------------------- quick add\n.quick-add { position: relative; padding: 0 var(--s-3) var(--s-3); }\n.card:not(.list) .quick-add { padding-top: var(--s-2); }\n\n.add-btn { width: 100%; border: 1px solid var(--c-border-strong); background: var(--c-surface);\n           color: var(--c-ink); cursor: pointer; padding: var(--s-2) var(--s-3);\n           font-size: var(--t-xs); text-transform: uppercase; letter-spacing: var(--track-wide); }\n.add-btn:hover:not(:disabled) { border-color: var(--c-accent); color: var(--c-accent); }\n.add-btn:disabled { opacity: 0.6; cursor: default; }\n\n.popover { position: absolute; top: calc(100% + var(--s-2)); inset-inline: var(--s-3); z-index: 20;\n           background: var(--c-surface); border: 1px solid var(--c-border);\n           box-shadow: var(--shadow); padding: var(--s-3); display: grid; gap: var(--s-3); }\n.state { font-size: var(--t-xs); color: var(--c-ink-muted); text-align: center; padding: var(--s-2) 0; }\n.state.error { color: var(--c-urgent); }\n\n.picker { border: 0; padding: 0; margin: 0; display: grid; gap: var(--s-2); }\n.picker legend { font-size: var(--t-xs); text-transform: uppercase;\n                 letter-spacing: var(--track-wide); color: var(--c-ink-soft); padding: 0; }\n.chips { display: flex; flex-wrap: wrap; gap: var(--s-1); }\n.chip { position: relative; cursor: pointer; }\n.chip input { position: absolute; opacity: 0; inset: 0; cursor: pointer; }\n.chip span { display: grid; place-items: center; min-width: 36px; padding: var(--s-1) var(--s-2);\n             border: 1px solid var(--c-border-strong); font-size: var(--t-xs); }\n.chip:hover span { border-color: var(--c-ink); }\n.chip.selected span { border-color: var(--c-accent); color: var(--c-accent);\n                      box-shadow: inset 0 0 0 1px var(--c-accent); }\n.chip.out span { color: var(--c-ink-muted); border-style: dashed;\n                 background: repeating-linear-gradient(135deg, transparent 0 5px,\n                             var(--c-surface-deep) 5px 6px); cursor: not-allowed; }\n.chip input:focus-visible + span { outline: 2px solid var(--c-accent); outline-offset: 2px; }\n\n.btn { border: 0; cursor: pointer; padding: var(--s-2) var(--s-3);\n       font-size: var(--t-xs); text-transform: uppercase; letter-spacing: var(--track-wide); }\n.primary { background: var(--c-accent); color: #fff; }\n.primary:hover:not(:disabled) { background: var(--c-accent-hover); }\n.primary:disabled { opacity: 0.5; cursor: default; }\n\n.confirm { margin-top: var(--s-2); font-size: var(--t-xs); color: var(--c-ink-soft); }\n.confirm a { color: var(--c-accent); }\n\n// ------------------------------------------------------------- list view\n// A horizontal row: image fixed-width on the left, everything else flowing\n// to the right, so a longer name or a wider price range never fights the\n// photo for space the way a narrow grid tile would.\n.card.list { display: flex; align-items: stretch; border: 1px solid var(--c-border); }\n.card.list .frame { display: flex; flex: 1; min-width: 0; }\n.card.list .link { display: flex; flex: 1; min-width: 0; }\n.card.list .media { flex: 0 0 120px; }\n.card.list .media img { aspect-ratio: 3 / 4; height: 100%; }\n.card.list .body { flex: 1; min-width: 0; align-content: start; }\n.card.list .name { -webkit-line-clamp: 1; min-height: 0; }\n.card.list .wishlist-btn { position: static; margin: var(--s-3) var(--s-3) 0 0;\n                            align-self: flex-start; box-shadow: none; border: 1px solid var(--c-border); }\n.card.list .quick-add { flex: 0 0 180px; padding: var(--s-3); align-self: center; }\n.card.list .popover { inset-inline: auto; inset-inline-end: 0; width: 220px; }\n\n@media (min-width: 600px) {\n  .card.list .media { flex-basis: 160px; }\n}\n"] }]
    }], null, { product: [{ type: i0.Input, args: [{ isSignal: true, alias: "product", required: true }] }], layout: [{ type: i0.Input, args: [{ isSignal: true, alias: "layout", required: false }] }], onDocumentClick: [{
            type: HostListener,
            args: ['document:click', ['$event']]
        }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(ProductCardComponent, { className: "ProductCardComponent", filePath: "src/app/shared/product-card/product-card.ts", lineNumber: 34 }); })();
