import { Injectable, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { safeStorage } from './safe-storage';
import { ProductTile } from './catalog.models';

/**
 * Product pages the shopper has actually looked at, most recent first.
 *
 * <p>Per-browser rather than per-account: the point is "what was I just
 * looking at", which a signed-out shopper needs as much as a signed-in one,
 * and which should not follow them to a different device.
 */
@Injectable({ providedIn: 'root' })
export class RecentlyViewedService {

  private static readonly KEY = 'kala:recently-viewed';
  private static readonly MAX = 8;

  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  /** Everything seen so far, oldest first excluded — newest is always [0]. */
  list(excludeCode?: string): readonly ProductTile[] {
    if (!this.isBrowser) return [];
    return this.readAll().filter(tile => tile.code !== excludeCode);
  }

  /**
   * Records a visit.
   *
   * <p>A repeat visit moves the product back to the front rather than adding a
   * second entry — the list says what a shopper is interested in now, not how
   * many times they have reloaded the page.
   */
  record(tile: ProductTile): void {
    if (!this.isBrowser) return;
    const rest = this.readAll().filter(t => t.code !== tile.code);
    const next = [tile, ...rest].slice(0, RecentlyViewedService.MAX);
    safeStorage.write(RecentlyViewedService.KEY, JSON.stringify(next));
  }

  private readAll(): ProductTile[] {
    const raw = safeStorage.read(RecentlyViewedService.KEY);
    if (!raw) return [];
    try {
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }
}
