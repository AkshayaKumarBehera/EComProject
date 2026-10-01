import { Component, ChangeDetectionStrategy, input } from '@angular/core';
import * as i0 from "@angular/core";
/**
 * Renders whichever pre-resolved variant URLs the backend already built —
 * never constructs one itself, matching the platform-wide rule that URL
 * resolution lives entirely in `MediaUrlResolver` on the server. This
 * component only arranges what `MediaView.variantUrls` hands it into a real
 * `<picture>`, art-directed by viewport rather than device-pixel-ratio
 * `srcset` descriptors — the backend exposes variant *names*
 * (thumbnail/small/medium/large/original), not their pixel widths, so a
 * named breakpoint per size is the correct fit here, not a `w`-descriptor
 * srcset that would need dimensions this component was never given.
 *
 * <p>A size missing from `variantUrls` (not yet generated, or a source
 * format the media module cannot resize) is never a rendering gap: every
 * `MediaView`/`MediaAssetView` this reads from already fills a missing
 * variant with the original's own URL — see those types' own javadoc — so
 * this component can read `variantUrls` bluntly without its own fallback logic.
 */
export class ResponsiveMediaComponent {
    variantUrls = input.required(/* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "variantUrls" }] : /* istanbul ignore next */ []));
    alt = input('', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "alt" }] : /* istanbul ignore next */ []));
    width = input(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "width" }] : /* istanbul ignore next */ []));
    height = input(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "height" }] : /* istanbul ignore next */ []));
    /** Passed straight through to the `<img>` — a hero image above the fold should not lazy-load. */
    loading = input('lazy', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "loading" }] : /* istanbul ignore next */ []));
    /** A page's single largest-paint image sets this to `'high'` — everything else leaves the browser's own heuristic alone. */
    fetchPriority = input('auto', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "fetchPriority" }] : /* istanbul ignore next */ []));
    static ɵfac = function ResponsiveMediaComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || ResponsiveMediaComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: ResponsiveMediaComponent, selectors: [["app-responsive-media"]], inputs: { variantUrls: [1, "variantUrls"], alt: [1, "alt"], width: [1, "width"], height: [1, "height"], loading: [1, "loading"], fetchPriority: [1, "fetchPriority"] }, decls: 4, vars: 8, consts: [["media", "(min-width: 1024px)", 3, "srcset"], ["media", "(min-width: 640px)", 3, "srcset"], ["decoding", "async", 3, "src", "alt"]], template: function ResponsiveMediaComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "picture");
            i0.ɵɵdomElement(1, "source", 0)(2, "source", 1)(3, "img", 2);
            i0.ɵɵdomElementEnd();
        } if (rf & 2) {
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("srcset", ctx.variantUrls()["large"] ?? ctx.variantUrls()["original"]);
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("srcset", ctx.variantUrls()["medium"] ?? ctx.variantUrls()["original"]);
            i0.ɵɵadvance();
            i0.ɵɵdomProperty("src", ctx.variantUrls()["small"] ?? ctx.variantUrls()["original"], i0.ɵɵsanitizeUrl)("alt", ctx.alt());
            i0.ɵɵattribute("width", ctx.width())("height", ctx.height())("loading", ctx.loading())("fetchpriority", ctx.fetchPriority());
        } }, encapsulation: 2 });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(ResponsiveMediaComponent, [{
        type: Component,
        args: [{ selector: 'app-responsive-media', changeDetection: ChangeDetectionStrategy.OnPush, template: "<picture>\n  <source media=\"(min-width: 1024px)\" [srcset]=\"variantUrls()['large'] ?? variantUrls()['original']\">\n  <source media=\"(min-width: 640px)\" [srcset]=\"variantUrls()['medium'] ?? variantUrls()['original']\">\n  <img [src]=\"variantUrls()['small'] ?? variantUrls()['original']\" [alt]=\"alt()\"\n       [attr.width]=\"width()\" [attr.height]=\"height()\" [attr.loading]=\"loading()\"\n       [attr.fetchpriority]=\"fetchPriority()\" decoding=\"async\">\n</picture>\n" }]
    }], null, { variantUrls: [{ type: i0.Input, args: [{ isSignal: true, alias: "variantUrls", required: true }] }], alt: [{ type: i0.Input, args: [{ isSignal: true, alias: "alt", required: false }] }], width: [{ type: i0.Input, args: [{ isSignal: true, alias: "width", required: false }] }], height: [{ type: i0.Input, args: [{ isSignal: true, alias: "height", required: false }] }], loading: [{ type: i0.Input, args: [{ isSignal: true, alias: "loading", required: false }] }], fetchPriority: [{ type: i0.Input, args: [{ isSignal: true, alias: "fetchPriority", required: false }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(ResponsiveMediaComponent, { className: "ResponsiveMediaComponent", filePath: "src/app/shared/responsive-media/responsive-media.ts", lineNumber: 25 }); })();
