import { Injectable, computed, inject, signal } from '@angular/core';
import { CommerceContextApi } from './commerce-context.api';
import { safeStorage } from './safe-storage';
import * as i0 from "@angular/core";
const NO_SELECTION = {
    marketCode: null, currency: null, language: null, country: null,
};
/**
 * Where the selection is kept between visits.
 *
 * <p>`localStorage`, deliberately, and not a cookie: a cookie travels with every
 * request to every URL, so the same URL would serve different prices to
 * different people and no shared cache in front of the app could hold a page.
 * Local storage keeps the choice on the device and turns it into explicit
 * request headers, which a cache can vary on.
 */
const SELECTION_KEY = 'kala.commerce-selection';
/**
 * The header names, as constants rather than as something the server tells us.
 *
 * <p>They used to be read from the context response, which meant the very first
 * request — the one that fetches the context — could not carry a stored
 * selection: the names were not known yet. A shopper who had chosen the US
 * market was therefore served the default market's prices on every first page
 * load, and only switched after the app had already rendered.
 *
 * <p>These are a fixed part of the API contract, so they belong in the client
 * the same way the URL does. The server still returns them; that is now a
 * cross-check rather than the source.
 */
export const SELECTION_HEADERS = {
    market: 'X-Market',
    currency: 'X-Currency',
    language: 'X-Language',
    country: 'X-Country',
};
/**
 * The commerce context — market, country, currency, language — and the one place
 * the shopper changes it.
 *
 * <p>Separate from `StoreContextService`, which owns brand identity and the URL
 * prefix. That one answers "which site is this"; this one answers "what am I
 * buying under", and only the second reprices a cart.
 *
 * <h2>The server decides, always</h2>
 *
 * Nothing here is adopted because it was picked. A selection is sent, the server
 * validates it against what the market actually offers, and what comes back is
 * what gets rendered. A stored selection for a currency a market has since
 * dropped therefore corrects itself on the next load instead of showing prices
 * in a currency nobody configured.
 */
