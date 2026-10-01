import { Component, ChangeDetectionStrategy, inject, signal, computed, viewChild, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { Router } from '@angular/router';
import { StoreContextService } from '../../core/store-context';
import { SearchApi } from '../../features/search/search.api';
import * as i0 from "@angular/core";
const _c0 = ["query"];
const _forTrack0 = ($index, $item) => $item.value;
function SearchBoxComponent_Conditional_9_For_2_Conditional_1_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElement(0, "img", 11);
} if (rf & 2) {
    const suggestion_r3 = i0.ɵɵnextContext().$implicit;
    i0.ɵɵdomProperty("src", suggestion_r3.imageUrl, i0.ɵɵsanitizeUrl);
} }
function SearchBoxComponent_Conditional_9_For_2_Conditional_2_Template(rf, ctx) { if (rf & 1) {
    i0.ɵɵdomElement(0, "span", 12);
} }
function SearchBoxComponent_Conditional_9_For_2_Template(rf, ctx) { if (rf & 1) {
    const _r2 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "li", 10);
    i0.ɵɵdomListener("mousedown", function SearchBoxComponent_Conditional_9_For_2_Template_li_mousedown_0_listener($event) { return $event.preventDefault(); })("click", function SearchBoxComponent_Conditional_9_For_2_Template_li_click_0_listener() { const suggestion_r3 = i0.ɵɵrestoreView(_r2).$implicit; const ctx_r3 = i0.ɵɵnextContext(2); return i0.ɵɵresetView(ctx_r3.choose(suggestion_r3)); });
    i0.ɵɵconditionalCreate(1, SearchBoxComponent_Conditional_9_For_2_Conditional_1_Template, 1, 1, "img", 11)(2, SearchBoxComponent_Conditional_9_For_2_Conditional_2_Template, 1, 0, "span", 12);
    i0.ɵɵdomElementStart(3, "span", 13);
    i0.ɵɵtext(4);
    i0.ɵɵdomElementEnd();
    i0.ɵɵdomElementStart(5, "span", 14);
    i0.ɵɵtext(6);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const suggestion_r3 = ctx.$implicit;
    const ɵ$index_18_r5 = ctx.$index;
    const ctx_r3 = i0.ɵɵnextContext(2);
    i0.ɵɵclassProp("active", ɵ$index_18_r5 === ctx_r3.active());
    i0.ɵɵdomProperty("id", "suggestion-" + ɵ$index_18_r5);
    i0.ɵɵattribute("aria-selected", ɵ$index_18_r5 === ctx_r3.active());
    i0.ɵɵadvance();
    i0.ɵɵconditional(suggestion_r3.imageUrl ? 1 : 2);
    i0.ɵɵadvance(3);
    i0.ɵɵtextInterpolate(suggestion_r3.value);
    i0.ɵɵadvance(2);
    i0.ɵɵtextInterpolate(suggestion_r3.hits);
} }
function SearchBoxComponent_Conditional_9_Template(rf, ctx) { if (rf & 1) {
    const _r1 = i0.ɵɵgetCurrentView();
    i0.ɵɵdomElementStart(0, "ul", 7);
    i0.ɵɵrepeaterCreate(1, SearchBoxComponent_Conditional_9_For_2_Template, 7, 7, "li", 8, _forTrack0);
    i0.ɵɵdomElementStart(3, "li", 9);
    i0.ɵɵdomListener("mousedown", function SearchBoxComponent_Conditional_9_Template_li_mousedown_3_listener($event) { return $event.preventDefault(); })("click", function SearchBoxComponent_Conditional_9_Template_li_click_3_listener() { i0.ɵɵrestoreView(_r1); const ctx_r3 = i0.ɵɵnextContext(); return i0.ɵɵresetView(ctx_r3.seeAll()); });
    i0.ɵɵtext(4);
    i0.ɵɵdomElementEnd()();
} if (rf & 2) {
    const ctx_r3 = i0.ɵɵnextContext();
    i0.ɵɵadvance();
    i0.ɵɵrepeater(ctx_r3.suggestions());
    i0.ɵɵadvance(2);
    i0.ɵɵclassProp("active", ctx_r3.active() === ctx_r3.suggestions().length);
    i0.ɵɵdomProperty("id", "suggestion-" + ctx_r3.suggestions().length);
    i0.ɵɵattribute("aria-selected", ctx_r3.active() === ctx_r3.suggestions().length);
    i0.ɵɵadvance();
    i0.ɵɵtextInterpolate1(" Search for \u201C", ctx_r3.term(), "\u201D ");
} }
/**
 * The header search field, with a type-ahead.
 *
 * <p>Backed by the index's own suggestion query, which matches on prefix and
 * substring rather than on whole words. That is the difference between a list
 * that appears at "kur" and one that waits until "kurta" — by which point the
 * customer has typed the thing the list was meant to save them typing.
 *
 * <p>Three characters before the first request, and one request per pause in
 * typing rather than one per keystroke. A type-ahead that fires on every letter
 * sends five requests to answer one question, and the answers arrive out of
 * order.
 */
