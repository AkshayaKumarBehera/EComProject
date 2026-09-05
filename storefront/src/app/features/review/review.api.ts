import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** The apparel answer that matters more than the stars. */
export type FitFeedback = 'RUNS_SMALL' | 'TRUE_TO_SIZE' | 'RUNS_LARGE';

/** One published review. Title and body are optional — a rating alone is valid. */
export interface CustomerReview {
  readonly id: string;
  readonly productCode: string;
  readonly rating: number;
  readonly title: string | null;
  readonly body: string | null;
  /** Never an email or a phone number; the server decides what is shown. */
  readonly authorName: string;
  readonly verifiedPurchase: boolean;
  readonly fitFeedback: FitFeedback | null;
  readonly status: string;
  readonly helpfulCount: number;
  readonly createdAt: string;
}

export interface ReviewDraft {
  readonly productCode: string;
  readonly variantId: string | null;
  readonly rating: number;
  readonly title: string;
  readonly body: string;
  readonly fitFeedback: FitFeedback | null;
}

/**
 * Review endpoints.
 *
 * <p>Reading is public and sits under `/storefront`; writing and voting sit
 * under `/account` and carry the bearer token. The customer is never a
 * parameter — the server takes it from the token, which is what stops one
 * account voting as another.
 */
@Injectable({ providedIn: 'root' })
export class ReviewApi {

  private readonly http = inject(HttpClient);

  published(productCode: string): Promise<CustomerReview[]> {
    return firstValueFrom(this.http.get<CustomerReview[]>(
      `/storefront/v1/products/${productCode}/reviews`));
  }

  write(draft: ReviewDraft): Promise<CustomerReview> {
    return firstValueFrom(this.http.post<CustomerReview>('/account/reviews', draft));
  }

  vote(reviewId: string, helpful: boolean): Promise<void> {
    return firstValueFrom(this.http.post<void>(
      `/account/reviews/${reviewId}/vote`, { helpful }));
  }
}
