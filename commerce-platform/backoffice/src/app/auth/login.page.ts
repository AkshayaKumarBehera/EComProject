import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { StaffAuthStore } from './staff-auth.store';

@Component({
  selector: 'app-staff-login-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './login.page.html',
  styleUrl: './login.page.scss',
})
export class StaffLoginPageComponent {

  private readonly auth = inject(StaffAuthStore);
  private readonly router = inject(Router);

  protected email = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async submit(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.auth.signIn(this.email.trim(), this.password);
      void this.router.navigateByUrl('/');
    } catch (failure: unknown) {
      this.error.set(this.describe(failure));
    } finally {
      this.busy.set(false);
    }
  }

  /**
   * A wrong password, an unreachable backend and a rate limit are different
   * problems with different fixes, and showing the same "Sign-in failed" for
   * all three turns every non-credential failure into a wild goose chase —
   * exactly what happened chasing this down the first time. The backend's
   * own "Sign-in failed" (for unknown/suspended/wrong-password alike, on
   * purpose — see StaffAuthenticationService) still comes through unchanged;
   * this only adds detail for everything that isn't that.
   */
  private describe(failure: unknown): string {
    const problem = failure as { status?: number; error?: { detail?: string } };
    if (problem?.status === 0) return 'Cannot reach the server. Check that it is running.';
    if (problem?.status === 429) return problem.error?.detail ?? 'Too many attempts. Please wait and try again.';
    return problem?.error?.detail ?? 'Sign-in failed';
  }
}
