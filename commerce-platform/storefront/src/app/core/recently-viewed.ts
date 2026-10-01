import { Injectable, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from './safe-storage';

/**
 * Product pages the shopper has actually looked at, most recent first.
 *
 * <p>Per-browser rather than per-account: the point is "what was I just
 * looking at", which a signed-out shopper needs as much as a signed-in one,
 * and which should not follow them to a different device.
 *
 * <h2>Codes only — never prices</h2>
 *
 * This used to store the whole tile, price included, and replay it. A product
 * looked at in the USA kept its dollar amount forever, so the rail showed
 * $33.99 beside ₹2,999 in a single row — and even within one country the stored
 * figure went stale the moment a merchandiser edited it.
 *
 * <p>A browser can be trusted to remember <em>which</em> products someone
 * looked at. It cannot be trusted to remember what they cost, because what they
 * cost depends on the market, the currency and the customer, and all three can
 * change between one page view and the next. The codes go in here; the prices
 * are resolved by the server on every render.
 */
@Injectable({ providedIn: 'root' })
export class RecentlyViewedService {

  private static readonly KEY = 'kala:recently-viewed';
  /** Superseded by KEY. Removed on first use so stale priced tiles cannot resurface. */
  private static readonly LEGACY_KEY = 'kala:recently-viewed';
  private static readonly MAX = 8;

  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  /** Codes seen so far, newest first. */
  codes(excludeCode?: string): readonly string[] {
    if (!this.isBrowser) return [];
    return this.readAll().filter(code => code !== excludeCode);
  }

  /**
   * Records a visit.
   *
   * <p>A repeat visit moves the product back to the front rather than adding a
   * second entry — the list says what a shopper is interested in now, not how
   * many times they have reloaded the page.
   */
  record(code: string): void {
    if (!this.isBrowser || !code) return;
    const rest = this.readAll().filter(c => c !== code);
    const next = [code, ...rest].slice(0, RecentlyViewedService.MAX);
    safeStorage.write(RecentlyViewedService.KEY, JSON.stringify(next));
  }

  /**
   * Reads the stored codes, discarding anything written by the previous format.
   *
   * <p>The old entries were whole tile objects carrying a price. They are
   * dropped rather than mined for their codes: the value of salvaging one
   * browsing history is small, and the cost of a parsing mistake is a priced
   * object reaching a rail that now assumes it cannot get one.
   */
  private readAll(): string[] {
    const raw = safeStorage.read(RecentlyViewedService.KEY);
    if (!raw) return [];
    try {
      const parsed = JSON.parse(raw);
      if (!Array.isArray(parsed)) return [];
      if (!parsed.every(entry => typeof entry === 'string')) {
        safeStorage.write(RecentlyViewedService.LEGACY_KEY, JSON.stringify([]));
        return [];
      }
      return parsed;
    } catch {
      return [];
    }
  }
}
