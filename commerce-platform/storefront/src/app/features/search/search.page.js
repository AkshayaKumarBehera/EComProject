import { Component, ChangeDetectionStrategy, inject, signal, computed, effect, viewChild, PLATFORM_ID, DestroyRef } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { ProductCardComponent } from '../../shared/product-card/product-card';
import { StoreContextService } from '../../core/store-context';
import { buildFilterSections, DISCOUNT_PRESETS } from '../../core/facet-order';
import { SearchApi, hitToTile } from './search.api';
import { WishlistStore } from '../wishlist/wishlist.store';
import { AuthStore } from '../user/auth.store';
import * as i0 from "@angular/core";
const _c0 = ["sentinel"];
const _forTrack0 = ($index, $item) => $item.kind === "facet" ? $item.facet.code : $item.kind;
const _forTrack1 = ($index, $item) => $item.code;
function SearchPageComponent_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "h1");
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1("Results for \u201C", ctx_r0.q(), "\u201D");
} }
function SearchPageComponent_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "h1");
    i0.ɵɵtext(1, "Search");
    i0.ɵɵelementEnd();
} }
function SearchPageComponent_Conditional_5_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 5);
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate2("", ctx_r0.total(), " ", ctx_r0.total() === 1 ? "product" : "products");
} }
function SearchPageComponent_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    const _r2 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "p", 6);
    i0.ɵɵtext(1, " Did you mean ");
    i0.ɵɵelementStart(2, "button", 27);
    i0.ɵɵlistener("click", function SearchPageComponent_Conditional_6_Template_button_click_2_listener() { const suggestion_r3 = i0.ɵɵrestoreView(_r2); const ctx_r0 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r0.searchFor(suggestion_r3)); });
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵtext(4, "? ");
    i0.ɵɵelementEnd();
} if (rf & 2) {
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(ctx);
} }
function SearchPageComponent_Conditional_12_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "button", 28);
    i0.ɵɵlistener("click", function SearchPageComponent_Conditional_12_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r4); const ctx_r0 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r0.clearFilters()); });
    i0.ɵɵtext(1);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" Clear ", ctx_r0.activeFilterCount(), " ");
} }
function SearchPageComponent_For_14_Case_0_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 31)(1, "input", 32);
    i0.ɵɵlistener("change", function SearchPageComponent_For_14_Case_0_For_5_Template_input_change_1_listener() { const value_r6 = i0.ɵɵrestoreView(_r5).$implicit; const section_r7 = i0.ɵɵnextContext(2).$implicit; const ctx_r0 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r0.toggleFacet(section_r7.facet.code, value_r6.code)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 33);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(4, "span", 34);
    i0.ɵɵtext(5);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const value_r6 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵproperty("checked", value_r6.selected);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(value_r6.label);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(value_r6.count);
} }
function SearchPageComponent_For_14_Case_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "details", 29)(1, "summary");
    i0.ɵɵtext(2);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 30);
    i0.ɵɵrepeaterCreate(4, SearchPageComponent_For_14_Case_0_For_5_Template, 6, 3, "label", 31, _forTrack1);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const section_r7 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(section_r7.facet.name);
    i0.ɵɵadvance(2);
    i0.ɵɵrepeater(section_r7.facet.values);
} }
function SearchPageComponent_For_14_Case_1_Template(rf, ctx) { if (rf & 1) {
    const _r8 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "details", 29)(1, "summary");
    i0.ɵɵtext(2, "Price");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 35)(4, "div", 36)(5, "label", 37);
    i0.ɵɵtext(6, "Minimum price");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(7, "input", 38, 0);
    i0.ɵɵelementStart(9, "span", 39);
    i0.ɵɵtext(10, "\u2013");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(11, "label", 40);
    i0.ɵɵtext(12, "Maximum price");
    i0.ɵɵelementEnd();
    i0.ɵɵelement(13, "input", 41, 1);
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(15, "button", 42);
    i0.ɵɵlistener("click", function SearchPageComponent_For_14_Case_1_Template_button_click_15_listener() { i0.ɵɵrestoreView(_r8); const priceMinInput_r9 = i0.ɵɵreference(8); const priceMaxInput_r10 = i0.ɵɵreference(14); const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.applyPrice(priceMinInput_r9, priceMaxInput_r10)); });
    i0.ɵɵtext(16, "Apply");
    i0.ɵɵelementEnd()()();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(7);
    i0.ɵɵproperty("value", ctx_r0.priceMin() ?? "");
    i0.ɵɵadvance(6);
    i0.ɵɵproperty("value", ctx_r0.priceMax() ?? "");
} }
function SearchPageComponent_For_14_Case_2_For_5_Template(rf, ctx) { if (rf & 1) {
    const _r11 = i0.ɵɵgetCurrentView();
    i0.ɵɵelementStart(0, "label", 31)(1, "input", 43);
    i0.ɵɵlistener("change", function SearchPageComponent_For_14_Case_2_For_5_Template_input_change_1_listener() { const preset_r12 = i0.ɵɵrestoreView(_r11).$implicit; const ctx_r0 = i0.ɵɵnextContext(3); return i0.ɵɵresetView(ctx_r0.setDiscount(preset_r12)); });
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(2, "span", 33);
    i0.ɵɵtext(3);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const preset_r12 = ctx.$implicit;
    const ctx_r0 = i0.ɵɵnextContext(3);
    i0.ɵɵadvance();
    i0.ɵɵproperty("checked", ctx_r0.minDiscountPercent() === preset_r12);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", preset_r12, "% and above");
} }
function SearchPageComponent_For_14_Case_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "details", 29)(1, "summary");
    i0.ɵɵtext(2, "Discount");
    i0.ɵɵelementEnd();
    i0.ɵɵelementStart(3, "div", 30);
    i0.ɵɵrepeaterCreate(4, SearchPageComponent_For_14_Case_2_For_5_Template, 4, 2, "label", 31, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd()();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(4);
    i0.ɵɵrepeater(ctx_r0.discountPresets);
} }
function SearchPageComponent_For_14_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, SearchPageComponent_For_14_Case_0_Template, 6, 1, "details", 29)(1, SearchPageComponent_For_14_Case_1_Template, 17, 2, "details", 29)(2, SearchPageComponent_For_14_Case_2_Template, 6, 0, "details", 29);
} if (rf & 2) {
    let tmp_10_0;
    const section_r7 = ctx.$implicit;
    i0.ɵɵconditional((tmp_10_0 = section_r7.kind) === "facet" ? 0 : tmp_10_0 === "price" ? 1 : tmp_10_0 === "discount" ? 2 : -1);
} }
function SearchPageComponent_Conditional_37_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "li", 44);
} }
function SearchPageComponent_Conditional_37_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 25);
    i0.ɵɵrepeaterCreate(1, SearchPageComponent_Conditional_37_For_2_Template, 1, 0, "li", 44, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r0.skeletons);
} }
function SearchPageComponent_Conditional_38_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 26);
    i0.ɵɵtext(1, "Search is unavailable just now. Please try again in a moment.");
    i0.ɵɵelementEnd();
} }
function SearchPageComponent_Conditional_39_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    const _r13 = i0.ɵɵgetCurrentView();
    i0.ɵɵtext(0, " Nothing matches those filters. ");
    i0.ɵɵelementStart(1, "button", 27);
    i0.ɵɵlistener("click", function SearchPageComponent_Conditional_39_Conditional_1_Template_button_click_1_listener() { i0.ɵɵrestoreView(_r13); const ctx_r0 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r0.clearFilters()); });
    i0.ɵɵtext(2, "Clear them");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3, " and try again. ");
} }
function SearchPageComponent_Conditional_39_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0);
    i0.ɵɵelementStart(1, "em");
    i0.ɵɵtext(2, "kurta");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(3, " rather than ");
    i0.ɵɵelementStart(4, "em");
    i0.ɵɵtext(5, "cotton kurta set");
    i0.ɵɵelementEnd();
    i0.ɵɵtext(6, ". ");
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵtextInterpolate1(" We could not find anything for \u201C", ctx_r0.q(), "\u201D. Try a shorter word \u2014 ");
} }
function SearchPageComponent_Conditional_39_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵtext(0, " Type something in the search box above to begin. ");
} }
function SearchPageComponent_Conditional_39_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 26);
    i0.ɵɵconditionalCreate(1, SearchPageComponent_Conditional_39_Conditional_1_Template, 4, 0)(2, SearchPageComponent_Conditional_39_Conditional_2_Template, 7, 1)(3, SearchPageComponent_Conditional_39_Conditional_3_Template, 1, 0);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r0.activeFilterCount() > 0 ? 1 : ctx_r0.q() ? 2 : 3);
} }
function SearchPageComponent_Conditional_40_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "li");
    i0.ɵɵelement(1, "app-product-card", 46);
    i0.ɵɵelementEnd();
} if (rf & 2) {
    const product_r14 = ctx.$implicit;
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵproperty("product", product_r14)("layout", ctx_r0.layout());
} }
function SearchPageComponent_Conditional_40_Conditional_3_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "p", 48);
    i0.ɵɵtext(1, "Loading more\u2026");
    i0.ɵɵelementEnd();
} }
function SearchPageComponent_Conditional_40_Conditional_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelement(0, "div", 47, 2);
    i0.ɵɵconditionalCreate(2, SearchPageComponent_Conditional_40_Conditional_3_Conditional_2_Template, 2, 0, "p", 48);
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r0.loadingMore() ? 2 : -1);
} }
function SearchPageComponent_Conditional_40_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵelementStart(0, "ul", 45);
    i0.ɵɵrepeaterCreate(1, SearchPageComponent_Conditional_40_For_2_Template, 2, 2, "li", null, _forTrack1);
    i0.ɵɵelementEnd();
    i0.ɵɵconditionalCreate(3, SearchPageComponent_Conditional_40_Conditional_3_Template, 3, 1);
} if (rf & 2) {
    const ctx_r0 = i0.ɵɵnextContext();
    i0.ɵɵclassProp("list", ctx_r0.layout() === "list");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r0.hits());
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(ctx_r0.hasMore() ? 3 : -1);
} }
/** How many results one fetch loads, whether the first screen or a scroll-triggered one. */
const PAGE_SIZE = 20;
/**
 * Search results.
 *
 * <p>The query, the sort and every ticked facet live in the URL rather than in
 * component state. A result page is the most shared page on a shop after the
 * product itself — "look at these" is a link, not a description — and state held
 * in the component survives neither the paste nor the back button. It also means
 * the server renders exactly what the link asks for.
 *
 * <p>Server-rendered for the same reason the product page is: this is a real
 * landing page for a customer following someone else's link, and it has to
 * arrive with results in it rather than a spinner.
 */
