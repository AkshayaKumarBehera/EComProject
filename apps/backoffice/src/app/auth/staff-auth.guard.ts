import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { StaffAuthStore } from './staff-auth.store';
import { StaffRole } from './staff.models';

/**
 * Keeps the back office behind a signed-in operator, and behind the right
 * one — a route can declare `data: { roles: [...] }` to also require a
 * specific role, mirroring the backend's own `SecurityConfig` rules so a
 * merchandiser never even sees a nav item or page shell for stock counts
 * the server would refuse anyway.
 */
export const staffAuthGuard: CanActivateFn = (route) => {
  const auth = inject(StaffAuthStore);
  const router = inject(Router);

  if (!auth.isSignedIn()) return router.createUrlTree(['/backoffice/login']);

  const required = route.data['roles'] as StaffRole[] | undefined;
  if (required && !auth.has(...required)) return router.createUrlTree(['/backoffice']);

  return true;
};
