import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthStore } from './auth.store';

/**
 * Attaches the bearer token when the customer is signed in.
 *
 * <p>Only when signed in. Sending `Bearer null` is rejected by Spring Security as
 * a malformed token rather than treated as anonymous, which would turn every
 * guest request — browsing, cart, checkout — into a 401.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/account') && !req.url.startsWith('/storefront')
      && !req.url.startsWith('/graphql')) {
    return next(req);
  }

  const token = inject(AuthStore).accessToken();
  return token
    ? next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))
    : next(req);
};
