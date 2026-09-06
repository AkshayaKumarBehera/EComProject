import { Injectable, inject, signal, computed } from '@angular/core';
import { ReviewApi, CustomerReview, ReviewDraft } from './review.api';

/**
 * The reviews of one product.
 *
 * <p>Scoped to the component rather than the root injector: unlike the cart or
 * the wishlist there is no such thing as "the" review list, and a root-scoped
 * store would carry one product's reviews onto the next product's page for as
 * long as it took the new ones to arrive.
 */
@Injectable()
export class ReviewStore {

  private readonly api = inject(ReviewApi);

  private readonly _reviews = signal<readonly CustomerReview[]>([]);
  private readonly _status = signal<'idle' | 'loading' | 'error'>('idle');
  private readonly _submitting = signal(false);
  private readonly _submitted = signal(false);
  private readonly _error = signal<string | null>(null);
  private readonly _voted = signal<ReadonlySet<string>>(new Set());

  readonly reviews = this._reviews.asReadonly();
  readonly status = this._status.asReadonly();
  readonly submitting = this._submitting.asReadonly();
  readonly error = this._error.asReadonly();

  /**
   * True once a review has been accepted.
   *
   * <p>Deliberately not the same thing as "published". Every review lands in
   * moderation, so the writer must be told their words are held rather than
   * left looking for them in a list they will not appear in today.
   */
  readonly submitted = this._submitted.asReadonly();

  readonly count = computed(() => this._reviews().length);
  readonly isEmpty = computed(() =>
    this._status() === 'idle' && this._reviews().length === 0);

  /** Reviews this browser has already voted on, so the button can settle. */
  readonly voted = computed(() => {
    const ids = this._voted();
    return (reviewId: string) => ids.has(reviewId);
  });

  async load(productCode: string): Promise<void> {
    this._status.set('loading');
    this._submitted.set(false);
    this._error.set(null);
    this._voted.set(new Set());
    try {
      this._reviews.set(await this.api.published(productCode));
      this._status.set('idle');
    } catch {
      // A product page without its reviews is still a working product page, so
      // this stays a quiet empty state rather than an error banner.
      this._reviews.set([]);
      this._status.set('error');
    }
  }

  /**
   * Submits a review.
   *
   * <p>The list is not touched on success. The server holds the review for
   * moderation, and adding it locally would show the writer their own review
   * published on a page where nobody else can see it.
   */
  async submit(draft: ReviewDraft): Promise<boolean> {
    this._submitting.set(true);
    this._error.set(null);
    try {
      await this.api.write(draft);
      this._submitted.set(true);
      return true;
    } catch (failure: unknown) {
      // The server's own words: "you can review this once your order has been
      // delivered" and "you have already reviewed this product" call for
      // different things from the customer, and one generic message tells them
      // neither.
      this._error.set(this.detail(failure, 'We could not post your review.'));
      return false;
    } finally {
      this._submitting.set(false);
    }
  }

  /**
   * Marks a review helpful.
   *
   * <p>Reloads rather than incrementing locally: the count is the server's, and
   * a number this page invented would disagree with the next page load.
   */
  async vote(productCode: string, reviewId: string): Promise<void> {
    this._error.set(null);
    try {
      await this.api.vote(reviewId, true);
      this._voted.update(ids => new Set(ids).add(reviewId));
      this._reviews.set(await this.api.published(productCode));
    } catch (failure: unknown) {
      // Already voted and voting on your own review are both refusals worth
      // reading; neither is a reason to leave the button looking clickable.
      this._voted.update(ids => new Set(ids).add(reviewId));
      this._error.set(this.detail(failure, 'We could not record that vote.'));
    }
  }

  /** RFC 9457 problem+json, which is what every endpoint here returns. */
  private detail(failure: unknown, fallback: string): string {
    const problem = failure as { error?: { detail?: string } };
    return problem?.error?.detail ?? fallback;
  }
}
