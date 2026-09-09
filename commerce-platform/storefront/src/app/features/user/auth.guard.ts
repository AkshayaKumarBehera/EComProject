import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from './auth.store';
import { StoreContextService } from '../../core/store-context';

/**
 * Keeps signed-out visitors out of the account area.
 *
 * <p>A convenience, not a security control. The token is what actually protects
 * the data, and every account endpoint rejects an unauthenticated call with 401
 * — a guard that could be bypassed by editing the URL would protect nothing.
 * What it does is avoid rendering an account page that can only fill itself with
 * errors.
 */
export const signedInGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  if (auth.isSignedIn()) return true;

  const market = inject(StoreContextService).market().urlPrefix;
  return inject(Router).createUrlTree([market, 'sign-in']);
};
