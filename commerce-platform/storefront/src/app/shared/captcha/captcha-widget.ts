import { Component, ChangeDetectionStrategy, DestroyRef, ElementRef, afterNextRender, inject,
         input, output, signal, viewChild } from '@angular/core';
import { CaptchaApi, CaptchaLoader } from './captcha-loader';

/**
 * A captcha challenge, for whichever provider the server named.
 *
 * <p>Emits {@link solved} with the token, and {@link cleared} whenever that token
 * stops being usable — it expired, the provider reported an error, or
 * {@link reset} was called. A token is single-use, so the form must call
 * {@link reset} after every attempt to submit, whether or not it worked: the
 * token it just sent is spent either way.
 *
 * <p>Says so when the provider's script cannot load, rather than leaving a blank
 * space where a required step should be.
 */
@Component({
  selector: 'app-captcha-widget',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div #host class="captcha-host" aria-label="Verification"></div>
    @if (failed()) {
      <p class="captcha-error" role="alert">
        We could not load the verification step. Check your connection and refresh the page.
      </p>
    }
  `,
  styles: [`
    :host { display: block; margin: var(--s-3, 12px) 0; }
    .captcha-error { margin: var(--s-2, 8px) 0 0; color: var(--c-danger, #b00020);
                     font-size: var(--t-xs, 12px); }
  `],
})
export class CaptchaWidgetComponent {

  readonly provider = input.required<string>();
  readonly siteKey = input.required<string>();
  readonly solved = output<string>();
  readonly cleared = output<void>();

  protected readonly failed = signal(false);

  private readonly host = viewChild.required<ElementRef<HTMLElement>>('host');
  private readonly loader = inject(CaptchaLoader);
  private api: CaptchaApi | null = null;
  private widgetId: unknown = null;

  constructor() {
    afterNextRender(() => void this.render());
    inject(DestroyRef).onDestroy(() => this.remove());
  }

  private async render(): Promise<void> {
    try {
      this.api = await this.loader.load(this.provider());
      this.widgetId = this.api.render(this.host().nativeElement, {
        sitekey: this.siteKey(),
        callback: token => this.solved.emit(token),
        'expired-callback': () => this.cleared.emit(),
        'error-callback': () => this.cleared.emit(),
      });
    } catch {
      this.failed.set(true);
    }
  }

  /** Draws a fresh challenge. Call after every submit: the last token is spent. */
  reset(): void {
    if (this.api && this.widgetId !== null) this.api.reset(this.widgetId);
    this.cleared.emit();
  }

  private remove(): void {
    if (this.api?.remove && this.widgetId !== null) this.api.remove(this.widgetId);
  }
}
