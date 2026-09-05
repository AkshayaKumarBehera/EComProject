import { Component, ChangeDetectionStrategy, inject, input, signal, computed, effect } from '@angular/core';
import { StoreContextService } from '../../core/store-context';
import { AuthStore } from '../user/auth.store';
import { RatingSummary } from '../product/product.api';
import { ReviewStore } from './review.store';
import { FitFeedback } from './review.api';

/**
 * Ratings and reviews for one product.
 *
 * <p>The distribution is drawn, not just the average. Four stars from two people
 * and four from four hundred are different claims, and a split of fives and ones
 * averages to something nobody in the data actually said.
 *
 * <p>Writing is gated by the server, not by this component: only a customer
 * whose order was delivered may review, and the refusal is worth showing
 * verbatim because it tells the customer when they *will* be able to.
 */
@Component({
  selector: 'app-product-reviews',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [ReviewStore],
  templateUrl: './product-reviews.html',
  styleUrl: './product-reviews.scss',
})
export class ProductReviewsComponent {

  readonly code = input.required<string>();
  readonly summary = input.required<RatingSummary>();
  /** The size or colourway on screen, recorded with the review when known. */
  readonly variantId = input<string | null>(null);

  protected readonly store = inject(ReviewStore);
  private readonly auth = inject(AuthStore);
  private readonly context = inject(StoreContextService);

  protected readonly writing = signal(false);
  protected readonly positions = [1, 2, 3, 4, 5] as const;

  constructor() {
    effect(() => { void this.store.load(this.code()); });
  }

  protected signedIn(): boolean {
    return this.auth.isSignedIn();
  }

  /**
   * One bar per star value, highest first.
   *
   * <p>Every row is drawn even at zero. A distribution with the empty rows
   * removed reads as though nobody could have given three stars, and the shape
   * of the whole is the point of showing it at all.
   */
  protected readonly bars = computed(() => {
    const summary = this.summary();
    const total = summary.reviewCount;
    return [5, 4, 3, 2, 1].map(stars => {
      const count = summary.distribution?.[String(stars)] ?? 0;
      return { stars, count, percent: total > 0 ? Math.round((count / total) * 100) : 0 };
    });
  });

  protected filled(position: number, rating: number | null): boolean {
    return rating !== null && position <= Math.round(rating);
  }

  /** The writer's own answer, so it speaks for one person rather than the crowd. */
  protected fit(verdict: FitFeedback | null): string | null {
    switch (verdict) {
      case 'RUNS_SMALL':   return 'Runs small';
      case 'RUNS_LARGE':   return 'Runs large';
      case 'TRUE_TO_SIZE': return 'True to size';
      default:             return null;
    }
  }

  protected when(iso: string): string {
    // The market's locale, not the device's: a date reading 8/26/2026 to an
    // Indian customer is the wrong way round for half the month.
    return new Intl.DateTimeFormat(this.context.locale(),
      { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(iso));
  }

  protected signInHref(): string {
    return `/${this.context.market().urlPrefix}/sign-in`;
  }

  protected startWriting(): void {
    if (!this.signedIn()) {
      location.href = this.signInHref();
      return;
    }
    this.writing.set(true);
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const field = (name: string) =>
      (form.elements.namedItem(name) as HTMLInputElement | HTMLSelectElement | null)?.value ?? '';

    const rating = Number(
      form.querySelector<HTMLInputElement>('input[name="rating"]:checked')?.value ?? 0);
    if (rating < 1) return;   // the one field with no sensible default

    const fit = field('fitFeedback');
    const posted = await this.store.submit({
      productCode: this.code(),
      variantId: this.variantId(),
      rating,
      title: field('title').trim(),
      body: field('body').trim(),
      fitFeedback: fit ? fit as FitFeedback : null,
    });

    if (posted) this.writing.set(false);
  }

  protected async voteHelpful(reviewId: string): Promise<void> {
    if (!this.signedIn()) {
      location.href = this.signInHref();
      return;
    }
    await this.store.vote(this.code(), reviewId);
  }
}
