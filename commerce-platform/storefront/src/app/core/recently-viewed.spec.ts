import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { provideZonelessChangeDetection } from '@angular/core';
import { RecentlyViewedService } from './recently-viewed';

/**
 * What a browser is allowed to remember.
 *
 * <p>Which products someone looked at: yes, that is a fact about them. What
 * those products cost: no — that depends on the market, the currency and the
 * customer, all of which can change between one page view and the next.
 */
describe('recently viewed', () => {
  const KEY = 'kala:recently-viewed';

  const service = () => TestBed.runInInjectionContext(() => new RecentlyViewedService());

  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
  });

  it('stores codes and nothing else', () => {
    const s = service();
    s.record('SAREE-A');
    expect(JSON.parse(localStorage.getItem(KEY)!)).toEqual(['SAREE-A']);
    expect(localStorage.getItem(KEY)).not.toContain('price');
    expect(localStorage.getItem(KEY)).not.toContain('currency');
  });

  it('moves a repeat visit to the front rather than duplicating it', () => {
    const s = service();
    s.record('A'); s.record('B'); s.record('A');
    expect(s.codes()).toEqual(['A', 'B']);
  });

  it('excludes the product being looked at', () => {
    const s = service();
    s.record('A'); s.record('B');
    expect(s.codes('B')).toEqual(['A']);
  });

  it('discards entries written by the old priced format', () => {
    // The previous version stored whole tiles, price and currency included.
    // Replaying one is how a rail came to show $33.99 beside ₹2,999.
    localStorage.setItem(KEY, JSON.stringify([
      { code: 'OLD', name: 'Old tile', price: { from: 33.99, currency: 'USD' } },
    ]));
    expect(service().codes()).toEqual([]);
  });

  it('survives a corrupt store without throwing', () => {
    localStorage.setItem(KEY, 'not json at all');
    expect(service().codes()).toEqual([]);
  });

  it('keeps the list bounded', () => {
    const s = service();
    for (let i = 0; i < 20; i++) s.record(`P${i}`);
    expect(s.codes().length).toBeLessThanOrEqual(8);
    expect(s.codes()[0]).toBe('P19');
  });
});
