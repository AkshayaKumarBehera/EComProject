import { Injectable, signal, computed, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from '../core/safe-storage';
import { StaffAuthApi } from './staff-auth.api';
import { StaffAuthTokens, StaffProfile, StaffRole } from './staff.models';

interface Session {
  readonly accessToken: string;
  readonly refreshToken: string;
  readonly expiresAt: number;
  readonly profile: StaffProfile;
}

/**
 * The signed-in operator's session.
 *
 * <p>A separate key and a separate store from the shopper's `AuthStore` —
 * kept in a different table (`staff_user` vs `customer`) with a different
 * token type (`typ: staff`) server-side, so the two must never merge or a
 * browser signed in as both would send the wrong bearer token to the wrong
 * endpoint.
 */
@Injectable({ providedIn: 'root' })
export class StaffAuthStore {

  private static readonly KEY = 'kala.staff.auth';

  private readonly api = inject(StaffAuthApi);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly _session = signal<Session | null>(null);

  readonly profile = computed(() => this._session()?.profile ?? null);
  readonly isSignedIn = computed(() => this._session() !== null);
  readonly roles = computed<readonly StaffRole[]>(() => this._session()?.profile.roles ?? []);

  constructor() {
    if (this.isBrowser) this.restore();
  }

  accessToken(): string | null {
    return this._session()?.accessToken ?? null;
  }

  has(...anyOf: StaffRole[]): boolean {
    const mine = this.roles();
    return anyOf.some(role => mine.includes(role));
  }

  async signIn(email: string, password: string): Promise<void> {
    await this.begin(await this.api.login(email, password));
  }

  /**
   * Finishes a single-sign-on sign-in. The session it creates is the one a password
   * sign-in creates: from here nothing downstream can tell the two apart.
   */
  async signInWithTicket(ticket: string): Promise<void> {
    await this.begin(await this.api.ssoExchange(ticket));
  }

  private async begin(tokens: StaffAuthTokens): Promise<void> {
    const profile = await this.api.me(tokens.accessToken);
    const session: Session = {
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      expiresAt: Date.now() + tokens.expiresInSeconds * 1000,
      profile,
    };
    this._session.set(session);
    this.persist(session);
  }

  async signOut(): Promise<void> {
    const refreshToken = this._session()?.refreshToken;
    this._session.set(null);
    if (this.isBrowser) safeStorage.remove(StaffAuthStore.KEY);
    if (refreshToken) {
      // Best-effort: the session is already cleared locally either way.
      await this.api.logout(refreshToken).catch(() => {});
    }
  }

  private persist(session: Session): void {
    if (this.isBrowser) safeStorage.write(StaffAuthStore.KEY, JSON.stringify(session));
  }

  private restore(): void {
    const raw = safeStorage.read(StaffAuthStore.KEY);
    if (!raw) return;
    try {
      const session = JSON.parse(raw) as Session;
      if (session.expiresAt > Date.now()) this._session.set(session);
      else safeStorage.remove(StaffAuthStore.KEY);
    } catch {
      safeStorage.remove(StaffAuthStore.KEY);
    }
  }
}
