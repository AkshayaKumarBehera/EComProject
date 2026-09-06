import { Component, ChangeDetectionStrategy, inject, signal, viewChild, ElementRef } from '@angular/core';
import { Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';

/**
 * Sign in.
 *
 * <p>Phone and OTP first, email and password second — the order Indian D2C
 * customers expect, and the one that removes the password from the common path
 * entirely. Most people here have never set a password on this account, so
 * leading with one would ask a question they cannot answer.
 *
 * <p>Never says whether a number is registered. The OTP request returns the same
 * response either way by design, and the screen advances to the code step
 * regardless — branching on it would turn this page into a way to test which
 * numbers shop here.
 */
@Component({
  selector: 'app-sign-in-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent],
  templateUrl: './sign-in.page.html',
  styleUrl: './sign-in.page.scss',
})
export class SignInPageComponent {

  protected readonly store = inject(UserStore);
  private readonly context = inject(StoreContextService);
  private readonly router = inject(Router);

  private readonly phoneInput = viewChild<ElementRef<HTMLInputElement>>('phoneInput');
  private readonly otpInput = viewChild<ElementRef<HTMLInputElement>>('otpInput');

  protected async sendOtp(event: Event): Promise<void> {
    event.preventDefault();
    const phone = this.phoneInput()?.nativeElement.value.replace(/\s/g, '') ?? '';
    await this.store.sendOtp(phone);
  }

  protected async verifyOtp(event: Event): Promise<void> {
    event.preventDefault();
    const otp = this.otpInput()?.nativeElement.value ?? '';
    if (await this.store.verifyOtp(otp)) this.afterSignIn();
  }

  protected async signInWithPassword(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const email = (form.elements.namedItem('email') as HTMLInputElement).value;
    const password = (form.elements.namedItem('password') as HTMLInputElement).value;
    if (await this.store.signInWithPassword(email, password)) this.afterSignIn();
  }

  protected path(page: string): string {
    return `/${this.context.market().urlPrefix}/${page}`;
  }

  /** Returns to the account area; a redirect target is a later refinement. */
  private afterSignIn(): void {
    void this.router.navigate([this.context.market().urlPrefix, 'account']);
  }
}
