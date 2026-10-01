import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { AuthStore } from '../user/auth.store';
import { ReviewStore } from './review.store';
import * as i0 from "@angular/core";
const _forTrack0 = ($index, $item) => $item.stars;
const _forTrack1 = ($index, $item) => $item.id;
function ProductReviewsComponent_Conditional_6_For_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 21);
    i0.ɵɵtext(1, "\u2605");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const position_r1 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵclassProp("on", ctx_r1.filled(position_r1, ctx_r1.summary().average));
} }
function ProductReviewsComponent_Conditional_6_Conditional_10_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 20);
    i0.ɵɵtext(1, " Fit: ");
    i0.ɵɵdomElementStart(2, "strong");
    i0.ɵɵtext(3);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "span", 16);
    i0.ɵɵtext(5);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(ctx_r1.fit(ctx_r1.summary().fitVerdict));
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("from ", ctx_r1.summary().fitResponses);
} }
function ProductReviewsComponent_Conditional_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 15)(1, "strong");
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "span", 16);
    i0.ɵɵtext(4, "out of 5");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(5, "p", 17);
    i0.ɵɵrepeaterCreate(6, ProductReviewsComponent_Conditional_6_For_7_Template, 2, 2, "span", 18, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(8, "p", 19);
    i0.ɵɵtext(9);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(10, ProductReviewsComponent_Conditional_6_Conditional_10_Template, 6, 2, "p", 20);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.summary().average);
    i0.ɵɵadvance(3);
    i0.ɵɵattribute("aria-label", ctx_r1.summary().average + " out of 5");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.positions);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate2(" ", ctx_r1.summary().reviewCount, " ", ctx_r1.summary().reviewCount === 1 ? "global rating" : "global ratings", " ");
    i0.ɵɵadvance();
    i0.ɵɵconditional(ctx_r1.summary().fitResponses > 0 ? 10 : -1);
} }
function ProductReviewsComponent_Conditional_7_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 5);
    i0.ɵɵtext(1, "No ratings yet");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_8_For_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "li")(1, "span", 22);
    i0.ɵɵtext(2);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(3, "span", 23);
    i0.ɵɵdomElement(4, "span", 24);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(5, "span", 25);
    i0.ɵɵtext(6);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const bar_r3 = ctx.$implicit;
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", bar_r3.stars, " star");
    i0.ɵɵadvance(2);
    i0.ɵɵstyleProp("width", bar_r3.percent, "%");
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate1("", bar_r3.percent, "%");
} }
function ProductReviewsComponent_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "ul", 6);
    i0.ɵɵrepeaterCreate(1, ProductReviewsComponent_Conditional_8_For_2_Template, 7, 4, "li", null, _forTrack0);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.bars());
} }
function ProductReviewsComponent_Conditional_14_Template(rf, ctx) { if (rf & 1) {
    const _r4 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "button", 26);
    i0.ɵɵdomListener("click", function ProductReviewsComponent_Conditional_14_Template_button_click_0_listener() { i0.ɵɵrestoreView(_r4); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.startWriting()); });
    i0.ɵɵtext(1, "Write a customer review");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_15_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "a", 9);
    i0.ɵɵtext(1, "Sign in to write a review");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵdomProperty("href", ctx_r1.signInHref(), i0.ɵɵsanitizeUrl);
} }
function ProductReviewsComponent_Conditional_17_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 11);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductReviewsComponent_Conditional_18_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 12);
    i0.ɵɵtext(1, " Thank you \u2014 your review is with our team and appears once it has been checked. ");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_19_For_6_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "label");
    i0.ɵɵdomElement(1, "input", 43);
    i0.ɵɵdomElementStart(2, "span", 21);
    i0.ɵɵtext(3, "\u2605");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "span", 44);
    i0.ɵɵtext(5);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const position_r6 = ctx.$implicit;
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("value", position_r6);
    i0.ɵɵadvance(4);
    i0.ɵɵtextInterpolate1("", position_r6, " of 5");
} }
function ProductReviewsComponent_Conditional_19_Template(rf, ctx) { if (rf & 1) {
    const _r5 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "form", 27);
    i0.ɵɵdomListener("submit", function ProductReviewsComponent_Conditional_19_Template_form_submit_0_listener($event) { i0.ɵɵrestoreView(_r5); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.submit($event)); });
    i0.ɵɵdomElementStart(1, "fieldset", 28)(2, "legend");
    i0.ɵɵtext(3, "Your rating");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(4, "div", 29);
    i0.ɵɵrepeaterCreate(5, ProductReviewsComponent_Conditional_19_For_6_Template, 6, 2, "label", null, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(7, "label", 30);
    i0.ɵɵtext(8, "Title");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(9, "input", 31);
    i0.ɵɵdomElementStart(10, "label", 32);
    i0.ɵɵtext(11, "Your review");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElement(12, "textarea", 33);
    i0.ɵɵdomElementStart(13, "label", 34);
    i0.ɵɵtext(14, "How does it fit?");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(15, "select", 35)(16, "option", 36);
    i0.ɵɵtext(17, "Prefer not to say");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(18, "option", 37);
    i0.ɵɵtext(19, "Runs small");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(20, "option", 38);
    i0.ɵɵtext(21, "True to size");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(22, "option", 39);
    i0.ɵɵtext(23, "Runs large");
    i0.ɵɵdomElementEnd()();
    i0.ɵɵdomElementStart(24, "div", 40)(25, "button", 41);
    i0.ɵɵtext(26);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(27, "button", 42);
    i0.ɵɵdomListener("click", function ProductReviewsComponent_Conditional_19_Template_button_click_27_listener() { i0.ɵɵrestoreView(_r5); const ctx_r1 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r1.writing.set(false)); });
    i0.ɵɵtext(28, "Cancel");
    i0.ɵɵdomElementEnd()()();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(5);
    i0.ɵɵrepeater(ctx_r1.positions);
    i0.ɵɵadvance(20);
    i0.ɵɵdomProperty("disabled", ctx_r1.store.submitting());
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" ", ctx_r1.store.submitting() ? "Posting\u2026" : "Post review", " ");
} }
function ProductReviewsComponent_Conditional_20_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 14);
    i0.ɵɵtext(1, "Loading reviews\u2026");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_21_Conditional_0_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 5);
    i0.ɵɵtext(1, "No written reviews yet. Reviews come from customers who bought this.");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_21_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵconditionalCreate(0, ProductReviewsComponent_Conditional_21_Conditional_0_Template, 2, 0, "p", 5);
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵconditional(!ctx_r1.writing() ? 0 : -1);
} }
function ProductReviewsComponent_Conditional_22_For_4_For_3_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 21);
    i0.ɵɵtext(1, "\u2605");
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const position_r8 = ctx.$implicit;
    const review_r9 = i0.ɵɵnextContext().$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵclassProp("on", ctx_r1.filled(position_r8, review_r9.rating));
} }
function ProductReviewsComponent_Conditional_22_For_4_Conditional_4_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h4");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const review_r9 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(review_r9.title);
} }
function ProductReviewsComponent_Conditional_22_For_4_Conditional_8_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 50);
    i0.ɵɵtext(1, "\u2713 Verified purchase");
    i0.ɵɵdomElementEnd();
} }
function ProductReviewsComponent_Conditional_22_For_4_Conditional_11_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span", 52);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(ctx);
} }
function ProductReviewsComponent_Conditional_22_For_4_Conditional_12_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "p", 53);
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const review_r9 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate(review_r9.body);
} }
function ProductReviewsComponent_Conditional_22_For_4_Conditional_15_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "span");
    i0.ɵɵtext(1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const review_r9 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" (", review_r9.helpfulCount, ")");
} }
function ProductReviewsComponent_Conditional_22_For_4_Template(rf, ctx) { if (rf & 1) {
    const _r7 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "li", 47)(1, "p", 17);
    i0.ɵɵrepeaterCreate(2, ProductReviewsComponent_Conditional_22_For_4_For_3_Template, 2, 2, "span", 18, i0.ɵɵrepeaterTrackByIdentity);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(4, ProductReviewsComponent_Conditional_22_For_4_Conditional_4_Template, 2, 1, "h4");
    i0.ɵɵdomElementStart(5, "p", 48)(6, "span", 49);
    i0.ɵɵtext(7);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(8, ProductReviewsComponent_Conditional_22_For_4_Conditional_8_Template, 2, 0, "span", 50);
    i0.ɵɵdomElementStart(9, "span", 51);
    i0.ɵɵtext(10);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(11, ProductReviewsComponent_Conditional_22_For_4_Conditional_11_Template, 2, 1, "span", 52);
    i0.ɵɵdomElementEnd();
    i0.ɵɵconditionalCreate(12, ProductReviewsComponent_Conditional_22_For_4_Conditional_12_Template, 2, 1, "p", 53);
    i0.ɵɵdomElementStart(13, "button", 54);
    i0.ɵɵdomListener("click", function ProductReviewsComponent_Conditional_22_For_4_Template_button_click_13_listener() { const review_r9 = i0.ɵɵrestoreView(_r7).$implicit; const ctx_r1 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r1.voteHelpful(review_r9.id)); });
    i0.ɵɵtext(14, " Helpful");
    i0.ɵɵconditionalCreate(15, ProductReviewsComponent_Conditional_22_For_4_Conditional_15_Template, 2, 1, "span");
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    let tmp_17_0;
    const review_r9 = ctx.$implicit;
    const ctx_r1 = i0.ɵɵnextContext(2);
    i0.ɵɵadvance();
    i0.ɵɵattribute("aria-label", review_r9.rating + " out of 5");
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r1.positions);
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(review_r9.title ? 4 : -1);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(review_r9.authorName);
    i0.ɵɵadvance();
    i0.ɵɵconditional(review_r9.verifiedPurchase ? 8 : -1);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(ctx_r1.when(review_r9.createdAt));
    i0.ɵɵadvance();
    i0.ɵɵconditional((tmp_17_0 = ctx_r1.fit(review_r9.fitFeedback)) ? 11 : -1, tmp_17_0);
    i0.ɵɵadvance();
    i0.ɵɵconditional(review_r9.body ? 12 : -1);
    i0.ɵɵadvance();
    i0.ɵɵdomProperty("disabled", ctx_r1.store.voted()(review_r9.id));
    i0.ɵɵadvance(2);
    i0.ɵɵconditional(review_r9.helpfulCount > 0 ? 15 : -1);
} }
function ProductReviewsComponent_Conditional_22_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElementStart(0, "h3", 45);
    i0.ɵɵtext(1, "Top reviews");
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(2, "ol", 46);
    i0.ɵɵrepeaterCreate(3, ProductReviewsComponent_Conditional_22_For_4_Template, 16, 9, "li", 47, _forTrack1);
    i0.ɵɵdomElementEnd();
} if (rf & 2) {
    const ctx_r1 = i0.ɵɵnextContext();
    i0.ɵɵadvance(3);
    i0.ɵɵrepeater(ctx_r1.store.reviews());
} }
/**
 * Ratings and reviews for one product.
 *
 * <p>The distribution is drawn, not just the average. Four stars from two people
 * and four from four hundred are different claims, and a split of fives and ones
 * averages to something nobody in the data actually said.
 *
 * <p>Writing is gated by the server, not by this component: only a customer
 * whose order was delivered may review, and the refusal is worth showing
 * verbatim because it tells the customer when they *will* be able to.
 */
