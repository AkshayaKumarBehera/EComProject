import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { StoreContextService } from './store-context';
import { CommerceContextService } from './commerce-context';

/**
 * Attaches the store to every API call.
 *
 * <p>The backend refuses any storefront request without `X-Store` — a forgotten
 * scope there is a cross-brand data leak rather than a cosmetic bug — so this
 * runs centrally instead of being remembered at each call site.
 *
 * <p>Authentication is a separate interceptor in `features/user`: a request needs
 * a store whether or not anyone is signed in, and keeping the two apart means
 * `core` has no opinion about auth at all.
 */
export const storeContextInterceptor: HttpInterceptorFn = (req, next) => {
  // Only our own API: adding these headers to a third-party request would leak
  // which store a customer is browsing, and can trip CORS preflight.
  if (!req.url.startsWith('/api') && !req.url.startsWith('/storefront')
      && !req.url.startsWith('/account') && !req.url.startsWith('/auth')
      && !req.url.startsWith('/graphql')) {
    return next(req);
  }

  const context = inject(StoreContextService);
  const commerce = inject(CommerceContextService);
  return next(req.clone({
    setHeaders: {
      'X-Store': context.storeCode(),
      'Accept-Language': context.locale(),
      // The shopper's own market, currency and language, when they have chosen
      // any. Sent as headers rather than held in a cookie so the same URL still
      // serves the same page to a shared cache; the server treats each one as a
      // candidate and validates it against the market before honouring it.
      ...commerce.selectionHeaders(),
    },
  }));
};
