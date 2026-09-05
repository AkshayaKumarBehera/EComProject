import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { StaffAuthStore } from './staff-auth.store';

/**
 * Attaches the operator's bearer token to back-office calls only.
 *
 * <p>Scoped to `/staff` and `/admin` so it can never collide with the
 * shopper's own `authInterceptor` — a browser could plausibly be signed in
 * as both a customer and an operator at once, and each token must only ever
 * reach the routes it was issued for.
 */
export const staffAuthInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/staff') && !req.url.startsWith('/admin')) {
    return next(req);
  }

  const token = inject(StaffAuthStore).accessToken();
  return token
    ? next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))
    : next(req);
};