export class SearchBoxComponent {
    /** Below this the index has nothing useful to match on. */
    static MIN_TERM = 3;
    static DEBOUNCE_MS = 200;
    static MAX_SUGGESTIONS = 8;
    api = inject(SearchApi);
    router = inject(Router);
    context = inject(StoreContextService);
    isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
    term = signal('', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "term" }] : /* istanbul ignore next */ []));
    suggestions = signal([], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "suggestions" }] : /* istanbul ignore next */ []));
    open = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "open" }] : /* istanbul ignore next */ []));
    /** Which row the keyboard is on; -1 means the input itself. */
    active = signal(-1, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "active" }] : /* istanbul ignore next */ []));
    query = viewChild('query', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "query" }] : /* istanbul ignore next */ []));
    timer = null;
    request = 0;
    /**
     * The field is the source of truth on submit, not the signal.
     *
     * <p>The signal only updates on an `input` event, and plenty of things fill a
     * search box without firing one — browser autofill and password managers
     * among them. Submitting the signal would then search for nothing while the
     * customer looks at a field with their query in it.
     */
    currentTerm() {
        return (this.query()?.nativeElement.value ?? this.term()).trim();
    }
    /** The rows the keyboard can reach: every suggestion, plus "see all". */
    rowCount = computed(() => this.suggestions().length ? this.suggestions().length + 1 : 0, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "rowCount" }] : /* istanbul ignore next */ []));
    activeId = computed(() => this.active() >= 0 ? `suggestion-${this.active()}` : null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "activeId" }] : /* istanbul ignore next */ []));
    showing = computed(() => this.open() && this.suggestions().length > 0, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "showing" }] : /* istanbul ignore next */ []));
    onInput(event) {
        const value = event.target.value;
        this.term.set(value);
        this.active.set(-1);
        if (this.timer)
            clearTimeout(this.timer);
        if (value.trim().length < SearchBoxComponent.MIN_TERM) {
            this.suggestions.set([]);
            this.open.set(false);
            return;
        }
        // Browser-only: there is nothing to type into during a server render, and a
        // pending timer would hold the renderer open.
        if (!this.isBrowser)
            return;
        this.timer = setTimeout(() => void this.lookup(value.trim()), SearchBoxComponent.DEBOUNCE_MS);
    }
    async lookup(term) {
        const token = ++this.request;
        try {
            const found = await this.api.suggest(term, SearchBoxComponent.MAX_SUGGESTIONS);
            // A later keystroke owns the list now; this answer is to an old question.
            if (token !== this.request)
                return;
            this.suggestions.set(found);
            this.open.set(found.length > 0);
        }
        catch {
            // A failed lookup closes the list rather than showing a stale one. The
            // customer can still submit the search itself.
            if (token === this.request) {
                this.suggestions.set([]);
                this.open.set(false);
            }
        }
    }
    onKey(event) {
        if (event.key === 'Escape') {
            this.close();
            return;
        }
        if (!this.showing())
            return;
        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault(); // otherwise the caret jumps to the end of the field
            const step = event.key === 'ArrowDown' ? 1 : -1;
            const count = this.rowCount();
            const next = this.active() + step;
            this.active.set(next < -1 ? count - 1 : next >= count ? -1 : next);
            return;
        }
        if (event.key === 'Enter' && this.active() >= 0) {
            event.preventDefault();
            const picked = this.suggestions()[this.active()];
            if (picked)
                this.choose(picked);
            else
                this.runSearch(this.currentTerm());
        }
    }
    /**
     * Searches for the phrase the customer picked.
     *
     * <p>A suggestion is a phrase, not a product — "Kurtas" is a category and a
     * brand name matches a range — so this runs the search rather than guessing
     * at a single item behind it.
     */
    choose(suggestion) {
        this.runSearch(suggestion.value);
    }
    submit(event) {
        event.preventDefault();
        if (this.active() >= 0) {
            const picked = this.suggestions()[this.active()];
            if (picked) {
                this.choose(picked);
                return;
            }
        }
        this.runSearch(this.currentTerm());
    }
    seeAll() { this.runSearch(this.currentTerm()); }
    runSearch(term) {
        const query = term.trim();
        if (!query)
            return; // an empty search is not a question
        this.close();
        void this.router.navigate(this.context.route('search'), { queryParams: { q: query } });
    }
    /** Closes only when focus has genuinely left the box, not when it moves inside it. */
    onFocusOut(event) {
        const box = event.currentTarget;
        const next = event.relatedTarget;
        if (!next || !box.contains(next))
            this.close();
    }
    reopen() {
        if (this.suggestions().length)
            this.open.set(true);
    }
    close() {
        this.open.set(false);
        this.active.set(-1);
    }
    static ɵfac = function SearchBoxComponent_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || SearchBoxComponent)(); };
    static ɵcmp = /*@__PURE__*/ i0.ɵɵdefineComponent({ type: SearchBoxComponent, selectors: [["app-search-box"]], viewQuery: function SearchBoxComponent_Query(rf, ctx) { if (rf & 1) {
            i0.ɵɵviewQuerySignal(ctx.query, _c0, 5);
        } if (rf & 2) {
            i0.ɵɵqueryAdvance();
        } }, decls: 10, vars: 3, consts: [["query", ""], [1, "searchbox", 3, "focusout"], ["role", "search", 1, "search", 3, "submit"], ["for", "q", 1, "visually-hidden"], ["id", "q", "name", "q", "type", "search", "autocomplete", "off", "placeholder", "Search for kurtas, sarees, home\u2026", "role", "combobox", "aria-controls", "search-suggestions", "aria-autocomplete", "list", 3, "input", "keydown", "focus"], ["type", "submit", "aria-label", "Search", 1, "search-go"], ["aria-hidden", "true"], ["id", "search-suggestions", "role", "listbox", "aria-label", "Search suggestions", 1, "suggestions"], ["role", "option", 3, "id", "active"], ["role", "option", 1, "all", 3, "mousedown", "click", "id"], ["role", "option", 3, "mousedown", "click", "id"], ["alt", "", "width", "36", "height", "48", "loading", "lazy", "decoding", "async", 1, "thumb", 3, "src"], ["aria-hidden", "true", 1, "thumb", "placeholder"], [1, "phrase"], [1, "hits"]], template: function SearchBoxComponent_Template(rf, ctx) { if (rf & 1) {
            i0.ɵɵdomElementStart(0, "div", 1);
            i0.ɵɵdomListener("focusout", function SearchBoxComponent_Template_div_focusout_0_listener($event) { return ctx.onFocusOut($event); });
            i0.ɵɵdomElementStart(1, "form", 2);
            i0.ɵɵdomListener("submit", function SearchBoxComponent_Template_form_submit_1_listener($event) { return ctx.submit($event); });
            i0.ɵɵdomElementStart(2, "label", 3);
            i0.ɵɵtext(3, "Search products");
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(4, "input", 4, 0);
            i0.ɵɵdomListener("input", function SearchBoxComponent_Template_input_input_4_listener($event) { return ctx.onInput($event); })("keydown", function SearchBoxComponent_Template_input_keydown_4_listener($event) { return ctx.onKey($event); })("focus", function SearchBoxComponent_Template_input_focus_4_listener() { return ctx.reopen(); });
            i0.ɵɵdomElementEnd();
            i0.ɵɵdomElementStart(6, "button", 5)(7, "span", 6);
            i0.ɵɵtext(8, "\u2315");
            i0.ɵɵdomElementEnd()()();
            i0.ɵɵconditionalCreate(9, SearchBoxComponent_Conditional_9_Template, 5, 5, "ul", 7);
            i0.ɵɵdomElementEnd();
        } if (rf & 2) {
            i0.ɵɵadvance(4);
            i0.ɵɵattribute("aria-expanded", ctx.showing())("aria-activedescendant", ctx.activeId());
            i0.ɵɵadvance(5);
            i0.ɵɵconditional(ctx.showing() ? 9 : -1);
        } }, styles: ["//[_ngcontent-%COMP%]   Tokens[_ngcontent-%COMP%]   are[_ngcontent-%COMP%]   custom[_ngcontent-%COMP%]   properties[_ngcontent-%COMP%]   on[_ngcontent-%COMP%]   [_ngcontent-%COMP%]:root, so   they   resolve   at   runtime\n//   without   importing   anything   here.\n\n\n\n[_nghost-%COMP%] { display: block; flex: 1; max-width: 560px; margin-inline: auto; }\n.searchbox[_ngcontent-%COMP%] { position: relative; }\n\n\n\n.search[_ngcontent-%COMP%] { display: flex; border: 1px solid var(--%NS%c-border-strong);\n          background: var(--%NS%c-surface); }\n.search[_ngcontent-%COMP%]:focus-within { border-color: var(--%NS%c-accent); }\n.search[_ngcontent-%COMP%]   input[_ngcontent-%COMP%] { flex: 1; min-width: 0; padding: var(--%NS%s-3) var(--%NS%s-4); border: 0;\n                background: transparent; font: inherit; font-size: var(--%NS%t-sm);\n                color: var(--%NS%c-ink); }\n.search[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]:focus { outline: none; }\n.search[_ngcontent-%COMP%]   input[_ngcontent-%COMP%]::placeholder { color: var(--%NS%c-ink-muted); }\n.search-go[_ngcontent-%COMP%] { flex: none; width: 46px; border: 0; cursor: pointer;\n             background: var(--%NS%c-accent); color: #fff; font-size: var(--%NS%t-lg); }\n.search-go[_ngcontent-%COMP%]:hover { background: var(--%NS%c-accent-hover); }\n\n//[_ngcontent-%COMP%]   -------------------------------------------------------------[_ngcontent-%COMP%]   suggestions\n\n.suggestions[_ngcontent-%COMP%] { position: absolute; inset-inline: 0; top: calc(100% + 2px); z-index: 40;\n               background: var(--%NS%c-surface); border: 1px solid var(--%NS%c-border);\n               box-shadow: var(--%NS%shadow); list-style: none; margin: 0; padding: 0;\n               max-height: 70vh; overflow-y: auto; }\n\n.suggestions[_ngcontent-%COMP%]   li[_ngcontent-%COMP%] { display: grid; grid-template-columns: auto 1fr auto;\n                  align-items: center; gap: var(--%NS%s-3);\n                  padding: var(--%NS%s-2) var(--%NS%s-4); cursor: pointer;\n                  border-bottom: 1px solid var(--%NS%c-border); }\n.suggestions[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]:last-child { border-bottom: 0; }\n\n\n.suggestions[_ngcontent-%COMP%]   li[_ngcontent-%COMP%]:hover, .suggestions[_ngcontent-%COMP%]   li.active[_ngcontent-%COMP%] { background: var(--%NS%c-surface-warm); }\n\n.thumb[_ngcontent-%COMP%] { width: 36px; height: 48px; object-fit: cover; border-radius: var(--%NS%radius-sm);\n         background: var(--%NS%c-surface-sunk); flex: none; }\n.thumb.placeholder[_ngcontent-%COMP%] { border: 1px solid var(--%NS%c-border); }\n\n.phrase[_ngcontent-%COMP%] { font-size: var(--%NS%t-sm); color: var(--%NS%c-ink); overflow: hidden;\n          text-overflow: ellipsis; white-space: nowrap; }\n.hits[_ngcontent-%COMP%] { font-size: var(--%NS%t-xs); color: var(--%NS%c-ink-muted);\n        font-variant-numeric: tabular-nums; }\n\n.all[_ngcontent-%COMP%] { grid-template-columns: 1fr; font-size: var(--%NS%t-xs); text-transform: uppercase;\n       letter-spacing: var(--%NS%track-wide); color: var(--%NS%c-accent);\n       background: var(--%NS%c-surface-sunk); padding-block: var(--%NS%s-3); }\n\n@media (max-width: 860px) { [_nghost-%COMP%] { display: none; } }"] });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(SearchBoxComponent, [{
        type: Component,
        args: [{ selector: 'app-search-box', changeDetection: ChangeDetectionStrategy.OnPush, template: "<div class=\"searchbox\" (focusout)=\"onFocusOut($event)\">\n  <form class=\"search\" role=\"search\" (submit)=\"submit($event)\">\n    <label class=\"visually-hidden\" for=\"q\">Search products</label>\n    <input #query id=\"q\" name=\"q\" type=\"search\" autocomplete=\"off\"\n           placeholder=\"Search for kurtas, sarees, home\u2026\"\n           role=\"combobox\" aria-controls=\"search-suggestions\" aria-autocomplete=\"list\"\n           [attr.aria-expanded]=\"showing()\"\n           [attr.aria-activedescendant]=\"activeId()\"\n           (input)=\"onInput($event)\" (keydown)=\"onKey($event)\" (focus)=\"reopen()\">\n    <button type=\"submit\" class=\"search-go\" aria-label=\"Search\">\n      <span aria-hidden=\"true\">\u2315</span>\n    </button>\n  </form>\n\n  @if (showing()) {\n    <ul class=\"suggestions\" id=\"search-suggestions\" role=\"listbox\"\n        aria-label=\"Search suggestions\">\n      @for (suggestion of suggestions(); track suggestion.value; let i = $index) {\n        <!-- mousedown is swallowed so the field keeps focus long enough for the\n             click to land; without it focusout closes the list first. -->\n        <li role=\"option\" [id]=\"'suggestion-' + i\"\n            [attr.aria-selected]=\"i === active()\" [class.active]=\"i === active()\"\n            (mousedown)=\"$event.preventDefault()\" (click)=\"choose(suggestion)\">\n          <!-- One representative product's photo, not the phrase's own \u2014 a\n               brand or category name has no image of its own to show. -->\n          @if (suggestion.imageUrl) {\n            <img class=\"thumb\" [src]=\"suggestion.imageUrl\" alt=\"\" width=\"36\" height=\"48\"\n                 loading=\"lazy\" decoding=\"async\">\n          } @else {\n            <span class=\"thumb placeholder\" aria-hidden=\"true\"></span>\n          }\n          <span class=\"phrase\">{{ suggestion.value }}</span>\n          <!-- What the phrase would actually find. One result and forty are\n               different offers, and without the number they look the same. -->\n          <span class=\"hits\">{{ suggestion.hits }}</span>\n        </li>\n      }\n\n      <li class=\"all\" role=\"option\" [id]=\"'suggestion-' + suggestions().length\"\n          [attr.aria-selected]=\"active() === suggestions().length\"\n          [class.active]=\"active() === suggestions().length\"\n          (mousedown)=\"$event.preventDefault()\" (click)=\"seeAll()\">\n        Search for &ldquo;{{ term() }}&rdquo;\n      </li>\n    </ul>\n  }\n</div>\n", styles: ["// Tokens are custom properties on :root, so they resolve at runtime\n// without importing anything here.\n\n/* The host is the flex child of the brand row, so it carries the sizing; the\n   inner wrapper only needs to be a positioning context for the dropdown. */\n:host { display: block; flex: 1; max-width: 560px; margin-inline: auto; }\n.searchbox { position: relative; }\n\n/* The field keeps the header's rectangle-plus-button treatment: it is the same\n   control, now with a list hanging off it. */\n.search { display: flex; border: 1px solid var(--c-border-strong);\n          background: var(--c-surface); }\n.search:focus-within { border-color: var(--c-accent); }\n.search input { flex: 1; min-width: 0; padding: var(--s-3) var(--s-4); border: 0;\n                background: transparent; font: inherit; font-size: var(--t-sm);\n                color: var(--c-ink); }\n.search input:focus { outline: none; }\n.search input::placeholder { color: var(--c-ink-muted); }\n.search-go { flex: none; width: 46px; border: 0; cursor: pointer;\n             background: var(--c-accent); color: #fff; font-size: var(--t-lg); }\n.search-go:hover { background: var(--c-accent-hover); }\n\n// ------------------------------------------------------------- suggestions\n/* Above the mega menu, which is sticky and would otherwise cover the list. */\n.suggestions { position: absolute; inset-inline: 0; top: calc(100% + 2px); z-index: 40;\n               background: var(--c-surface); border: 1px solid var(--c-border);\n               box-shadow: var(--shadow); list-style: none; margin: 0; padding: 0;\n               max-height: 70vh; overflow-y: auto; }\n\n.suggestions li { display: grid; grid-template-columns: auto 1fr auto;\n                  align-items: center; gap: var(--s-3);\n                  padding: var(--s-2) var(--s-4); cursor: pointer;\n                  border-bottom: 1px solid var(--c-border); }\n.suggestions li:last-child { border-bottom: 0; }\n/* One highlight for hover and keyboard alike: they mean the same thing here,\n   and two different treatments invite the customer to wonder what differs. */\n.suggestions li:hover, .suggestions li.active { background: var(--c-surface-warm); }\n\n.thumb { width: 36px; height: 48px; object-fit: cover; border-radius: var(--radius-sm);\n         background: var(--c-surface-sunk); flex: none; }\n.thumb.placeholder { border: 1px solid var(--c-border); }\n\n.phrase { font-size: var(--t-sm); color: var(--c-ink); overflow: hidden;\n          text-overflow: ellipsis; white-space: nowrap; }\n.hits { font-size: var(--t-xs); color: var(--c-ink-muted);\n        font-variant-numeric: tabular-nums; }\n\n.all { grid-template-columns: 1fr; font-size: var(--t-xs); text-transform: uppercase;\n       letter-spacing: var(--track-wide); color: var(--c-accent);\n       background: var(--c-surface-sunk); padding-block: var(--s-3); }\n\n@media (max-width: 860px) { :host { display: none; } }\n"] }]
    }], null, { query: [{ type: i0.ViewChild, args: ['query', { isSignal: true }] }] }); })();
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassDebugInfo(SearchBoxComponent, { className: "SearchBoxComponent", filePath: "src/app/shared/search-box/search-box.ts", lineNumber: 26 }); })();
