export type StaffRole = 'ADMIN' | 'MERCHANDISER' | 'INVENTORY' | 'CUSTOMER_SERVICE';

export interface StaffProfile {
  readonly id: string;
  readonly email: string;
  readonly displayName: string;
  readonly status: string;
  readonly roles: readonly StaffRole[];
}

export interface StaffAuthTokens {
  readonly customerId: string; // the staff user's id — shared DTO shape with the shopper login
  readonly accessToken: string;
  readonly expiresInSeconds: number;
  readonly refreshToken: string;
}