export class SearchPageComponent {
    /** Everything the server needs is a parameter; nothing else belongs in a search URL. */
    static RESERVED = new Set(['q', 'sort', 'page', 'size', 'priceMin', 'priceMax', 'minDiscountPercent']);
    /**
     * Parameters that ride along on a shared link without meaning anything here.
     *
     * <p>The server already disregards what it does not recognise, so forwarding
     * these would not break a search. The damage is on this side: counted as
     * filters they make the page offer to "Clear 1" filter the customer never
     * set, and turn an empty result into "nothing matches those filters" when the
     * real answer is that the search term found nothing.
     */
    static TRACKING = /^(utm_|gclid|fbclid|mc_cid|mc_eid|ref$|igshid)/i;
    api = inject(SearchApi);
    route = inject(ActivatedRoute);
    router = inject(Router);
    context = inject(StoreContextService);
    wishlist = inject(WishlistStore);
    auth = inject(AuthStore);
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    params = toSignal(this.route.queryParamMap, { requireSync: true });
    q = computed(() => this.params().get('q') ?? '', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "q" }] : /* istanbul ignore next */ []));
    sort = computed(() => this.params().get('sort') ?? 'relevance', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "sort" }] : /* istanbul ignore next */ []));
    priceMin = computed(() => this.numberParam('priceMin'), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "priceMin" }] : /* istanbul ignore next */ []));
    priceMax = computed(() => this.numberParam('priceMax'), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "priceMax" }] : /* istanbul ignore next */ []));
    minDiscountPercent = computed(() => this.numberParam('minDiscountPercent'), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "minDiscountPercent" }] : /* istanbul ignore next */ []));
    discountPresets = DISCOUNT_PRESETS;
    numberParam(key) {
        const raw = this.params().get(key);
        if (!raw)
            return null;
        const n = Number(raw);
        return Number.isFinite(n) ? n : null;
    }
    /**
     * Ticked facets, read straight off the URL.
     *
     * <p>Anything left after the reserved and tracking keys is treated as a facet
     * selection. The server ignores codes it does not know, so an unrecognised one
     * costs a harmless parameter rather than an error.
     */
    filters = computed(() => {
        const map = this.params();
        const filters = {};
        for (const key of map.keys) {
            if (SearchPageComponent.RESERVED.has(key))
                continue;
            if (SearchPageComponent.TRACKING.test(key))
                continue;
            const values = (map.get(key) ?? '').split(',').map(v => v.trim()).filter(Boolean);
            if (values.length)
                filters[key] = values;
        }
        return filters;
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "filters" }] : /* istanbul ignore next */ []));
    hits = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "hits" }] : /* istanbul ignore next */ []));
    facets = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "facets" }] : /* istanbul ignore next */ []));
    total = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "total" }] : /* istanbul ignore next */ []));
    didYouMean = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "didYouMean" }] : /* istanbul ignore next */ []));
    /** The first, replacing fetch — shows the skeleton grid. */
    loading = signal(true, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loading" }] : /* istanbul ignore next */ []));
    /** A scroll-triggered fetch appending more — shows a small inline spinner instead. */
    loadingMore = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loadingMore" }] : /* istanbul ignore next */ []));
    failed = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "failed" }] : /* istanbul ignore next */ []));
    skeletons = Array.from({ length: 8 }, (_, i) => i);
    /** How many pages of PAGE_SIZE have been loaded so far; the next scroll fetches this one. */
    nextPage = 0;
    /** More to fetch as long as fewer hits are loaded than the result actually has. */
    hasMore = computed(() => this.hits().length < (this.total() ?? 0), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "hasMore" }] : /* istanbul ignore next */ []));
    /** Grid by default; not carried in the URL — a shared search link is about
     *  what was found, not how the sender happened to be looking at it. */
    layout = signal('grid', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "layout" }] : /* istanbul ignore next */ []));
    activeFilterCount = computed(() => Object.values(this.filters()).reduce((total, values) => total + values.length, 0)
        + (this.priceMin() != null || this.priceMax() != null ? 1 : 0)
        + (this.minDiscountPercent() != null ? 1 : 0), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeFilterCount" }] : /* istanbul ignore next */ []));
    filterSections = computed(() => buildFilterSections(this.facets()), /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "filterSections" }] : /* istanbul ignore next */ []));
    /** Rendered only while there is more to load; an IntersectionObserver on it
     *  is what turns scrolling into the next fetch, with no button to click. */
    sentinel = viewChild('sentinel', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "sentinel" }] : /* istanbul ignore next */ []));
    observer = null;
    constructor() {
        // Re-runs on any URL change: a new query, a different sort, or a ticked
        // facet — all of it is the URL's to own, and every one of them starts a
        // fresh result set rather than continuing the old one.
        effect(() => {
            void this.load(this.currentRequest(), true);
        });
        // Drives the wishlist heart on every card; a signed-out shopper has
        // nothing to load, and the heart just stays unfilled for them.
        if (this.auth.isSignedIn())
            void this.wishlist.loadDefault();
        // Browser-only: there is no scrolling during a server render, and an
        // observer with nothing to disconnect from would hold the renderer open.
        if (this.isBrowser) {
            effect(() => {
                const el = this.sentinel()?.nativeElement;
                this.observer?.disconnect();
                this.observer = null;
                if (!el)
                    return;
                // A generous margin starts the fetch while the sentinel is still well
                // below the fold, so the next screen of results is usually already
                // there by the time scrolling reaches where they would have been.
                this.observer = new IntersectionObserver(entries => { if (entries[0]?.isIntersecting)
                    this.loadMore(); }, { rootMargin: '600px' });
                this.observer.observe(el);
            });
            inject(DestroyRef).onDestroy(() => this.observer?.disconnect());
        }
    }
    /** Every signal a fetch depends on, read together so an effect and a
     *  scroll-triggered reload always build the identical request. */
    currentRequest() {
        return {
            q: this.q(), sort: this.sort(), filters: this.filters(),
            priceMin: this.priceMin() ?? undefined, priceMax: this.priceMax() ?? undefined,
            minDiscountPercent: this.minDiscountPercent() ?? undefined,
        };
    }
    async load(request, replace) {
        if (replace) {
            this.loading.set(true);
            this.nextPage = 0;
        }
        else
            this.loadingMore.set(true);
        this.failed.set(false);
        try {
            const results = await this.api.search({ ...request, page: this.nextPage, size: PAGE_SIZE });
            const tiles = results.hits.map(hit => this.toTile(hit));
            this.hits.set(replace ? tiles : [...this.hits(), ...tiles]);
            this.facets.set(results.facets);
            this.total.set(results.totalHits);
            this.didYouMean.set(results.didYouMean);
            this.nextPage = results.page + 1;
        }
        catch {
            this.failed.set(true);
            if (replace)
                this.hits.set([]);
        }
        finally {
            if (replace)
                this.loading.set(false);
            else
                this.loadingMore.set(false);
        }
    }
    /** Fetches the next screen of results; the sentinel's observer is the only caller. */
    loadMore() {
        if (this.loading() || this.loadingMore() || !this.hasMore())
            return;
        void this.load(this.currentRequest(), false);
    }
    setLayout(layout) {
        this.layout.set(layout);
    }
    changeSort(event) {
        this.go({ sort: event.target.value });
    }
    /**
     * Ticks or unticks one facet value.
     *
     * <p>Navigating rather than mutating: the URL is the state, so this is the
     * only way the back button can undo a filter.
     */
    toggleFacet(attributeCode, valueCode) {
        const current = this.filters()[attributeCode] ?? [];
        const next = current.includes(valueCode)
            ? current.filter(value => value !== valueCode)
            : [...current, valueCode];
        this.go({ [attributeCode]: next.length ? next.join(',') : null });
    }
    clearFilters() {
        const cleared = {};
        for (const code of Object.keys(this.filters()))
            cleared[code] = null;
        this.go({ ...cleared, priceMin: null, priceMax: null, minDiscountPercent: null });
    }
    applyPrice(minInput, maxInput) {
        const min = minInput.value.trim();
        const max = maxInput.value.trim();
        this.go({ priceMin: min || null, priceMax: max || null });
    }
    setDiscount(percent) {
        // Picking the same band again clears it — a radio group with no way to
        // deselect traps a shopper who only meant to see what it looked like.
        this.go({ minDiscountPercent: this.minDiscountPercent() === percent ? null : String(percent) });
    }
    /** Searches for the suggestion, which is a product name rather than a spelling fix. */
    searchFor(term) {
        const cleared = {};
        for (const code of Object.keys(this.filters()))
            cleared[code] = null;
        this.go({ ...cleared, q: term });
    }
    go(changes) {
        void this.router.navigate([], {
            relativeTo: this.route,
            queryParams: changes,
            queryParamsHandling: 'merge',
        });
    }
    /** Maps an index hit onto the tile the shared card renders. */
    toTile(hit) {
        return hitToTile(hit, this.context.currency());
    }
    static ɵfac = function SearchPageComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SearchPageComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SearchPageComponent, selectors: [["app-search-page"]], viewQuery: function SearchPageComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.sentinel, _c0, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance();
        } }, decls: 42, vars: 12, consts: [["priceMinInput", ""], ["priceMaxInput", ""], ["sentinel", ""], ["id", "main", 1, "container"], [1, "head"], [1, "found"], [1, "suggestion"], [1, "layout"], ["aria-labelledby", "filters-h", 1, "filters"], [1, "filters-head"], ["id", "filters-h"], ["type", "button", 1, "clear"], [1, "results"], [1, "toolbar"], ["role", "group", "aria-label", "Layout", 1, "view-toggle"], ["type", "button", "aria-label", "Grid view", 3, "click"], ["type", "button", "aria-label", "List view", 3, "click"], ["for", "sort"], ["id", "sort", 3, "change", "value"], ["value", "relevance"], ["value", "price_asc"], ["value", "price_desc"], ["value", "rating"], ["value", "newest"], ["value", "name"], ["aria-hidden", "true", 1, "grid"], [1, "empty"], ["type", "button", 1, "link", 3, "click"], ["type", "button", 1, "clear", 3, "click"], [1, "filter-section"], [1, "filter-body"], [1, "value"], ["type", "checkbox", 3, "change", "checked"], [1, "value-label"], [1, "value-count"], [1, "filter-body", "price-body"], [1, "price-inputs"], ["for", "price-min", 1, "visually-hidden"], ["id", "price-min", "type", "number", "min", "0", "placeholder", "Min", 3, "value"], ["aria-hidden", "true"], ["for", "price-max", 1, "visually-hidden"], ["id", "price-max", "type", "number", "min", "0", "placeholder", "Max", 3, "value"], ["type", "button", 1, "apply", 3, "click"], ["type", "radio", "name", "discount", 3, "change", "checked"], [1, "skeleton"], [1, "grid"], [3, "product", "layout"], ["aria-hidden", "true", 1, "sentinel"], ["role", "status", 1, "loading-more"]], template: function SearchPageComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵelement(0, "app-site-header");
            i0.ɵɵelementStart(1, "main", 3)(2, "header", 4);
            i0.ɵɵconditionalCreate(3, SearchPageComponent_Conditional_3_Template, 2, 1, "h1")(4, SearchPageComponent_Conditional_4_Template, 2, 0, "h1");
            i0.ɵɵconditionalCreate(5, SearchPageComponent_Conditional_5_Template, 2, 2, "p", 5);
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(6, SearchPageComponent_Conditional_6_Template, 5, 1, "p", 6);
            i0.ɵɵelementStart(7, "div", 7)(8, "aside", 8)(9, "div", 9)(10, "h2", 10);
            i0.ɵɵtext(11, "Filters");
            i0.ɵɵelementEnd();
            i0.ɵɵconditionalCreate(12, SearchPageComponent_Conditional_12_Template, 2, 1, "button", 11);
            i0.ɵɵelementEnd();
            i0.ɵɵrepeaterCreate(13, SearchPageComponent_For_14_Template, 3, 1, null, null, _forTrack0);
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(15, "div", 12)(16, "div", 13)(17, "div", 14)(18, "button", 15);
            i0.ɵɵlistener("click", function SearchPageComponent_Template_button_click_18_listener() { return ctx.setLayout("grid"); });
            i0.ɵɵtext(19, "\u25A6");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(20, "button", 16);
            i0.ɵɵlistener("click", function SearchPageComponent_Template_button_click_20_listener() { return ctx.setLayout("list"); });
            i0.ɵɵtext(21, "\u2630");
            i0.ɵɵelementEnd()();
            i0.ɵɵelementStart(22, "label", 17);
            i0.ɵɵtext(23, "Sort");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(24, "select", 18);
            i0.ɵɵlistener("change", function SearchPageComponent_Template_select_change_24_listener($event) { return ctx.changeSort($event); });
            i0.ɵɵelementStart(25, "option", 19);
            i0.ɵɵtext(26, "Best match");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(27, "option", 20);
            i0.ɵɵtext(28, "Price: low to high");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(29, "option", 21);
            i0.ɵɵtext(30, "Price: high to low");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(31, "option", 22);
            i0.ɵɵtext(32, "Customer rating");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(33, "option", 23);
            i0.ɵɵtext(34, "Newest first");
            i0.ɵɵelementEnd();
            i0.ɵɵelementStart(35, "option", 24);
            i0.ɵɵtext(36, "Name");
            i0.ɵɵelementEnd()()();
            i0.ɵɵconditionalCreate(37, SearchPageComponent_Conditional_37_Template, 3, 0, "ul", 25)(38, SearchPageComponent_Conditional_38_Template, 2, 0, "p", 26)(39, SearchPageComponent_Conditional_39_Template, 4, 1, "p", 26)(40, SearchPageComponent_Conditional_40_Template, 4, 3);
            i0.ɵɵelementEnd()()();
            i0.ɵɵelement(41, "app-site-footer");
        } if (rf & 2) {
            let tmp_2_0;
            i0.ɵɵadvance(3);
            i0.ɵɵconditional(ctx.q() ? 3 : 4);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.total() !== null && !ctx.loading() ? 5 : -1);
            i0.ɵɵadvance();
            i0.ɵɵconditional((tmp_2_0 = ctx.didYouMean()) ? 6 : -1, tmp_2_0);
            i0.ɵɵadvance(6);
            i0.ɵɵconditional(ctx.activeFilterCount() > 0 ? 12 : -1);
            i0.ɵɵadvance();
            i0.ɵɵrepeater(ctx.filterSections());
            i0.ɵɵadvance(5);
            i0.ɵɵclassProp("on", ctx.layout() === "grid");
            i0.ɵɵattribute("aria-pressed", ctx.layout() === "grid");
            i0.ɵɵadvance(2);
            i0.ɵɵclassProp("on", ctx.layout() === "list");
            i0.ɵɵattribute("aria-pressed", ctx.layout() === "list");
            i0.ɵɵadvance(4);
            i0.ɵɵproperty("value", ctx.sort());
            i0.ɵɵadvance(13);
            i0.ɵɵconditional(ctx.loading() ? 37 : ctx.failed() ? 38 : ctx.hits().length === 0 ? 39 : 40);
        } }, dependencies: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n//\n//[_ngcontent-%COMP%]   Deliberately[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   same[_ngcontent-%COMP%]   shelf[_ngcontent-%COMP%], grid[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   facet[_ngcontent-%COMP%]   treatment[_ngcontent-%COMP%]   as[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   category[_ngcontent-%COMP%]   page.\n//[_ngcontent-%COMP%]   A[_ngcontent-%COMP%]   customer[_ngcontent-%COMP%]   who[_ngcontent-%COMP%]   narrows[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   search[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   customer[_ngcontent-%COMP%]   who[_ngcontent-%COMP%]   narrows[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   category[_ngcontent-%COMP%]   are\n//[_ngcontent-%COMP%]   doing[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   same[_ngcontent-%COMP%]   thing[_ngcontent-%COMP%], and[_ngcontent-%COMP%]   giving[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   two[_ngcontent-%COMP%]   pages[_ngcontent-%COMP%]   different[_ngcontent-%COMP%]   controls[_ngcontent-%COMP%]   would[_ngcontent-%COMP%]   be[_ngcontent-%COMP%]   a\n//[_ngcontent-%COMP%]   difference[_ngcontent-%COMP%]   with[_ngcontent-%COMP%]   no[_ngcontent-%COMP%]   meaning[_ngcontent-%COMP%]   behind[_ngcontent-%COMP%]   it.\n\n.head[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-4);\n        padding-block: var(--%NS%s-8) var(--%NS%s-4); }\n.head[_ngcontent-%COMP%]   h1[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-3xl);\n           font-weight: var(--%NS%w-regular); }\n.found[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n\n.suggestion[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-6); font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.link[_ngcontent-%COMP%] { background: none; border: 0; padding: 0; cursor: pointer; font: inherit;\n        color: var(--%NS%c-accent); text-decoration: underline; text-underline-offset: 3px; }\n\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-6); align-items: start;\n          padding-bottom: var(--%NS%s-12); }\n@media (min-width: 900px) { .layout[_ngcontent-%COMP%] { grid-template-columns: 15rem 1fr; } }\n\n//[_ngcontent-%COMP%]   ----------------------------------------------------------------[_ngcontent-%COMP%]   filters\n.filters[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); padding: var(--%NS%s-4) var(--%NS%s-5);\n           border-radius: var(--%NS%radius); align-self: start; }\n.filters-head[_ngcontent-%COMP%] { display: flex; align-items: baseline; justify-content: space-between;\n                gap: var(--%NS%s-3); padding-bottom: var(--%NS%s-3); }\n.filters-head[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-lg);\n                   font-weight: var(--%NS%w-regular); color: var(--%NS%c-ink); }\n.clear[_ngcontent-%COMP%] { background: none; border: 0; cursor: pointer; font: inherit;\n         font-size: var(--%NS%t-xs); color: var(--%NS%c-accent); padding: 0; }\n.clear[_ngcontent-%COMP%]:hover { text-decoration: underline; }\n\n//[_ngcontent-%COMP%]   Collapsed[_ngcontent-%COMP%]   by[_ngcontent-%COMP%]   default[_ngcontent-%COMP%]   \u2014[_ngcontent-%COMP%]   <details[_ngcontent-%COMP%] > gives[_ngcontent-%COMP%]   that[_ngcontent-%COMP%]   for[_ngcontent-%COMP%]   free[_ngcontent-%COMP%], and[_ngcontent-%COMP%]   a[_ngcontent-%COMP%]   native\n//[_ngcontent-%COMP%]   disclosure[_ngcontent-%COMP%]   control[_ngcontent-%COMP%]   keeps[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   panel[_ngcontent-%COMP%]   keyboard-[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   screen-reader-usable\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   any[_ngcontent-%COMP%]   open/close[_ngcontent-%COMP%]   state[_ngcontent-%COMP%]   of[_ngcontent-%COMP%]   our[_ngcontent-%COMP%]   own[_ngcontent-%COMP%]   to[_ngcontent-%COMP%]   track.\n.filter-section[_ngcontent-%COMP%] { border-top: 1px solid var(--%NS%c-border); }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%] { display: flex; align-items: center; justify-content: space-between;\n                          padding-block: var(--%NS%s-3); cursor: pointer; list-style: none;\n                          font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-medium); color: var(--%NS%c-ink); }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::-webkit-details-marker { display: none; }\n.filter-section[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::after { content: \"\u2304\"; color: var(--%NS%c-accent); font-size: var(--%NS%t-base);\n                                 transition: transform 160ms var(--%NS%ease); }\n.filter-section[open][_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]::after { transform: rotate(180deg); }\n.filter-body[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); padding-bottom: var(--%NS%s-4);\n               max-height: 260px; overflow-y: auto; }\n\n.value[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr auto; gap: var(--%NS%s-3);\n         align-items: center; font-size: var(--%NS%t-sm); cursor: pointer;\n         color: var(--%NS%c-ink-soft); }\n.value[_ngcontent-%COMP%]:hover { color: var(--%NS%c-ink); }\n.value[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { accent-color: var(--%NS%c-accent); }\n.value[_ngcontent-%COMP%]:has(input:checked)   .value-label[_ngcontent-%COMP%] { color: var(--%NS%c-ink); font-weight: var(--%NS%w-medium); }\n.value-count[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted);\n               font-variant-numeric: tabular-nums; }\n\n.price-body[_ngcontent-%COMP%] { padding-bottom: var(--%NS%s-4); display: grid; gap: var(--%NS%s-3); }\n.price-inputs[_ngcontent-%COMP%] { display: flex; align-items: center; gap: var(--%NS%s-2); }\n.price-inputs[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { width: 0; flex: 1; padding: var(--%NS%s-2); font-size: var(--%NS%t-sm);\n                       border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n                       background: var(--%NS%c-surface); }\n.price-inputs[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { color: var(--%NS%c-ink-muted); }\n.apply[_ngcontent-%COMP%] { align-self: start; background: var(--%NS%c-ink); color: #fff; border: 0; cursor: pointer;\n         padding: var(--%NS%s-2) var(--%NS%s-4); font-size: var(--%NS%t-xs); text-transform: uppercase;\n         letter-spacing: var(--%NS%track-wide); }\n.apply[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent); }\n\n//[_ngcontent-%COMP%]   ----------------------------------------------------------------[_ngcontent-%COMP%]   results\n.toolbar[_ngcontent-%COMP%] { display: flex; justify-content: flex-end; align-items: center; gap: var(--%NS%s-3);\n           margin-bottom: var(--%NS%s-5); }\n.toolbar[_ngcontent-%COMP%]   label[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.toolbar[_ngcontent-%COMP%]   select[_ngcontent-%COMP%] { padding: var(--%NS%s-2) var(--%NS%s-3); font-size: var(--%NS%t-sm);\n                  border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius);\n                  background: var(--%NS%c-surface); }\n\n.view-toggle[_ngcontent-%COMP%] { display: flex; border: 1px solid var(--%NS%c-border-strong); border-radius: var(--%NS%radius); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%] { width: 32px; height: 32px; display: grid; place-items: center;\n                       background: var(--%NS%c-surface); border: 0; cursor: pointer;\n                       font-size: var(--%NS%t-base); line-height: 1; color: var(--%NS%c-ink-muted); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]    + button[_ngcontent-%COMP%] { border-inline-start: 1px solid var(--%NS%c-border-strong); }\n.view-toggle[_ngcontent-%COMP%]   button.on[_ngcontent-%COMP%] { background: var(--%NS%c-surface-sunk); color: var(--%NS%c-ink); }\n.view-toggle[_ngcontent-%COMP%]   button[_ngcontent-%COMP%]:hover { color: var(--%NS%c-ink); }\n\n.grid[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-5);\n        grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); }\n@media (min-width: 900px) {\n  .grid[_ngcontent-%COMP%] { grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); }\n}\n.grid.list[_ngcontent-%COMP%] { display: grid; grid-template-columns: 1fr; gap: var(--%NS%s-3); }\n.skeleton[_ngcontent-%COMP%] { aspect-ratio: 3 / 4.6; background: var(--%NS%c-surface-deep);\n            border-radius: var(--%NS%radius); }\n\n.empty[_ngcontent-%COMP%] { padding-block: var(--%NS%s-16); text-align: center; color: var(--%NS%c-ink-muted);\n         max-width: 44ch; margin-inline: auto; line-height: 1.7; }\n.empty[_ngcontent-%COMP%]   em[_ngcontent-%COMP%] { font-style: normal; color: var(--%NS%c-ink); }\n\n.sentinel[_ngcontent-%COMP%] { height: 1px; }\n.loading-more[_ngcontent-%COMP%] { text-align: center; padding-block: var(--%NS%s-6); font-size: var(--%NS%t-xs);\n                color: var(--%NS%c-ink-muted); text-transform: uppercase; letter-spacing: var(--%NS%track-wide); }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SearchPageComponent, [{
        type: Component,
        args: [{ selector: 'app-search-page', changeDetection: ChangeDetectionStrategy.OnPush, imports: [SiteHeaderComponent, SiteFooterComponent, ProductCardComponent], template: "<app-site-header />\n\n<main id=\"main\" class=\"container\">\n  <header class=\"head\">\n    @if (q()) {\n      <h1>Results for &ldquo;{{ q() }}&rdquo;</h1>\n    } @else {\n      <h1>Search</h1>\n    }\n    @if (total() !== null && !loading()) {\n      <p class=\"found\">{{ total() }} {{ total() === 1 ? 'product' : 'products' }}</p>\n    }\n  </header>\n\n  <!-- A near miss, offered as a search rather than as a correction: the index\n       returns the closest product name it holds, which is more useful than a\n       guess at what the customer meant to type. -->\n  @if (didYouMean(); as suggestion) {\n    <p class=\"suggestion\">\n      Did you mean\n      <button type=\"button\" class=\"link\" (click)=\"searchFor(suggestion)\">{{ suggestion }}</button>?\n    </p>\n  }\n\n  <div class=\"layout\">\n    <aside class=\"filters\" aria-labelledby=\"filters-h\">\n      <div class=\"filters-head\">\n        <h2 id=\"filters-h\">Filters</h2>\n        @if (activeFilterCount() > 0) {\n          <button type=\"button\" class=\"clear\" (click)=\"clearFilters()\">\n            Clear {{ activeFilterCount() }}\n          </button>\n        }\n      </div>\n\n      @for (section of filterSections(); track section.kind === 'facet' ? section.facet.code : section.kind) {\n        @switch (section.kind) {\n          @case ('facet') {\n            <details class=\"filter-section\">\n              <summary>{{ section.facet.name }}</summary>\n              <div class=\"filter-body\">\n                @for (value of section.facet.values; track value.code) {\n                  <label class=\"value\">\n                    <input type=\"checkbox\" [checked]=\"value.selected\"\n                           (change)=\"toggleFacet(section.facet.code, value.code)\">\n                    <span class=\"value-label\">{{ value.label }}</span>\n                    <!-- The count is the point: it says whether ticking this\n                         is worth doing before the customer ticks it. -->\n                    <span class=\"value-count\">{{ value.count }}</span>\n                  </label>\n                }\n              </div>\n            </details>\n          }\n          @case ('price') {\n            <details class=\"filter-section\">\n              <summary>Price</summary>\n              <div class=\"filter-body price-body\">\n                <div class=\"price-inputs\">\n                  <label class=\"visually-hidden\" for=\"price-min\">Minimum price</label>\n                  <input #priceMinInput id=\"price-min\" type=\"number\" min=\"0\" placeholder=\"Min\"\n                         [value]=\"priceMin() ?? ''\">\n                  <span aria-hidden=\"true\">\u2013</span>\n                  <label class=\"visually-hidden\" for=\"price-max\">Maximum price</label>\n                  <input #priceMaxInput id=\"price-max\" type=\"number\" min=\"0\" placeholder=\"Max\"\n                         [value]=\"priceMax() ?? ''\">\n                </div>\n                <button type=\"button\" class=\"apply\"\n                        (click)=\"applyPrice(priceMinInput, priceMaxInput)\">Apply</button>\n              </div>\n            </details>\n          }\n          @case ('discount') {\n            <details class=\"filter-section\">\n              <summary>Discount</summary>\n              <div class=\"filter-body\">\n                @for (preset of discountPresets; track preset) {\n                  <label class=\"value\">\n                    <input type=\"radio\" name=\"discount\" [checked]=\"minDiscountPercent() === preset\"\n                           (change)=\"setDiscount(preset)\">\n                    <span class=\"value-label\">{{ preset }}% and above</span>\n                  </label>\n                }\n              </div>\n            </details>\n          }\n        }\n      }\n    </aside>\n\n    <div class=\"results\">\n      <div class=\"toolbar\">\n        <div class=\"view-toggle\" role=\"group\" aria-label=\"Layout\">\n          <button type=\"button\" [class.on]=\"layout() === 'grid'\" aria-label=\"Grid view\"\n                  [attr.aria-pressed]=\"layout() === 'grid'\" (click)=\"setLayout('grid')\">\u25A6</button>\n          <button type=\"button\" [class.on]=\"layout() === 'list'\" aria-label=\"List view\"\n                  [attr.aria-pressed]=\"layout() === 'list'\" (click)=\"setLayout('list')\">\u2630</button>\n        </div>\n        <label for=\"sort\">Sort</label>\n        <select id=\"sort\" [value]=\"sort()\" (change)=\"changeSort($event)\">\n          <!-- Relevance leads, and is the default. Sorting a search by newest\n               answers a question nobody asked. -->\n          <option value=\"relevance\">Best match</option>\n          <option value=\"price_asc\">Price: low to high</option>\n          <option value=\"price_desc\">Price: high to low</option>\n          <option value=\"rating\">Customer rating</option>\n          <option value=\"newest\">Newest first</option>\n          <option value=\"name\">Name</option>\n        </select>\n      </div>\n\n      @if (loading()) {\n        <ul class=\"grid\" aria-hidden=\"true\">\n          @for (slot of skeletons; track slot) {\n            <li class=\"skeleton\"></li>\n          }\n        </ul>\n      } @else if (failed()) {\n        <p class=\"empty\">Search is unavailable just now. Please try again in a moment.</p>\n      } @else if (hits().length === 0) {\n        <p class=\"empty\">\n          @if (activeFilterCount() > 0) {\n            Nothing matches those filters.\n            <button type=\"button\" class=\"link\" (click)=\"clearFilters()\">Clear them</button>\n            and try again.\n          } @else if (q()) {\n            We could not find anything for &ldquo;{{ q() }}&rdquo;.\n            Try a shorter word \u2014 <em>kurta</em> rather than <em>cotton kurta set</em>.\n          } @else {\n            Type something in the search box above to begin.\n          }\n        </p>\n      } @else {\n        <ul class=\"grid\" [class.list]=\"layout() === 'list'\">\n          @for (product of hits(); track product.code) {\n            <li><app-product-card [product]=\"product\" [layout]=\"layout()\" /></li>\n          }\n        </ul>\n\n        @if (hasMore()) {\n          <!-- Scrolling this into view is what loads the next screen \u2014 see\n               the IntersectionObserver set up in the component. -->\n          <div #sentinel class=\"sentinel\" aria-hidden=\"true\"></div>\n          @if (loadingMore()) {\n            <p class=\"loading-more\" role=\"status\">Loading more\u2026</p>\n          }\n        }\n      }\n    </div>\n  </div>\n</main>\n\n<app-site-footer />\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n//\n// Deliberately the same shelf, grid and facet treatment as the category page.\n// A customer who narrows a search and a customer who narrows a category are\n// doing the same thing, and giving the two pages different controls would be a\n// difference with no meaning behind it.\n\n.head { display: flex; align-items: baseline; gap: var(--s-4);\n        padding-block: var(--s-8) var(--s-4); }\n.head h1 { font-family: var(--f-display); font-size: var(--t-3xl);\n           font-weight: var(--w-regular); }\n.found { font-size: var(--t-sm); color: var(--c-ink-muted); }\n\n.suggestion { margin-bottom: var(--s-6); font-size: var(--t-sm); color: var(--c-ink-soft); }\n.link { background: none; border: 0; padding: 0; cursor: pointer; font: inherit;\n        color: var(--c-accent); text-decoration: underline; text-underline-offset: 3px; }\n\n.layout { display: grid; gap: var(--s-6); align-items: start;\n          padding-bottom: var(--s-12); }\n@media (min-width: 900px) { .layout { grid-template-columns: 15rem 1fr; } }\n\n// ---------------------------------------------------------------- filters\n.filters { background: var(--c-surface-sunk); padding: var(--s-4) var(--s-5);\n           border-radius: var(--radius); align-self: start; }\n.filters-head { display: flex; align-items: baseline; justify-content: space-between;\n                gap: var(--s-3); padding-bottom: var(--s-3); }\n.filters-head h2 { font-family: var(--f-display); font-size: var(--t-lg);\n                   font-weight: var(--w-regular); color: var(--c-ink); }\n.clear { background: none; border: 0; cursor: pointer; font: inherit;\n         font-size: var(--t-xs); color: var(--c-accent); padding: 0; }\n.clear:hover { text-decoration: underline; }\n\n// Collapsed by default \u2014 <details> gives that for free, and a native\n// disclosure control keeps the panel keyboard- and screen-reader-usable\n// without any open/close state of our own to track.\n.filter-section { border-top: 1px solid var(--c-border); }\n.filter-section summary { display: flex; align-items: center; justify-content: space-between;\n                          padding-block: var(--s-3); cursor: pointer; list-style: none;\n                          font-size: var(--t-sm); font-weight: var(--w-medium); color: var(--c-ink); }\n.filter-section summary::-webkit-details-marker { display: none; }\n.filter-section summary::after { content: \"\u2304\"; color: var(--c-accent); font-size: var(--t-base);\n                                 transition: transform 160ms var(--ease); }\n.filter-section[open] summary::after { transform: rotate(180deg); }\n.filter-body { display: grid; gap: var(--s-2); padding-bottom: var(--s-4);\n               max-height: 260px; overflow-y: auto; }\n\n.value { display: grid; grid-template-columns: auto 1fr auto; gap: var(--s-3);\n         align-items: center; font-size: var(--t-sm); cursor: pointer;\n         color: var(--c-ink-soft); }\n.value:hover { color: var(--c-ink); }\n.value input { accent-color: var(--c-accent); }\n.value:has(input:checked) .value-label { color: var(--c-ink); font-weight: var(--w-medium); }\n.value-count { font-size: var(--t-xs); color: var(--c-ink-muted);\n               font-variant-numeric: tabular-nums; }\n\n.price-body { padding-bottom: var(--s-4); display: grid; gap: var(--s-3); }\n.price-inputs { display: flex; align-items: center; gap: var(--s-2); }\n.price-inputs input { width: 0; flex: 1; padding: var(--s-2); font-size: var(--t-sm);\n                       border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n                       background: var(--c-surface); }\n.price-inputs span { color: var(--c-ink-muted); }\n.apply { align-self: start; background: var(--c-ink); color: #fff; border: 0; cursor: pointer;\n         padding: var(--s-2) var(--s-4); font-size: var(--t-xs); text-transform: uppercase;\n         letter-spacing: var(--track-wide); }\n.apply:hover { background: var(--c-accent); }\n\n// ---------------------------------------------------------------- results\n.toolbar { display: flex; justify-content: flex-end; align-items: center; gap: var(--s-3);\n           margin-bottom: var(--s-5); }\n.toolbar label { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.toolbar select { padding: var(--s-2) var(--s-3); font-size: var(--t-sm);\n                  border: 1px solid var(--c-border-strong); border-radius: var(--radius);\n                  background: var(--c-surface); }\n\n.view-toggle { display: flex; border: 1px solid var(--c-border-strong); border-radius: var(--radius); }\n.view-toggle button { width: 32px; height: 32px; display: grid; place-items: center;\n                       background: var(--c-surface); border: 0; cursor: pointer;\n                       font-size: var(--t-base); line-height: 1; color: var(--c-ink-muted); }\n.view-toggle button + button { border-inline-start: 1px solid var(--c-border-strong); }\n.view-toggle button.on { background: var(--c-surface-sunk); color: var(--c-ink); }\n.view-toggle button:hover { color: var(--c-ink); }\n\n.grid { display: grid; gap: var(--s-5);\n        grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); }\n@media (min-width: 900px) {\n  .grid { grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); }\n}\n.grid.list { display: grid; grid-template-columns: 1fr; gap: var(--s-3); }\n.skeleton { aspect-ratio: 3 / 4.6; background: var(--c-surface-deep);\n            border-radius: var(--radius); }\n\n.empty { padding-block: var(--s-16); text-align: center; color: var(--c-ink-muted);\n         max-width: 44ch; margin-inline: auto; line-height: 1.7; }\n.empty em { font-style: normal; color: var(--c-ink); }\n\n.sentinel { height: 1px; }\n.loading-more { text-align: center; padding-block: var(--s-6); font-size: var(--t-xs);\n                color: var(--c-ink-muted); text-transform: uppercase; letter-spacing: var(--track-wide); }\n"] }]
    }], () => [], { sentinel: [{ type: i0.ViewChild, args: ['sentinel', { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SearchPageComponent, { className: "SearchPageComponent", filePath: "src/app/features/search/search.page.ts", lineNumber: 39 }); })();
