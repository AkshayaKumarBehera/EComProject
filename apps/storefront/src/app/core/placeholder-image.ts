/**
 * Deterministic placeholder imagery, as inline SVG data URIs.
 *
 * <p>No third-party image service. A storefront that reaches out to an external
 * host for placeholders inherits that host's uptime and privacy posture, and the
 * habit survives into production far more often than anyone expects. These cost
 * one network request fewer than nothing and render identically offline.
 *
 * <p>Colours are derived from the seed, so a given product always gets the same
 * placeholder and the page does not shimmer between builds.
 */

// Warm tones drawn from the token palette: the placeholders should look like a
// deliberate empty state rather than a broken image.
const TONES: readonly [string, string][] = [
  ['#f5efe8', '#e3d5c5'],
  ['#f3e8e9', '#dcc3c7'],
  ['#eef0e8', '#cfd6c4'],
  ['#eceef3', '#c7cedb'],
  ['#f5eee2', '#e0cdae'],
  ['#f0eaf0', '#d3c4d6'],
];

function hash(seed: string): number {
  let value = 0;
  for (let i = 0; i < seed.length; i++) value = (value * 31 + seed.charCodeAt(i)) >>> 0;
  return value;
}

export function placeholderImage(seed: string, width = 720, height = 960): string {
  const [light, dark] = TONES[hash(seed) % TONES.length];
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" ` +
    `viewBox="0 0 ${width} ${height}" role="presentation">` +
      `<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">` +
        `<stop offset="0" stop-color="${light}"/><stop offset="1" stop-color="${dark}"/>` +
      `</linearGradient></defs>` +
      `<rect width="${width}" height="${height}" fill="url(#g)"/>` +
      `<circle cx="${width * 0.5}" cy="${height * 0.44}" r="${width * 0.17}" ` +
        `fill="none" stroke="${dark}" stroke-width="${width * 0.008}" opacity="0.55"/>` +
    `</svg>`;

  // encodeURIComponent rather than base64: smaller for SVG, and readable in devtools.
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}
