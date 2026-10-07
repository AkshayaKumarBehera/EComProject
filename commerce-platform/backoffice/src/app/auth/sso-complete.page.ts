import { Component, ChangeDetectionStrategy, afterNextRender, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { StaffAuthStore } from './staff-auth.store';

/** What the person is told for each reason the server gives, in terms of what to do next. */
const MESSAGES: Readonly<Record<string, string>> = {
  provider_denied: 'Single sign-on did not go through. Please try again.',
  session_expired: 'That sign-in took too long, or was already used. Please try again.',
  email_not_verified: 'Your identity provider has not verified your email address, so it cannot be '
    + 'used to sign in. Ask your administrator, or use your email and password.',
  not_provisioned: 'You signed in, but there is no back-office account for you. Ask an administrator '
    + 'to set one up, or use your email and password.',
  identity_mismatch: 'This back-office account is already linked to a different single-sign-on user. '
    + 'Ask an administrator to unlink it, or use your email and password.',
  provider_unavailable: 'Single sign-on is not available right now. You can still sign in with your '
    + 'email and password.',
};
const FALLBACK = 'Single sign-on failed. You can still sign in with your email and password.';

/**
 * Where the identity provider's sign-in lands the browser.
 *
 * <p>The server redirects here with the outcome in the URL <em>fragment</em> — a
 * one-time ticket, or the name of what went wrong — and never a token: a token in an
 * address would live on in history, logs and the Referer header. The fragment is
 * removed from the address bar the moment it is read, and a ticket is traded for a
 * session over a POST, where it works exactly once.
 *
 * <p>Every failure ends the same way — a message and a way back to the email and
 * password form, which is always there.
 */
@Component({
  selector: 'app-sso-complete-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <main class="wrap">
      <section class="card">
        <p class="eyebrow">Kalā back office</p>
        <h1>Single sign-on</h1>
        @if (error(); as message) {
          <p class="error" role="alert">{{ message }}</p>
          <a class="btn" routerLink="/login">Sign in with email and password</a>
        } @else {
          <p class="working" role="status">Signing you in…</p>
        }
      </section>
    </main>
  `,
  styleUrl: './login.page.scss',
})
export class SsoCompletePageComponent {

  private readonly auth = inject(StaffAuthStore);
  private readonly router = inject(Router);

  protected readonly error = signal<string | null>(null);

  constructor() {
    afterNextRender(() => void this.finish());
  }

  private async finish(): Promise<void> {
    const params = new URLSearchParams(location.hash.replace(/^#/, ''));
    // Out of the address bar at once, before anything else can read or copy it.
    history.replaceState(null, '', location.pathname + location.search);

    const ticket = params.get('ticket');
    const reason = params.get('error');
    if (!ticket) {
      this.error.set(reason ? MESSAGES[reason] ?? FALLBACK : 'There is no sign-in in progress.');
      return;
    }
    try {
      await this.auth.signInWithTicket(ticket);
      void this.router.navigateByUrl('/');
    } catch {
      // Spent, expired or refused: the same answer, and the same way back.
      this.error.set(MESSAGES['session_expired']);
    }
  }
}
