import { PLATFORM_ID, REQUEST, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { DOCUMENT, isPlatformBrowser } from '@angular/common';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { storeContextInterceptor } from './core/store-context.interceptor';
import { StoreContextApi } from './core/store-context.api';
import { StoreContextService } from './core/store-context';
import { CommerceContextService } from './core/commerce-context';
import { ThemeService } from './core/theme.service';
import { authInterceptor } from './features/user/auth.interceptor';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { provideClientHydration } from '@angular/platform-browser';
/**
 * The URL being rendered, from whichever side is rendering it.
 *
 * <p>The browser has `location`; the server does not, and reaching for it there
 * throws. Under SSR the URL arrives on the `REQUEST` token instead — without
 * this branch the server would resolve every request to the default store and
 * then hand the browser HTML that hydration immediately contradicts.
 */
function currentPath() {
    const request = inject(REQUEST, { optional: true });
    if (request)
        return new URL(request.url).pathname;
    return inject(DOCUMENT).location?.pathname ?? '/';
}
/**
 * Resolves which store this URL belongs to, and its theme, before the app
 * renders.
 *
 * <p>An initializer rather than something a component does on init, because
 * both have to be settled before first paint. Applied later, the shopper
 * watches one brand's colours repaint into another's — and every request the
 * page fires meanwhile would carry the wrong `X-Store`, reading the wrong
 * store's catalogue and prices.
 *
 * <p>The default theme is applied first and the store's own overwrites it once
 * read, so an unreadable store context renders a correct storefront in the
 * default brand rather than a blank screen. `StoreContextApi` owns the deadline
 * and never rejects; see its note on why that timeout cancels the request.
 */
function storeInitializer() {
    const api = inject(StoreContextApi);
    const context = inject(StoreContextService);
    const theme = inject(ThemeService);
    const commerce = inject(CommerceContextService);
    const document = inject(DOCUMENT);
    const platformId = inject(PLATFORM_ID);
    const initialPath = currentPath();
    const scope = StoreContextService.scopeOf(initialPath);
    const prefix = scope.storefront;
    theme.apply(null);
    // Before the network, not after it. The URL already names the storefront, and
    // adopting it now means a read that fails or times out still leaves every
    // link on the page pointing somewhere real — see `assumeUrlPrefix`.
    context.assumeUrlPrefix(prefix);
    return Promise.all([api.current(prefix), api.sites()]).then(([resolved, sites]) => {
        if (resolved) {
            context.adopt(resolved);
            theme.apply(resolved.themeCode);
        }
        context.adoptSites(sites);
        // Second, not in parallel: the commerce read carries `X-Store`, which the
        // interceptor can only attach once the store above has been adopted. Run
        // together, it would resolve against the default store and the shopper would
        // see one site's markets on another site's pages.
        return commerce.load(scope.country ? { country: scope.country } : null).then(() => {
            // Old bookmarks such as /apparel remain valid, but the address bar and all
            // generated links become canonical once the server supplies the scope.
            const canonical = context.path(...scope.tail);
            const window = isPlatformBrowser(platformId) ? document.defaultView : null;
            if (window && typeof window.history?.replaceState === 'function'
                && canonical !== window.location.pathname) {
                window.history.replaceState(window.history.state, '', canonical + window.location.search + window.location.hash);
            }
        });
    });
}
export const appConfig = {
    providers: [
        provideBrowserGlobalErrorListeners(),
        provideRouter(routes, withComponentInputBinding()),
        // withFetch is required for SSR: the XHR backend has no server implementation.
        provideHttpClient(withFetch(), withInterceptors([storeContextInterceptor, authInterceptor])),
        provideClientHydration(),
        provideAppInitializer(storeInitializer)
    ]
};
