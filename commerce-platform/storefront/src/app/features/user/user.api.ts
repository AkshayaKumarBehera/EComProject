import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Address, AddressInput, AuthTokens, CaptchaChallenge, CustomerProfile } from './user.models';

/**
 * Authentication and profile endpoints.
 *
 * <p>The OTP endpoints return 202 whether or not the identifier is registered,
 * which is deliberate on the server side — so this client must not treat a
 * success as proof an account exists, and the UI never says "no such number".
 */
@Injectable({ providedIn: 'root' })
export class UserApi {

  private readonly http = inject(HttpClient);

  requestLoginOtp(phone: string): Promise<void> {
    return firstValueFrom(this.http.post<void>('/auth/otp/request', { phone }));
  }

  loginWithOtp(phone: string, otp: string): Promise<AuthTokens> {
    return firstValueFrom(this.http.post<AuthTokens>('/auth/otp/verify', { phone, otp }));
  }

  loginWithPassword(email: string, password: string): Promise<AuthTokens> {
    return firstValueFrom(this.http.post<AuthTokens>('/auth/login', { email, password }));
  }

  /**
   * @param captchaToken the solved challenge, for a store that requires one. Left out
   *        of the body when there is none, so a store without a captcha sees the
   *        request it always did.
   */
  requestRegistrationOtp(phone: string, captchaToken: string | null = null): Promise<void> {
    return firstValueFrom(this.http.post<void>('/auth/register/otp',
      captchaToken ? { phone, captchaToken } : { phone }));
  }

  /** Whether this store asks for a captcha at sign-up, and which provider draws it. */
  captcha(): Promise<CaptchaChallenge> {
    return firstValueFrom(this.http.get<CaptchaChallenge>('/auth/captcha'));
  }

  register(input: { phone: string; otp: string; email: string;
                    firstName: string; lastName?: string }): Promise<AuthTokens> {
    return firstValueFrom(this.http.post<AuthTokens>('/auth/register', input));
  }

  forgotPassword(email: string): Promise<void> {
    return firstValueFrom(this.http.post<void>('/auth/password/forgot', { email }));
  }

  profile(): Promise<CustomerProfile> {
    return firstValueFrom(this.http.get<CustomerProfile>('/account/profile'));
  }

  updateProfile(input: { firstName: string; lastName: string; email: string;
                         preferredLocale?: string }): Promise<CustomerProfile> {
    return firstValueFrom(this.http.put<CustomerProfile>('/account/profile', input));
  }

  addresses(): Promise<Address[]> {
    return firstValueFrom(this.http.get<Address[]>('/account/addresses'));
  }

  addAddress(input: AddressInput): Promise<Address> {
    return firstValueFrom(this.http.post<Address>('/account/addresses', input));
  }

  updateAddress(id: string, input: AddressInput): Promise<Address> {
    return firstValueFrom(this.http.put<Address>(`/account/addresses/${id}`, input));
  }

  deleteAddress(id: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/account/addresses/${id}`));
  }

  setDefaultShipping(id: string): Promise<void> {
    return firstValueFrom(
      this.http.put<void>(`/account/addresses/${id}/default-shipping`, {}));
  }

  setDefaultBilling(id: string): Promise<void> {
    return firstValueFrom(
      this.http.put<void>(`/account/addresses/${id}/default-billing`, {}));
  }

  logout(refreshToken: string): Promise<void> {
    return firstValueFrom(this.http.post<void>('/auth/logout', { refreshToken }));
  }
}
