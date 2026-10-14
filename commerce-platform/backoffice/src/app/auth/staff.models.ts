/**
 * The roles seeded on the backend (V20__role_permission_model.sql) — the
 * original four plus the wider vocabulary from the RBAC brief. No route or
 * nav item in this app gates on the newer ten yet, but a profile can now
 * legitimately carry one, so the type needs to recognise it.
 *
 * <p>A role created at runtime through `/staff/roles` (a genuinely
 * open-ended code) won't appear here — this union is a known-roles allow
 * list for compile-time route/nav checks, not a mirror of the `role` table.
 */
export type StaffRole =
  | 'ADMIN' | 'MERCHANDISER' | 'INVENTORY' | 'CUSTOMER_SERVICE'
  | 'SUPER_ADMIN' | 'CATALOG_MANAGER' | 'PRODUCT_MANAGER' | 'ORDER_MANAGER'
  | 'INVENTORY_MANAGER' | 'MARKETING_MANAGER' | 'CUSTOMER_SUPPORT'
  | 'FINANCE_MANAGER' | 'CONTENT_MANAGER' | 'REPORT_VIEWER' | 'MEDIA_MANAGER';

export interface StaffProfile {
  readonly id: string;
  readonly email: string;
  readonly displayName: string;
  readonly status: string;
  readonly roles: readonly StaffRole[];
}

/** An identity provider the back office can sign in with, from `GET /staff/auth/sso/providers`. */
export interface SsoProvider {
  readonly code: string;
  readonly name: string;
}

export interface StaffAuthTokens {
  readonly customerId: string; // the staff user's id — shared DTO shape with the shopper login
  readonly accessToken: string;
  readonly expiresInSeconds: number;
  readonly refreshToken: string;
}