export class CommerceContextService {
    api = inject(CommerceContextApi);
    _context = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_context" }] : /* istanbul ignore next */ []));
    _selection = signal(NO_SELECTION, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_selection" }] : /* istanbul ignore next */ []));
    _busy = signal(false, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_busy" }] : /* istanbul ignore next */ []));
    _error = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_error" }] : /* istanbul ignore next */ []));
    _lastCartImpact = signal(null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "_lastCartImpact" }] : /* istanbul ignore next */ []));
    context = this._context.asReadonly();
    busy = this._busy.asReadonly();
    /** The message from a refused selection, for the selector to show in place. */
    error = this._error.asReadonly();
    /** What the last market switch did to the cart; null when nothing was moved. */
    lastCartImpact = this._lastCartImpact.asReadonly();
    marketCode = computed(() => this._context()?.marketCode ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "marketCode" }] : /* istanbul ignore next */ []));
    country = computed(() => this._context()?.country ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "country" }] : /* istanbul ignore next */ []));
    marketUrlPrefix = computed(() => this._context()?.marketUrlPrefix ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "marketUrlPrefix" }] : /* istanbul ignore next */ []));
    currency = computed(() => this._context()?.currency ?? '', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "currency" }] : /* istanbul ignore next */ []));
    language = computed(() => this._context()?.language ?? '', /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "language" }] : /* istanbul ignore next */ []));
    markets = computed(() => this._context()?.markets ?? [], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "markets" }] : /* istanbul ignore next */ []));
    currencies = computed(() => this._context()?.supportedCurrencies ?? [], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "currencies" }] : /* istanbul ignore next */ []));
    languages = computed(() => this._context()?.supportedLanguages ?? [], /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "languages" }] : /* istanbul ignore next */ []));
    /** True once a market-aware site has answered; the selectors stay hidden until then. */
    resolved = computed(() => this._context()?.marketCode != null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "resolved" }] : /* istanbul ignore next */ []));
    market = computed(() => this.markets().find(m => m.code === this.marketCode()) ?? null, /* @ts-ignore */
    ...(ngDevMode ? [{ debugName: "market" }] : /* istanbul ignore next */ []));
    /**
     * The headers that carry the stored selection.
     *
     * <p>Read by the HTTP interceptor on every call. They come from the stored
     * selection rather than from the resolved context on purpose: echoing the
     * resolved value back would pin the context to whatever was resolved once,
     * and a market that later changed its default could never take effect.
     */
    selectionHeaders() {
        const selection = this._selection();
        const headers = {};
        // No dependency on a resolved context: these have to be available on the
        // request that resolves it, or a saved choice never reaches the server in
        // time to decide the first render.
        if (selection.marketCode)
            headers[SELECTION_HEADERS.market] = selection.marketCode;
        if (selection.currency)
            headers[SELECTION_HEADERS.currency] = selection.currency;
        if (selection.language)
            headers[SELECTION_HEADERS.language] = selection.language;
        if (selection.country)
            headers[SELECTION_HEADERS.country] = selection.country;
        return headers;
    }
    /**
     * Reads the context for this request, sending whatever was stored.
     *
     * <p>Never rejects: a site whose markets are not configured yet still has a
     * catalogue, and the selectors are what disappear, not the page.
     */
    async load(urlScope) {
        // Read before the request, not after it: the interceptor turns this into
        // headers, and the context read is itself the request that needs them.
        const stored = readStoredSelection();
        this._selection.set(urlScope ? {
            ...stored,
            country: asCode(urlScope.country)?.toUpperCase() ?? null,
        } : stored);
        const context = await this.api.current();
        if (!context)
            return;
        this._context.set(context);
        this.reconcile(context);
    }
    /**
     * Drops stored choices the server did not honour.
     *
     * <p>A market that was archived, a currency a market stopped offering — the
     * server silently resolves something else, and a stored value that keeps
     * losing is a value that will be re-sent on every request forever. Clearing it
     * lets the market's own default take over, which is what the shopper is
     * actually being shown.
     */
    reconcile(context) {
        const selection = this._selection();
        const honoured = {
            marketCode: marketMatches(selection.marketCode, context),
            currency: matches(selection.currency, context.currency),
            language: matches(selection.language, context.language),
            country: matches(selection.country, context.country),
        };
        if (honoured.marketCode === selection.marketCode
            && honoured.currency === selection.currency
            && honoured.language === selection.language
            && honoured.country === selection.country) {
            return;
        }
        this.remember(honoured);
    }
    /**
     * Applies a selection.
     *
     * @param cartId the shopper's cart, when there is one. Passing it is what
     *        makes a market switch reprice the bag — and what makes the outcome
     *        visible. Omitting it on a market switch would leave a cart priced in
     *        the market the shopper just left.
     * @returns the cart impact when the switch moved a cart, else null.
     */
    async select(selection) {
        this._busy.set(true);
        this._error.set(null);
        try {
            const marketChanging = !!selection.marketCode
                && selection.marketCode.toLowerCase() !== (this.marketCode() ?? '').toLowerCase();
            const changed = await this.api.select({
                marketCode: selection.marketCode ?? this.marketCode() ?? undefined,
                currency: selection.currency
                    ?? (marketChanging ? undefined : this._selection().currency ?? undefined),
                language: selection.language
                    ?? (marketChanging ? undefined : this._selection().language ?? undefined),
                country: selection.country ?? this._selection().country ?? undefined,
                cartId: selection.cartId,
            });
            this._context.set(changed.context);
            this._lastCartImpact.set(changed.cart);
            // Only what the customer actually chose, and only after the server
            // accepted it. Storing the whole resolved context would pin values they
            // never picked — a market switch would freeze the currency and language
            // that happened to resolve alongside it, and the market's own defaults
            // could never take effect again.
            const current = this._selection();
            this.remember({
                marketCode: selection.marketCode ? changed.context.marketCode : current.marketCode,
                currency: selection.currency ? changed.context.currency
                    : marketChanging ? null : current.currency,
                language: selection.language ? changed.context.language
                    : marketChanging ? null : current.language,
                country: selection.country ? changed.context.country : current.country,
            });
            return changed.cart;
        }
        catch (error) {
            this._error.set(messageOf(error));
            throw error;
        }
        finally {
            this._busy.set(false);
        }
    }
    /** Clears the stored choice, so the market's own defaults apply again. */
    reset() {
        this._selection.set(NO_SELECTION);
        safeStorage.remove(SELECTION_KEY);
    }
    /** Dismisses the cart-impact notice once the shopper has seen it. */
    acknowledgeCartImpact() {
        this._lastCartImpact.set(null);
    }
    remember(selection) {
        this._selection.set(selection);
        safeStorage.write(SELECTION_KEY, JSON.stringify(selection));
    }
    static ɵfac = function CommerceContextService_Factory(__ngFactoryType__) { return new (__ngFactoryType__ || CommerceContextService)(); };
    static ɵprov = /*@__PURE__*/ i0.ɵɵdefineInjectable({ token: CommerceContextService, factory: CommerceContextService.ɵfac, providedIn: 'root' });
}
(() => { (typeof ngDevMode === "undefined" || ngDevMode) && i0.ɵsetClassMetadata(CommerceContextService, [{
        type: Injectable,
        args: [{ providedIn: 'root' }]
    }], null, null); })();
/**
 * A stored selection is untrusted input like any other — it survives across
 * deploys and can be edited by hand. Only the three known string fields are
 * taken, and anything unparseable degrades to "no preference" rather than
 * throwing during bootstrap.
 */
function readStoredSelection() {
    const raw = safeStorage.read(SELECTION_KEY);
    if (!raw)
        return NO_SELECTION;
    try {
        const parsed = JSON.parse(raw);
        return {
            marketCode: asCode(parsed.marketCode),
            currency: asCode(parsed.currency),
            language: asCode(parsed.language),
            country: asCode(parsed.country),
        };
    }
    catch {
        return NO_SELECTION;
    }
}
/**
 * Header values, so they must not carry control characters — a newline in a
 * header value is a response-splitting attempt, and the browser would reject the
 * request outright. The server validates the value's meaning; this only makes
 * sure it is a plausible code before it is sent at all.
 */
function asCode(value) {
    if (typeof value !== 'string')
        return null;
    const trimmed = value.trim();
    return /^[A-Za-z0-9_-]{1,40}$/.test(trimmed) ? trimmed : null;
}
/** The stored value when the server honoured it, else null so it stops being sent. */
function matches(stored, resolved) {
    if (!stored)
        return null;
    return stored.toLowerCase() === (resolved ?? '').toLowerCase() ? stored : null;
}
function marketMatches(stored, context) {
    if (!stored)
        return null;
    const candidate = stored.toLowerCase();
    return candidate === (context.marketCode ?? '').toLowerCase()
        || candidate === (context.marketUrlPrefix ?? '').toLowerCase()
        ? context.marketCode : null;
}
function messageOf(error) {
    const detail = error?.error?.detail;
    return detail ?? 'That selection could not be applied. Please try again.';
}
