import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ReviewStore } from './review.store';
import { ReviewApi, CustomerReview } from './review.api';

/**
 * The review store.
 *
 * <p>The property under test throughout is that this page never invents review
 * state. A review is published when the server says so and a helpful count is
 * whatever the server returns — both are things a storefront is tempted to
 * simulate locally, and both disagree with the next page load when it does.
 */
describe('review store', () => {

  const review = (overrides: Partial<CustomerReview> = {}): CustomerReview => ({
    id: 'r1', productCode: 'KURTA-001', rating: 5, title: 'Beautiful chikankari',
    body: 'Softer than expected.', authorName: 'Verified buyer', verifiedPurchase: true,
    fitFeedback: 'RUNS_SMALL', status: 'APPROVED', helpfulCount: 0,
    createdAt: '2026-08-25T18:03:36Z', ...overrides,
  });

  let api: {
    published: ReturnType<typeof vi.fn>;
    write: ReturnType<typeof vi.fn>;
    vote: ReturnType<typeof vi.fn>;
  };

  const build = (): ReviewStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        ReviewStore,
        { provide: ReviewApi, useValue: api },
      ],
    });
    return TestBed.inject(ReviewStore);
  };

  beforeEach(() => {
    api = {
      published: vi.fn(async () => [review()]),
      write: vi.fn(async () => review({ status: 'PENDING' })),
      vote: vi.fn(async () => undefined),
    };
  });

  it('does not publish a review it just submitted', async () => {
    const store = build();
    await store.load('KURTA-001');
    expect(store.count()).toBe(1);

    const posted = await store.submit({
      productCode: 'KURTA-001', variantId: null, rating: 4,
      title: 'Good', body: 'Wore it twice.', fitFeedback: 'TRUE_TO_SIZE',
    });

    // Every review is moderated before it appears. Adding it to the list here
    // would show the writer their own review live on a page where no one else
    // can see it, and they would find it gone tomorrow.
    expect(posted).toBe(true);
    expect(store.submitted()).toBe(true);
    expect(store.count()).toBe(1);
  });

  it('repeats the server\'s reason for refusing a review', async () => {
    api.write.mockRejectedValue({
      error: { detail: 'You can review this once your order has been delivered' },
    });
    const store = build();

    const posted = await store.submit({
      productCode: 'KURTA-001', variantId: null, rating: 4,
      title: '', body: '', fitFeedback: null,
    });

    // "You can review this once your order has been delivered" tells a customer
    // when they will be able to; "something went wrong" tells them to give up.
    expect(posted).toBe(false);
    expect(store.error()).toBe('You can review this once your order has been delivered');
    expect(store.submitted()).toBe(false);
  });

  it('takes the helpful count from the server rather than counting locally', async () => {
    const store = build();
    await store.load('KURTA-001');

    // Seven, not one. Other people have been voting too, and a count this page
    // increments itself lands on the one number that is certainly wrong — which
    // is invisible in a test where the local guess and the truth agree.
    api.published.mockResolvedValue([review({ helpfulCount: 7 })]);

    await store.vote('KURTA-001', 'r1');

    expect(api.vote).toHaveBeenCalledWith('r1', true);
    expect(store.reviews()[0].helpfulCount).toBe(7);
    expect(store.voted()('r1')).toBe(true);
  });

  it('settles the button even when the vote is refused', async () => {
    api.vote.mockRejectedValue({ error: { detail: 'You have already voted on this review' } });
    const store = build();
    await store.load('KURTA-001');

    await store.vote('KURTA-001', 'r1');

    // Leaving it clickable invites the customer to keep pressing something that
    // will keep refusing.
    expect(store.voted()('r1')).toBe(true);
    expect(store.error()).toBe('You have already voted on this review');
  });

  it('carries nothing from one product to the next', async () => {
    const store = build();
    await store.load('KURTA-001');
    await store.submit({ productCode: 'KURTA-001', variantId: null, rating: 5,
                         title: '', body: '', fitFeedback: null });
    await store.vote('KURTA-001', 'r1');
    expect(store.submitted()).toBe(true);

    api.published.mockResolvedValue([]);
    await store.load('SAREE-002');

    // The reason this store is scoped to the component: a root-scoped one would
    // show the previous product's reviews, and its "thank you", on the next page.
    expect(store.count()).toBe(0);
    expect(store.submitted()).toBe(false);
    expect(store.voted()('r1')).toBe(false);
  });

  it('leaves the page usable when reviews cannot be loaded', async () => {
    api.published.mockRejectedValue(new Error('network'));
    const store = build();

    await store.load('KURTA-001');

    // A product page without its reviews still sells the product.
    expect(store.status()).toBe('error');
    expect(store.reviews()).toEqual([]);
  });
});
