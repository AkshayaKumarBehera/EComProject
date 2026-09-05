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
      void this.router.navigateByUrl('/backoffice');
    } catch {
      // The backend deliberately gives one message for unknown, suspended and
      // wrong-password alike, so the console repeats it rather than guessing.
      this.error.set('Sign-in failed');
    } finally {
      this.busy.set(false);
    }
  }
}