export class ProductReviewsComponent {
    code = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "code" }] : /* istanbul ignore next */ []));
    summary = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "summary" }] : /* istanbul ignore next */ []));
    /** The size or colourway on screen, recorded with the review when known. */
    variantId = input(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "variantId" }] : /* istanbul ignore next */ []));
    store = inject(ReviewStore);
    auth = inject(AuthStore);
    context = inject(StoreContextService);
    writing = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "writing" }] : /* istanbul ignore next */ []));
    positions = [1, 2, 3, 4, 5];
    constructor() {
        effect(() => { void this.store.load(this.code()); });
    }
    signedIn() {
        return this.auth.isSignedIn();
    }
    /**
     * One bar per star value, highest first.
     *
     * <p>Every row is drawn even at zero. A distribution with the empty rows
     * removed reads as though nobody could have given three stars, and the shape
     * of the whole is the point of showing it at all.
     */
    bars = computed(() => {
        const summary = this.summary();
        const total = summary.reviewCount;
        return [5, 4, 3, 2, 1].map(stars => {
            const count = summary.distribution?.[String(stars)] ?? 0;
            return { stars, count, percent: total > 0 ? Math.round((count / total) * 100) : 0 };
        });
    }, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "bars" }] : /* istanbul ignore next */ []));
    filled(position, rating) {
        return rating !== null && position <= Math.round(rating);
    }
    /** The writer's own answer, so it speaks for one person rather than the crowd. */
    fit(verdict) {
        switch (verdict) {
            case 'RUNS_SMALL': return 'Runs small';
            case 'RUNS_LARGE': return 'Runs large';
            case 'TRUE_TO_SIZE': return 'True to size';
            default: return null;
        }
    }
    when(iso) {
        // The market's locale, not the device's: a date reading 8/26/2026 to an
        // Indian customer is the wrong way round for half the month.
        return new Intl.DateTimeFormat(this.context.locale(), { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(iso));
    }
    signInHref() {
        return this.context.path('sign-in');
    }
    startWriting() {
        if (!this.signedIn()) {
            location.href = this.signInHref();
            return;
        }
        this.writing.set(true);
    }
    async submit(event) {
        event.preventDefault();
        const form = event.target;
        const field = (name) => form.elements.namedItem(name)?.value ?? '';
        const rating = Number(form.querySelector('input[name="rating"]:checked')?.value ?? 0);
        if (rating < 1)
            return; // the one field with no sensible default
        const fit = field('fitFeedback');
        const posted = await this.store.submit({
            productCode: this.code(),
            variantId: this.variantId(),
            rating,
            title: field('title').trim(),
            body: field('body').trim(),
            fitFeedback: fit ? fit : null,
        });
        if (posted)
            this.writing.set(false);
    }
    async voteHelpful(reviewId) {
        if (!this.signedIn()) {
            location.href = this.signInHref();
            return;
        }
        await this.store.vote(this.code(), reviewId);
    }
    static ɵfac = function ProductReviewsComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ProductReviewsComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: ProductReviewsComponent, selectors: [["app-product-reviews"]], inputs: { code: [1, "code"], summary: [1, "summary"], variantId: [1, "variantId"] }, features: [i0.ɵɵProvidersFeature([ReviewStore])], decls: 23, vars: 6, consts: [["id", "reviews", "aria-labelledby", "reviews-h", 1, "reviews"], ["id", "reviews-h"], [1, "layout"], ["aria-label", "Rating summary", 1, "sidebar"], [1, "score"], [1, "none"], [1, "bars"], [1, "write-cta"], ["type", "button", 1, "btn", "ghost", "wide"], [1, "btn", "ghost", "wide", 3, "href"], [1, "main"], ["role", "alert", 1, "failure"], ["role", "status", 1, "posted"], [1, "write"], [1, "loading"], [1, "avg"], [1, "of"], [1, "stars"], ["aria-hidden", "true", 3, "on"], [1, "count"], [1, "fitline"], ["aria-hidden", "true"], [1, "label"], [1, "track"], [1, "fill"], [1, "pct"], ["type", "button", 1, "btn", "ghost", "wide", 3, "click"], [1, "write", 3, "submit"], [1, "rating"], [1, "picker"], ["for", "review-title"], ["id", "review-title", "name", "title", "type", "text", "maxlength", "200", "placeholder", "Sums it up in a few words"], ["for", "review-body"], ["id", "review-body", "name", "body", "rows", "4", "maxlength", "4000", "placeholder", "How does it wear? Would you buy it again?"], ["for", "review-fit"], ["id", "review-fit", "name", "fitFeedback"], ["value", ""], ["value", "RUNS_SMALL"], ["value", "TRUE_TO_SIZE"], ["value", "RUNS_LARGE"], [1, "write-actions"], ["type", "submit", 1, "btn", "primary", 3, "disabled"], ["type", "button", 1, "btn", "ghost", 3, "click"], ["type", "radio", "name", "rating", "required", "", 3, "value"], [1, "visually-hidden"], [1, "list-h"], [1, "list"], [1, "review"], [1, "by"], [1, "who"], [1, "verified"], [1, "on"], [1, "fit"], [1, "body"], ["type", "button", 1, "helpful", 3, "click", "disabled"]], template: function ProductReviewsComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "section", 0)(1, "h2", 1);
            i0.ɵɵtext(2, "Ratings and reviews");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(3, "div", 2)(4, "aside", 3)(5, "div", 4);
            i0.ɵɵconditionalCreate(6, ProductReviewsComponent_Conditional_6_Template, 11, 5)(7, ProductReviewsComponent_Conditional_7_Template, 2, 0, "p", 5);
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(8, ProductReviewsComponent_Conditional_8_Template, 3, 0, "ul", 6);
            i0.ɵɵdomElementStart(9, "div", 7)(10, "h3");
            i0.ɵɵtext(11, "Review this product");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(12, "p");
            i0.ɵɵtext(13, "Share your thoughts with other customers");
            i0.ɵɵdomElementEnd();
            i0.ɵɵconditionalCreate(14, ProductReviewsComponent_Conditional_14_Template, 2, 0, "button", 8)(15, ProductReviewsComponent_Conditional_15_Template, 2, 1, "a", 9);
            i0.ɵɵdomElementEnd()();
            i0.ɵɵdomElementStart(16, "div", 10);
            i0.ɵɵconditionalCreate(17, ProductReviewsComponent_Conditional_17_Template, 2, 1, "p", 11);
            i0.ɵɵconditionalCreate(18, ProductReviewsComponent_Conditional_18_Template, 2, 0, "p", 12)(19, ProductReviewsComponent_Conditional_19_Template, 29, 2, "form", 13);
            i0.ɵɵconditionalCreate(20, ProductReviewsComponent_Conditional_20_Template, 2, 0, "p", 14)(21, ProductReviewsComponent_Conditional_21_Template, 1, 1)(22, ProductReviewsComponent_Conditional_22_Template, 5, 0);
            i0.ɵɵdomElementEnd()()();
        } if (rf & 2) {
            let tmp_3_0;
            i0.ɵɵadvance(6);
            i0.ɵɵconditional(ctx.summary().average !== null ? 6 : 7);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.summary().reviewCount > 0 ? 8 : -1);
            i0.ɵɵadvance(6);
            i0.ɵɵconditional(ctx.signedIn() ? 14 : 15);
            i0.ɵɵadvance(3);
            i0.ɵɵconditional((tmp_3_0 = ctx.store.error()) ? 17 : -1, tmp_3_0);
            i0.ɵɵadvance();
            i0.ɵɵconditional(ctx.store.submitted() ? 18 : ctx.writing() ? 19 : -1);
            i0.ɵɵadvance(2);
            i0.ɵɵconditional(ctx.store.status() === "loading" ? 20 : ctx.store.isEmpty() ? 21 : 22);
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so[_ngcontent-%COMP%]   they[_ngcontent-%COMP%]   resolve[_ngcontent-%COMP%]   at[_ngcontent-%COMP%]   runtime\n//[_ngcontent-%COMP%]   without[_ngcontent-%COMP%]   importing[_ngcontent-%COMP%]   anything[_ngcontent-%COMP%]   here.\n\n.reviews[_ngcontent-%COMP%] { margin-top: var(--%NS%s-10); padding-top: var(--%NS%s-8);\n           border-top: 1px solid var(--%NS%c-border); }\n.reviews[_ngcontent-%COMP%]   h2[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n              letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n              margin-bottom: var(--%NS%s-6); }\n\n//[_ngcontent-%COMP%]   --------------------------------------------------------------[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   layout\n//[_ngcontent-%COMP%]   A[_ngcontent-%COMP%]   narrow[_ngcontent-%COMP%], sticky-feeling[_ngcontent-%COMP%]   summary[_ngcontent-%COMP%]   rail[_ngcontent-%COMP%]   beside[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   reviews[_ngcontent-%COMP%]   themselves[_ngcontent-%COMP%]   \u2014[_ngcontent-%COMP%]   the\n//[_ngcontent-%COMP%]   score[_ngcontent-%COMP%]   and[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   \"write[_ngcontent-%COMP%]   one\"[_ngcontent-%COMP%]   prompt[_ngcontent-%COMP%]   stay[_ngcontent-%COMP%]   in[_ngcontent-%COMP%]   view[_ngcontent-%COMP%]   while[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   list[_ngcontent-%COMP%]   scrolls[_ngcontent-%COMP%]   past[_ngcontent-%COMP%], \n//[_ngcontent-%COMP%]   which[_ngcontent-%COMP%]   is[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   point[_ngcontent-%COMP%]   of[_ngcontent-%COMP%]   putting[_ngcontent-%COMP%]   them[_ngcontent-%COMP%]   beside[_ngcontent-%COMP%]   it[_ngcontent-%COMP%]   rather[_ngcontent-%COMP%]   than[_ngcontent-%COMP%]   above[_ngcontent-%COMP%]   it.\n.layout[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-8); grid-template-columns: 1fr; }\n@media (min-width: 780px) {\n  .layout[_ngcontent-%COMP%] { grid-template-columns: 260px 1fr; align-items: start; }\n}\n\n.sidebar[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-6); }\n\n.avg[_ngcontent-%COMP%] { display: flex; align-items: baseline; gap: var(--%NS%s-2); }\n.avg[_ngcontent-%COMP%]   strong[_ngcontent-%COMP%] { font-family: var(--%NS%f-display); font-size: var(--%NS%t-2xl);\n              font-weight: var(--%NS%w-regular); line-height: 1; }\n.of[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.count[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-1); }\n.fitline[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-2); }\n\n.stars[_ngcontent-%COMP%] { display: flex; gap: 2px; margin-block: var(--%NS%s-1); }\n.stars[_ngcontent-%COMP%]   span[_ngcontent-%COMP%] { color: var(--%NS%c-border-strong); font-size: var(--%NS%t-base); }\n.stars[_ngcontent-%COMP%]   span.on[_ngcontent-%COMP%] { color: var(--%NS%c-gold); }\n\n\n\n.bars[_ngcontent-%COMP%] { list-style: none; margin: var(--%NS%s-2) 0 0; padding: 0; display: grid; gap: var(--%NS%s-2); }\n.bars[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { display: grid; grid-template-columns: 52px 1fr 38px; gap: var(--%NS%s-3);\n           align-items: center; font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }\n.track[_ngcontent-%COMP%] { display: block; height: 14px; background: var(--%NS%c-surface-deep);\n         border-radius: 2px; overflow: hidden; }\n.fill[_ngcontent-%COMP%] { display: block; height: 100%; background: var(--%NS%c-gold); }\n.pct[_ngcontent-%COMP%] { text-align: end; color: var(--%NS%c-ink-soft); }\n\n.write-cta[_ngcontent-%COMP%] { padding-top: var(--%NS%s-6); border-top: 1px solid var(--%NS%c-border); }\n.write-cta[_ngcontent-%COMP%]   h3[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); font-weight: var(--%NS%w-semibold); }\n.write-cta[_ngcontent-%COMP%]   p[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); margin-top: var(--%NS%s-1); }\n.write-cta[_ngcontent-%COMP%]   .btn[_ngcontent-%COMP%] { margin-top: var(--%NS%s-4); }\n.btn.wide[_ngcontent-%COMP%] { display: block; width: 100%; text-align: center; text-decoration: none; }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   writing\n.write[_ngcontent-%COMP%] { display: grid; gap: var(--%NS%s-2); max-width: 46rem; }\n.write[_ngcontent-%COMP%]   label[_ngcontent-%COMP%], legend[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); text-transform: uppercase;\n                       letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-ink-soft);\n                       margin-top: var(--%NS%s-3); padding: 0; }\n.write[_ngcontent-%COMP%]   input[type='text'][_ngcontent-%COMP%], .write[_ngcontent-%COMP%]   textarea[_ngcontent-%COMP%], .write[_ngcontent-%COMP%]   select[_ngcontent-%COMP%] {\n  width: 100%; padding: var(--%NS%s-3); font: inherit; font-size: var(--%NS%t-sm);\n  border: 1px solid var(--%NS%c-border-strong); background: var(--%NS%c-surface); }\n.write[_ngcontent-%COMP%]   textarea[_ngcontent-%COMP%] { resize: vertical; }\n.rating[_ngcontent-%COMP%] { border: 0; padding: 0; margin: 0; }\n\n\n\n.picker[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-1); margin-top: var(--%NS%s-2); }\n.picker[_ngcontent-%COMP%]   label[_ngcontent-%COMP%] { cursor: pointer; margin: 0; }\n.picker[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { position: absolute; opacity: 0; width: 0; height: 0; }\n.picker[_ngcontent-%COMP%]   span[aria-hidden][_ngcontent-%COMP%] { font-size: var(--%NS%t-xl); color: var(--%NS%c-border-strong);\n                            line-height: 1; }\n.picker[_ngcontent-%COMP%]   label[_ngcontent-%COMP%]:hover   span[aria-hidden][_ngcontent-%COMP%], \n.picker[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:checked    + span[aria-hidden][_ngcontent-%COMP%] { color: var(--%NS%c-gold); }\n.picker[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:focus-visible    + span[aria-hidden][_ngcontent-%COMP%] { outline: 2px solid var(--%NS%c-accent);\n                                                  outline-offset: 2px; }\n\n.write-actions[_ngcontent-%COMP%] { display: flex; gap: var(--%NS%s-3); margin-top: var(--%NS%s-4); }\n.btn[_ngcontent-%COMP%] { border: 0; cursor: pointer; padding: var(--%NS%s-3) var(--%NS%s-6);\n       font-size: var(--%NS%t-xs); text-transform: uppercase;\n       letter-spacing: var(--%NS%track-wide); }\n.primary[_ngcontent-%COMP%] { background: var(--%NS%c-accent); color: #fff; }\n.primary[_ngcontent-%COMP%]:disabled { opacity: 0.5; cursor: default; }\n.ghost[_ngcontent-%COMP%] { background: transparent; color: var(--%NS%c-ink);\n         border: 1px solid var(--%NS%c-border-strong); }\n.ghost[_ngcontent-%COMP%]:hover { background: var(--%NS%c-surface-sunk); }\n\n.posted[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-soft); }\n.failure[_ngcontent-%COMP%] { margin-bottom: var(--%NS%s-4); font-size: var(--%NS%t-xs); color: var(--%NS%c-urgent); }\n.loading[_ngcontent-%COMP%], .main[_ngcontent-%COMP%]   .none[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink-muted); }\n\n//[_ngcontent-%COMP%]   ----------------------------------------------------------------[_ngcontent-%COMP%]   the[_ngcontent-%COMP%]   list\n.list-h[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold); margin-bottom: var(--%NS%s-4); }\n.write[_ngcontent-%COMP%]    ~ .list-h[_ngcontent-%COMP%], .posted[_ngcontent-%COMP%]    ~ .list-h[_ngcontent-%COMP%] { margin-top: var(--%NS%s-8); }\n\n.list[_ngcontent-%COMP%] { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--%NS%s-6); }\n.review[_ngcontent-%COMP%] { padding-top: var(--%NS%s-6); border-top: 1px solid var(--%NS%c-border); }\n.review[_ngcontent-%COMP%]:first-child { padding-top: 0; border-top: 0; }\n.review[_ngcontent-%COMP%]   h4[_ngcontent-%COMP%] { font-size: var(--%NS%t-base); font-weight: var(--%NS%w-semibold);\n             margin-top: var(--%NS%s-2); }\n.review[_ngcontent-%COMP%]   .body[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); line-height: 1.7; color: var(--%NS%c-ink-soft);\n                margin-top: var(--%NS%s-2); max-width: 62ch; }\n.by[_ngcontent-%COMP%] { display: flex; flex-wrap: wrap; gap: var(--%NS%s-3); margin-top: var(--%NS%s-2);\n      font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted); }\n.by[_ngcontent-%COMP%]   .who[_ngcontent-%COMP%] { color: var(--%NS%c-ink-soft); font-weight: var(--%NS%w-medium); }\n.by[_ngcontent-%COMP%]   .verified[_ngcontent-%COMP%] { color: var(--%NS%c-discount); }\n.by[_ngcontent-%COMP%]   .fit[_ngcontent-%COMP%] { border-inline-start: 1px solid var(--%NS%c-border);\n           padding-inline-start: var(--%NS%s-3); }\n\n.helpful[_ngcontent-%COMP%] { margin-top: var(--%NS%s-3); padding: var(--%NS%s-2) var(--%NS%s-4); background: none;\n           border: 1px solid var(--%NS%c-border); cursor: pointer;\n           font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-soft); }\n.helpful[_ngcontent-%COMP%]:hover:not(:disabled) { border-color: var(--%NS%c-border-strong); color: var(--%NS%c-ink); }\n.helpful[_ngcontent-%COMP%]:disabled { opacity: 0.6; cursor: default; }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ProductReviewsComponent, [{
        type: Component,
        args: [{ selector: 'app-product-reviews', changeDetection: ChangeDetectionStrategy.OnPush, providers: [ReviewStore], template: "<section id=\"reviews\" class=\"reviews\" aria-labelledby=\"reviews-h\">\n  <h2 id=\"reviews-h\">Ratings and reviews</h2>\n\n  <div class=\"layout\">\n    <aside class=\"sidebar\" aria-label=\"Rating summary\">\n      <div class=\"score\">\n        @if (summary().average !== null) {\n          <p class=\"avg\">\n            <strong>{{ summary().average }}</strong><span class=\"of\">out of 5</span>\n          </p>\n          <p class=\"stars\" [attr.aria-label]=\"summary().average + ' out of 5'\">\n            @for (position of positions; track position) {\n              <span aria-hidden=\"true\" [class.on]=\"filled(position, summary().average)\">\u2605</span>\n            }\n          </p>\n          <p class=\"count\">\n            {{ summary().reviewCount }}\n            {{ summary().reviewCount === 1 ? 'global rating' : 'global ratings' }}\n          </p>\n          @if (summary().fitResponses > 0) {\n            <p class=\"fitline\">\n              Fit: <strong>{{ fit(summary().fitVerdict) }}</strong>\n              <span class=\"of\">from {{ summary().fitResponses }}</span>\n            </p>\n          }\n        } @else {\n          <p class=\"none\">No ratings yet</p>\n        }\n      </div>\n\n      @if (summary().reviewCount > 0) {\n        <ul class=\"bars\">\n          @for (bar of bars(); track bar.stars) {\n            <li>\n              <span class=\"label\">{{ bar.stars }} star</span>\n              <span class=\"track\">\n                <span class=\"fill\" [style.width.%]=\"bar.percent\"></span>\n              </span>\n              <span class=\"pct\">{{ bar.percent }}%</span>\n            </li>\n          }\n        </ul>\n      }\n\n      <div class=\"write-cta\">\n        <h3>Review this product</h3>\n        <p>Share your thoughts with other customers</p>\n        @if (signedIn()) {\n          <button type=\"button\" class=\"btn ghost wide\" (click)=\"startWriting()\">Write a customer review</button>\n        } @else {\n          <!-- Not hidden from a signed-out customer: knowing reviews come from\n               buyers is the reason to trust the ones on the page. -->\n          <a class=\"btn ghost wide\" [href]=\"signInHref()\">Sign in to write a review</a>\n        }\n      </div>\n    </aside>\n\n    <div class=\"main\">\n      <!-- The refusals are worth reading: \"once your order has been delivered\"\n           tells a customer when they will be able to write one. -->\n      @if (store.error(); as failure) {\n        <p class=\"failure\" role=\"alert\">{{ failure }}</p>\n      }\n\n      @if (store.submitted()) {\n        <p class=\"posted\" role=\"status\">\n          Thank you \u2014 your review is with our team and appears once it has been checked.\n        </p>\n      } @else if (writing()) {\n        <form class=\"write\" (submit)=\"submit($event)\">\n          <fieldset class=\"rating\">\n            <legend>Your rating</legend>\n            <div class=\"picker\">\n              @for (position of positions; track position) {\n                <label>\n                  <input type=\"radio\" name=\"rating\" [value]=\"position\" required>\n                  <span aria-hidden=\"true\">\u2605</span>\n                  <span class=\"visually-hidden\">{{ position }} of 5</span>\n                </label>\n              }\n            </div>\n          </fieldset>\n\n          <label for=\"review-title\">Title</label>\n          <input id=\"review-title\" name=\"title\" type=\"text\" maxlength=\"200\"\n                 placeholder=\"Sums it up in a few words\">\n\n          <label for=\"review-body\">Your review</label>\n          <textarea id=\"review-body\" name=\"body\" rows=\"4\" maxlength=\"4000\"\n                    placeholder=\"How does it wear? Would you buy it again?\"></textarea>\n\n          <label for=\"review-fit\">How does it fit?</label>\n          <select id=\"review-fit\" name=\"fitFeedback\">\n            <option value=\"\">Prefer not to say</option>\n            <option value=\"RUNS_SMALL\">Runs small</option>\n            <option value=\"TRUE_TO_SIZE\">True to size</option>\n            <option value=\"RUNS_LARGE\">Runs large</option>\n          </select>\n\n          <div class=\"write-actions\">\n            <button type=\"submit\" class=\"btn primary\" [disabled]=\"store.submitting()\">\n              {{ store.submitting() ? 'Posting\u2026' : 'Post review' }}\n            </button>\n            <button type=\"button\" class=\"btn ghost\" (click)=\"writing.set(false)\">Cancel</button>\n          </div>\n        </form>\n      }\n\n      @if (store.status() === 'loading') {\n        <p class=\"loading\">Loading reviews\u2026</p>\n      } @else if (store.isEmpty()) {\n        @if (!writing()) {\n          <p class=\"none\">No written reviews yet. Reviews come from customers who bought this.</p>\n        }\n      } @else {\n        <h3 class=\"list-h\">Top reviews</h3>\n        <ol class=\"list\">\n          @for (review of store.reviews(); track review.id) {\n            <li class=\"review\">\n              <p class=\"stars\" [attr.aria-label]=\"review.rating + ' out of 5'\">\n                @for (position of positions; track position) {\n                  <span aria-hidden=\"true\" [class.on]=\"filled(position, review.rating)\">\u2605</span>\n                }\n              </p>\n\n              @if (review.title) { <h4>{{ review.title }}</h4> }\n\n              <p class=\"by\">\n                <span class=\"who\">{{ review.authorName }}</span>\n                @if (review.verifiedPurchase) {\n                  <span class=\"verified\">\u2713 Verified purchase</span>\n                }\n                <span class=\"on\">{{ when(review.createdAt) }}</span>\n                @if (fit(review.fitFeedback); as verdict) {\n                  <span class=\"fit\">{{ verdict }}</span>\n                }\n              </p>\n\n              @if (review.body) { <p class=\"body\">{{ review.body }}</p> }\n\n              <button type=\"button\" class=\"helpful\" (click)=\"voteHelpful(review.id)\"\n                      [disabled]=\"store.voted()(review.id)\">\n                Helpful@if (review.helpfulCount > 0) { <span> ({{ review.helpfulCount }})</span> }\n              </button>\n            </li>\n          }\n        </ol>\n      }\n    </div>\n  </div>\n</section>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n.reviews { margin-top: var(--s-10); padding-top: var(--s-8);\n           border-top: 1px solid var(--c-border); }\n.reviews h2 { font-size: var(--t-xs); text-transform: uppercase;\n              letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n              margin-bottom: var(--s-6); }\n\n// -------------------------------------------------------------- the layout\n// A narrow, sticky-feeling summary rail beside the reviews themselves \u2014 the\n// score and the \"write one\" prompt stay in view while the list scrolls past,\n// which is the point of putting them beside it rather than above it.\n.layout { display: grid; gap: var(--s-8); grid-template-columns: 1fr; }\n@media (min-width: 780px) {\n  .layout { grid-template-columns: 260px 1fr; align-items: start; }\n}\n\n.sidebar { display: grid; gap: var(--s-6); }\n\n.avg { display: flex; align-items: baseline; gap: var(--s-2); }\n.avg strong { font-family: var(--f-display); font-size: var(--t-2xl);\n              font-weight: var(--w-regular); line-height: 1; }\n.of { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.count { font-size: var(--t-sm); color: var(--c-ink-soft); margin-top: var(--s-1); }\n.fitline { font-size: var(--t-xs); color: var(--c-ink-soft); margin-top: var(--s-2); }\n\n.stars { display: flex; gap: 2px; margin-block: var(--s-1); }\n.stars span { color: var(--c-border-strong); font-size: var(--t-base); }\n.stars span.on { color: var(--c-gold); }\n\n/* The shape of the distribution, not just its mean: a bimodal split and a\n   uniform four-star average look nothing alike here, and should not. */\n.bars { list-style: none; margin: var(--s-2) 0 0; padding: 0; display: grid; gap: var(--s-2); }\n.bars li { display: grid; grid-template-columns: 52px 1fr 38px; gap: var(--s-3);\n           align-items: center; font-size: var(--t-xs); color: var(--c-ink-soft); }\n.track { display: block; height: 14px; background: var(--c-surface-deep);\n         border-radius: 2px; overflow: hidden; }\n.fill { display: block; height: 100%; background: var(--c-gold); }\n.pct { text-align: end; color: var(--c-ink-soft); }\n\n.write-cta { padding-top: var(--s-6); border-top: 1px solid var(--c-border); }\n.write-cta h3 { font-size: var(--t-sm); font-weight: var(--w-semibold); }\n.write-cta p { font-size: var(--t-xs); color: var(--c-ink-soft); margin-top: var(--s-1); }\n.write-cta .btn { margin-top: var(--s-4); }\n.btn.wide { display: block; width: 100%; text-align: center; text-decoration: none; }\n\n// ------------------------------------------------------------- the writing\n.write { display: grid; gap: var(--s-2); max-width: 46rem; }\n.write label, legend { font-size: var(--t-xs); text-transform: uppercase;\n                       letter-spacing: var(--track-wide); color: var(--c-ink-soft);\n                       margin-top: var(--s-3); padding: 0; }\n.write input[type='text'], .write textarea, .write select {\n  width: 100%; padding: var(--s-3); font: inherit; font-size: var(--t-sm);\n  border: 1px solid var(--c-border-strong); background: var(--c-surface); }\n.write textarea { resize: vertical; }\n.rating { border: 0; padding: 0; margin: 0; }\n\n/* Radios, not a slider: five discrete values that a keyboard can reach, with\n   the star as the label rather than as a control of its own. */\n.picker { display: flex; gap: var(--s-1); margin-top: var(--s-2); }\n.picker label { cursor: pointer; margin: 0; }\n.picker input { position: absolute; opacity: 0; width: 0; height: 0; }\n.picker span[aria-hidden] { font-size: var(--t-xl); color: var(--c-border-strong);\n                            line-height: 1; }\n.picker label:hover span[aria-hidden],\n.picker input:checked + span[aria-hidden] { color: var(--c-gold); }\n.picker input:focus-visible + span[aria-hidden] { outline: 2px solid var(--c-accent);\n                                                  outline-offset: 2px; }\n\n.write-actions { display: flex; gap: var(--s-3); margin-top: var(--s-4); }\n.btn { border: 0; cursor: pointer; padding: var(--s-3) var(--s-6);\n       font-size: var(--t-xs); text-transform: uppercase;\n       letter-spacing: var(--track-wide); }\n.primary { background: var(--c-accent); color: #fff; }\n.primary:disabled { opacity: 0.5; cursor: default; }\n.ghost { background: transparent; color: var(--c-ink);\n         border: 1px solid var(--c-border-strong); }\n.ghost:hover { background: var(--c-surface-sunk); }\n\n.posted { font-size: var(--t-sm); color: var(--c-ink-soft); }\n.failure { margin-bottom: var(--s-4); font-size: var(--t-xs); color: var(--c-urgent); }\n.loading, .main .none { font-size: var(--t-sm); color: var(--c-ink-muted); }\n\n// ---------------------------------------------------------------- the list\n.list-h { font-size: var(--t-base); font-weight: var(--w-semibold); margin-bottom: var(--s-4); }\n.write ~ .list-h, .posted ~ .list-h { margin-top: var(--s-8); }\n\n.list { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-6); }\n.review { padding-top: var(--s-6); border-top: 1px solid var(--c-border); }\n.review:first-child { padding-top: 0; border-top: 0; }\n.review h4 { font-size: var(--t-base); font-weight: var(--w-semibold);\n             margin-top: var(--s-2); }\n.review .body { font-size: var(--t-sm); line-height: 1.7; color: var(--c-ink-soft);\n                margin-top: var(--s-2); max-width: 62ch; }\n.by { display: flex; flex-wrap: wrap; gap: var(--s-3); margin-top: var(--s-2);\n      font-size: var(--t-xs); color: var(--c-ink-muted); }\n.by .who { color: var(--c-ink-soft); font-weight: var(--w-medium); }\n.by .verified { color: var(--c-discount); }\n.by .fit { border-inline-start: 1px solid var(--c-border);\n           padding-inline-start: var(--s-3); }\n\n.helpful { margin-top: var(--s-3); padding: var(--s-2) var(--s-4); background: none;\n           border: 1px solid var(--c-border); cursor: pointer;\n           font-size: var(--t-xs); color: var(--c-ink-soft); }\n.helpful:hover:not(:disabled) { border-color: var(--c-border-strong); color: var(--c-ink); }\n.helpful:disabled { opacity: 0.6; cursor: default; }\n"] }]
    }], () => [], { code: [{ type: i0.Input, args: [{ isSignal: true, alias: "code", required: true }] }], summary: [{ type: i0.Input, args: [{ isSignal: true, alias: "summary", required: true }] }], variantId: [{ type: i0.Input, args: [{ isSignal: true, alias: "variantId", required: false }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(ProductReviewsComponent, { className: "ProductReviewsComponent", filePath: "src/app/features/review/product-reviews.ts", lineNumber: 26 }); })();
