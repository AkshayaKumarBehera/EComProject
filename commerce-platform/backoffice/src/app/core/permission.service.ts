import { Injectable, inject } from '@angular/core';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { StaffRole } from '../auth/staff.models';

/**
 * The one place that decides "can this operator do X."
 *
 * <p>Today that's role membership, mirroring the backend's own
 * `hasRole`/`hasAnyRole` checks in `SecurityConfig` exactly. The backend now
 * also has a real per-permission model (`role.permissionCodes`, via
 * `/staff/roles`) that nothing here consumes yet — see
 * `wave5-backoffice-architecture.md` §9 for why that's deliberate. The point
 * of routing every check through this one method is that when a route-level
 * role check becomes a permission-level one, this is the only file that
 * changes; no template or route guard anywhere else references a role
 * directly.
 */
@Injectable({ providedIn: 'root' })
export class PermissionService {
  private readonly auth = inject(StaffAuthStore);

  /** No roles named means "anyone signed in" — the same convention the route guard already uses. */
  canAccess(roles?: readonly StaffRole[]): boolean {
    return !roles || roles.length === 0 || this.auth.has(...roles);
  }
}
