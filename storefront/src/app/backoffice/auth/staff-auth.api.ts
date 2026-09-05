import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { StaffAuthTokens, StaffProfile } from './staff.models';

/** The staff sign-in and operator-management endpoints, under `/staff` rather than `/auth`. */
@Injectable({ providedIn: 'root' })
export class StaffAuthApi {

  private readonly http = inject(HttpClient);

  login(email: string, password: string): Promise<StaffAuthTokens> {
    return firstValueFrom(this.http.post<StaffAuthTokens>('/staff/auth/login', { email, password }));
  }

  logout(refreshToken: string): Promise<void> {
    return firstValueFrom(this.http.post<void>('/staff/auth/logout', { refreshToken }));
  }

  /**
   * Who am I. Takes the token explicitly rather than relying on the auth
   * interceptor: this is called mid-sign-in, before the store has anywhere to
   * read a token from, so the interceptor would send this unauthenticated.
   */
  me(token: string): Promise<StaffProfile> {
    return firstValueFrom(this.http.get<StaffProfile>('/staff/me',
      { headers: { Authorization: `Bearer ${token}` } }));
  }

  operators(): Promise<StaffProfile[]> {
    return firstValueFrom(this.http.get<StaffProfile[]>('/staff/operators'));
  }

  createOperator(email: string, password: string, firstName: string, lastName: string,
                 roles: readonly string[]): Promise<StaffProfile> {
    return firstValueFrom(this.http.post<StaffProfile>('/staff/operators',
      { email, password, firstName, lastName, roles }));
  }

  setRoles(id: string, roles: readonly string[]): Promise<void> {
    return firstValueFrom(this.http.put<void>(`/staff/operators/${id}/roles`, { roles }));
  }

  suspend(id: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/staff/operators/${id}/suspend`, {}));
  }
}
