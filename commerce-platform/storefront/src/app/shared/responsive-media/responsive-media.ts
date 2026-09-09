import { Component, ChangeDetectionStrategy, input } from '@angular/core';

/**
 * Renders whichever pre-resolved variant URLs the backend already built —
 * never constructs one itself, matching the platform-wide rule that URL
 * resolution lives entirely in `MediaUrlResolver` on the server. This
 * component only arranges what `MediaView.variantUrls` hands it into a real
 * `<picture>`, art-directed by viewport rather than device-pixel-ratio
 * `srcset` descriptors — the backend exposes variant *names*
 * (thumbnail/small/medium/large/original), not their pixel widths, so a
 * named breakpoint per size is the correct fit here, not a `w`-descriptor
 * srcset that would need dimensions this component was never given.
 *
 * <p>A size missing from `variantUrls` (not yet generated, or a source
 * format the media module cannot resize) is never a rendering gap: every
 * `MediaView`/`MediaAssetView` this reads from already fills a missing
 * variant with the original's own URL — see those types' own javadoc — so
 * this component can read `variantUrls` bluntly without its own fallback logic.
 */
@Component({
  selector: 'app-responsive-media',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './responsive-media.html',
})
export class ResponsiveMediaComponent {
  readonly variantUrls = input.required<Readonly<Record<string, string>>>();
  readonly alt = input<string>('');
  readonly width = input<number | null>(null);
  readonly height = input<number | null>(null);
  /** Passed straight through to the `<img>` — a hero image above the fold should not lazy-load. */
  readonly loading = input<'lazy' | 'eager'>('lazy');
  /** A page's single largest-paint image sets this to `'high'` — everything else leaves the browser's own heuristic alone. */
  readonly fetchPriority = input<'high' | 'auto'>('auto');
}
