import { Component, ChangeDetectionStrategy, inject, viewChild, ElementRef, afterNextRender } from '@angular/core';
import { Router } from '@angular/router';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';
import { CaptchaWidgetComponent } from '../../shared/captcha/captcha-widget';

/**
 * Create an account.
 *
 * <p>Three steps: number, code, details. The number is verified before any
 * details are asked for, so an abandoned sign-up leaves nothing behind — and the
 * customer is not made to fill a form before finding out the number is already
 * registered.
 *
 * <p>No password field. The account is created OTP-only and a password can be
 * set later from the profile; asking for one here adds a field most customers
 * will never use again, on the screen where drop-off is highest.
 */
@Component({
  selector: 'app-sign-up-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SiteHeaderComponent, SiteFooterComponent, CaptchaWidgetComponent],
  templateUrl: './sign-up.page.html',
  styleUrl: './sign-up.page.scss',
})
export class SignUpPageComponent {

  protected readonly store = inject(UserStore);
  private readonly context = inject(StoreContextService);
  private readonly router = inject(Router);

  private readonly phoneInput = viewChild<ElementRef<HTMLInputElement>>('phoneInput');
  private readonly otpInput = viewChild<ElementRef<HTMLInputElement>>('otpInput');
  private readonly captchaWidget = viewChild(CaptchaWidgetComponent);

  constructor() {
    // Asked in the browser, after render: the answer is per store and the widget
    // loads a third-party script, neither of which a server render should do.
    afterNextRender(() => void this.store.loadCaptcha());
  }

  protected async sendCode(event: Event): Promise<void> {
    event.preventDefault();
    const sent = await this.store.sendRegistrationOtp(
      this.phoneInput()?.nativeElement.value.replace(/\s/g, '') ?? '');
    // The token just sent is spent whether or not it worked, so draw a new
    // challenge for the next attempt rather than leave a solved-looking widget
    // that would be refused.
    if (!sent) this.captchaWidget()?.reset();
  }

  protected confirmCode(event: Event): void {
    event.preventDefault();
    // Held rather than verified now: an OTP is single-use, and checking it here
    // would consume it before the details are submitted.
    this.store.captureOtp(this.otpInput()?.nativeElement.value ?? '');
  }

  protected async complete(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const value = (name: string) =>
      (form.elements.namedItem(name) as HTMLInputElement).value.trim();

    const created = await this.store.completeSignUp({
      email: value('email'), firstName: value('firstName'), lastName: value('lastName'),
    });
    if (created) void this.router.navigate(this.context.route('account'));
  }

  protected path(page: string): string {
    return this.context.path(page);
  }
}
