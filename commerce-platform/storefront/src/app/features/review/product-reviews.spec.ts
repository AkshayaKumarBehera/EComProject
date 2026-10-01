import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ProductReviewsComponent } from './product-reviews';
import { ReviewApi, CustomerReview } from './review.api';
import { RatingSummary } from '../product/product.api';
import { AuthStore } from '../user/auth.store';
import { adoptTestStore } from '../../core/store-context.fixture';

/**
 * The reviews section, through the DOM.
 *
 * <p>Rendered rather than called: the defects worth catching here are a form
 * that posts nothing and a distribution that hides its empty rows, and neither
 * is visible from the component's methods.
 */
describe('product reviews', () => {

  const review = (overrides: Partial<CustomerReview> = {}): CustomerReview => ({
    id: 'r1', productCode: 'KURTA-001', rating: 4, title: 'Lovely fabric',
    body: 'Wore it twice already.', authorName: 'Verified buyer', verifiedPurchase: true,
    fitFeedback: 'RUNS_SMALL', status: 'APPROVED', helpfulCount: 2,
    createdAt: '2026-08-25T18:03:36Z', ...overrides,
  });

  const summary = (overrides: Partial<RatingSummary> = {}): RatingSummary => ({
    average: 4, reviewCount: 3, distribution: { '5': 2, '4': 1 },
    fitVerdict: 'RUNS_SMALL', fitResponses: 3, ...overrides,
  });

  let api: { published: ReturnType<typeof vi.fn>; write: ReturnType<typeof vi.fn>;
             vote: ReturnType<typeof vi.fn> };
  let signedIn: boolean;

  const build = async (view: RatingSummary = summary()) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: ReviewApi, useValue: api },
        { provide: AuthStore, useValue: { isSignedIn: () => signedIn } },
      ],
    });
    adoptTestStore();
    const fixture = TestBed.createComponent(ProductReviewsComponent);
    fixture.componentRef.setInput('code', 'KURTA-001');
    fixture.componentRef.setInput('summary', view);
    await fixture.whenStable();
    return fixture;
  };

  const el = (fixture: { nativeElement: HTMLElement }) => fixture.nativeElement;

  beforeEach(() => {
    signedIn = true;
    api = {
      published: vi.fn(async () => [review()]),
      write: vi.fn(async () => review({ status: 'PENDING' })),
      vote: vi.fn(async () => undefined),
    };
  });

  it('draws every star row, including the ones nobody chose', async () => {
    const fixture = await build();

    const rows = [...el(fixture).querySelectorAll('.bars li')]
      .map(li => li.querySelector('.pct')!.textContent!.trim());

    // Five rows, not two. Dropping the empty ones reads as though three stars
    // were never an option, and the shape is the reason to draw this at all.
    // 2 of 3 is 67%, 1 of 3 is 33%; the untouched rows read 0%.
    expect(rows).toEqual(['67%', '33%', '0%', '0%', '0%']);
  });

  it('offers a signed-out customer a way in rather than a form', async () => {
    signedIn = false;
    const fixture = await build();

    const link = el(fixture).querySelector<HTMLAnchorElement>('.write-cta a');
    expect(link?.getAttribute('href')).toBe('/in/sign-in');
    expect(el(fixture).querySelector('form.write')).toBeNull();
  });

  it('posts what was typed into the form', async () => {
    const fixture = await build();

    el(fixture).querySelector<HTMLButtonElement>('.write-cta button')!.click();
    await fixture.whenStable();

    const form = el(fixture).querySelector<HTMLFormElement>('form.write')!;
    const stars = form.querySelectorAll<HTMLInputElement>('input[name="rating"]');
    stars[3].checked = true;                                   // four of five
    form.querySelector<HTMLInputElement>('#review-title')!.value = 'Lovely fabric';
    form.querySelector<HTMLTextAreaElement>('#review-body')!.value = 'Wore it twice.';
    form.querySelector<HTMLSelectElement>('#review-fit')!.value = 'RUNS_SMALL';

    form.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(api.write).toHaveBeenCalledWith({
      productCode: 'KURTA-001', variantId: null, rating: 4,
      title: 'Lovely fabric', body: 'Wore it twice.', fitFeedback: 'RUNS_SMALL',
    });
  });

  it('tells the writer their review is held, not published', async () => {
    const fixture = await build();

    el(fixture).querySelector<HTMLButtonElement>('.write-cta button')!.click();
    await fixture.whenStable();
    const form = el(fixture).querySelector<HTMLFormElement>('form.write')!;
    form.querySelectorAll<HTMLInputElement>('input[name="rating"]')[4].checked = true;
    form.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    // Moderation is the whole reason this message exists: without it the writer
    // scrolls the list looking for words that are not there yet.
    expect(el(fixture).querySelector('.posted')?.textContent)
      .toContain('appears once it has been checked');
    expect(el(fixture).querySelector('form.write')).toBeNull();
  });

  it('refuses to post a review with no rating', async () => {
    const fixture = await build();

    el(fixture).querySelector<HTMLButtonElement>('.write-cta button')!.click();
    await fixture.whenStable();
    const form = el(fixture).querySelector<HTMLFormElement>('form.write')!;
    form.querySelector<HTMLInputElement>('#review-title')!.value = 'No stars picked';
    form.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    // Title and body are optional; the rating is the review.
    expect(api.write).not.toHaveBeenCalled();
  });

  it('shows a verified purchase as such', async () => {
    const fixture = await build();

    expect(el(fixture).querySelector('.verified')?.textContent).toContain('Verified purchase');
    expect(el(fixture).querySelector('.helpful')?.textContent).toContain('2');
  });

  it('says there are no ratings rather than showing a zero', async () => {
    const fixture = await build(
      summary({ average: null, reviewCount: 0, distribution: {}, fitVerdict: null, fitResponses: 0 }));

    // A bold "0/5" on a product nobody has rated reads as a terrible product.
    expect(el(fixture).querySelector('.score .none')?.textContent).toContain('No ratings yet');
    expect(el(fixture).querySelector('.bars')).toBeNull();
  });
});
