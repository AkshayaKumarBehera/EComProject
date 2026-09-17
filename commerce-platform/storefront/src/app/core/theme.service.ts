import { Injectable, inject, signal } from '@angular/core';
import { DOCUMENT } from '@angular/common';

/**
 * Theme codes this bundle actually ships, i.e. the folders under `src/theme/`
 * that `theme.scss` emits. Adding a theme means adding it here too, and the
 * pairing is deliberate: the alternative is trusting a server string to name a
 * stylesheet that may not exist.
 */
export const THEMES = ['kala', 'electronics'] as const;
export type ThemeCode = typeof THEMES[number];

/** Kalā is emitted on bare `:root` as well, so it is what an unstamped page shows. */
export const DEFAULT_THEME: ThemeCode = 'kala';

/**
 * Applies the store's visual identity by stamping `data-theme` on `<html>`.
 *
 * <p>All themes ship in one bundle — a few hundred bytes of custom properties
 * each — so switching is an attribute write rather than a stylesheet swap. That
 * is what lets one deployment serve several brands, which is the whole reason
 * `theme.scss` is built as token mixins.
 *
 * <p>Injects `DOCUMENT` rather than touching the global `document`, so this runs
 * unchanged under SSR: the attribute is stamped on the server-rendered HTML and
 * the first paint is already the right brand. Reading the global would throw
 * during server rendering.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {

  private readonly document = inject(DOCUMENT);
  private readonly _theme = signal<ThemeCode>(DEFAULT_THEME);

  readonly theme = this._theme.asReadonly();

  /**
   * An unknown code falls back to the default rather than being stamped through.
   * A `data-theme` naming a theme this bundle does not carry matches no selector
   * at all, and every token would resolve to nothing — a storefront rendered
   * with no colours, no type scale and no spacing. A store configured against a
   * theme that has not shipped yet should look unbranded, never broken.
   */
  apply(code: string | null | undefined): void {
    const theme = this.known(code) ? code : DEFAULT_THEME;
    this._theme.set(theme);
    // setAttribute rather than dataset: the server-side DOM used for SSR and
    // prerendering does not implement HTMLElement.dataset, and reaching for it
    // there throws during bootstrap.
    this.document.documentElement.setAttribute('data-theme', theme);
  }

  private known(code: string | null | undefined): code is ThemeCode {
    return !!code && (THEMES as readonly string[]).includes(code);
  }
}
