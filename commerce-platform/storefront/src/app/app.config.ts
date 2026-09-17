import { ApplicationConfig, REQUEST, inject, provideAppInitializer,
         provideBrowserGlobalErrorListeners } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { storeContextInterceptor } from './core/store-context.interceptor';
import { StoreContextApi } from './core/store-context.api';
import { StoreContextService } from './core/store-context';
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
function currentPath(): string {
  const request = inject(REQUEST, { optional: true });
  if (request) return new URL(request.url).pathname;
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
function storeInitializer(): Promise<void> {
  const api = inject(StoreContextApi);
  const context = inject(StoreContextService);
  const theme = inject(ThemeService);
  const prefix = StoreContextService.prefixOf(currentPath());
  theme.apply(null);

  return Promise.all([api.current(prefix), api.sites()]).then(([resolved, sites]) => {
    if (resolved) {
      context.adopt(resolved);
      theme.apply(resolved.themeCode);
    }
    context.adoptSites(sites);
  });
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    // withFetch is required for SSR: the XHR backend has no server implementation.
    provideHttpClient(withFetch(),
      withInterceptors([storeContextInterceptor, authInterceptor])),
    provideClientHydration(),
    provideAppInitializer(storeInitializer)
  ]
};
