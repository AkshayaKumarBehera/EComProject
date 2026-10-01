import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach } from 'vitest';
import { PriceComponent } from './price';
import { PriceRange } from '../../core/catalog.models';

/**
 * The price block.
 *
 * <p>Three market-specific rules meet here, and each fails quietly when wrong:
 * Indian digit grouping, "from ₹X" on a style whose SKUs differ, and a saving
 * shown as a percentage. A price that renders with Western grouping still looks
 * like a price — which is exactly why it needs a test rather than a glance.
 */
describe('price', () => {

  const range = (over: Partial<PriceRange> = {}): PriceRange =>
    ({ from: 1299, to: 1299, highestMrp: null, currency: 'INR', varies: false, ...over });

  const render = (value: PriceRange): string => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
    const fixture = TestBed.createComponent(PriceComponent);
    fixture.componentRef.setInput('range', value);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ').trim();
  };

  beforeEach(() => TestBed.resetTestingModule());

  it('groups digits by lakh, not by thousand', () => {
    // ₹1,50,099 — the Western ₹150,099 is wrong to every Indian customer and
    // is what the browser's default locale would produce.
    expect(render(range({ from: 150099, to: 150099 }))).toContain('1,50,099');
  });

  it('shows a single price when every SKU costs the same', () => {
    const rendered = render(range());
    expect(rendered).toContain('₹1,299');
    expect(rendered).not.toContain('from');
  });

  it('uses the currency attached to the resolved price, not a context symbol', () => {
    expect(render(range({ from: 59, to: 59, currency: 'USD' }))).toContain('$59');
    expect(render(range({ from: 59, to: 59, currency: 'USD' }))).not.toContain('₹59');
  });

  it('says "from" when the SKUs are priced differently', () => {
    // A single figure here would disagree with the product page, and the
    // customer finds out at exactly the wrong moment.
    const rendered = render(range({ from: 1299, to: 1499, varies: true }));
    expect(rendered).toContain('from');
    expect(rendered).toContain('₹1,299');
  });

  it('renders the strike-through and the saving as a percentage', () => {
    const rendered = render(range({ from: 1299, highestMrp: 2199 }));
    expect(rendered).toContain('₹2,199');
    expect(rendered).toContain('41% off');
  });

  it('omits the saving when the MRP does not beat the price', () => {
    // A "0% off" badge is worse than none, and a negative one is a bug on display.
    expect(render(range({ from: 1299, highestMrp: 1299 }))).not.toContain('off');
    expect(render(range({ from: 1299, highestMrp: 999 }))).not.toContain('off');
  });

  it('drops the paise on whole-rupee prices', () => {
    // Apparel is priced in whole rupees; ".00" on every tile is grid noise.
    expect(render(range({ from: 1299, to: 1299 }))).toContain('₹1,299');
    expect(render(range({ from: 1299, to: 1299 }))).not.toContain('1,299.00');
  });
});
