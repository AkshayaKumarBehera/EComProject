import { Facet } from './catalog.models';

/**
 * One row of the filter accordion: a real facet with checkbox values, or one
 * of the two range-shaped filters (price, discount) that never appear in the
 * backend's facet list because they have no discrete set of values.
 *
 * <p>Modelled as one discriminated union rather than two separate arrays
 * because the accordion's order is what the screenshot specifies, and the
 * only way to guarantee "Price" renders between "Material" and "Length" is
 * to have one ordered list that both can live in.
 */
export type FilterSection =
  | { readonly kind: 'facet'; readonly facet: Facet }
  | { readonly kind: 'price' }
  | { readonly kind: 'discount' };

/**
 * The accordion's row order, and which facet code(s) answer for each label.
 *
 * <p>A row lists more than one code where the vocabulary has drifted — this
 * catalogue carries both an older `sleeve` attribute and a newer
 * `sleeve_length` one, and a shopper should see one "Sleeves" section
 * whichever happens to carry data, not two rows or neither.
 */
const ROWS: readonly { readonly label: string; readonly codes: readonly string[] }[] = [
  { label: 'Size', codes: ['sizes'] },
  { label: 'Category', codes: ['categories'] },
  { label: 'Color', codes: ['colors'] },
  { label: 'Material', codes: ['fabric'] },
  { label: 'Price', codes: [] },       // range control, not a facet
  { label: 'Length', codes: ['garment_length'] },
  { label: 'Sleeves', codes: ['sleeve', 'sleeve_length'] },
  { label: 'Fit', codes: ['fit'] },
  { label: 'Discount', codes: [] },    // preset-threshold control, not a facet
  { label: 'Craft', codes: ['craft_work'] },
  { label: 'Pattern', codes: ['pattern'] },
  { label: 'Neck', codes: ['neckline'] },
  { label: 'Collection', codes: ['collections'] },
  { label: 'Occasion', codes: ['occasion'] },
];

/**
 * Lays the backend's facets out in the storefront's own order, with Price and
 * Discount interleaved at their fixed positions, and renames a few codes to
 * the shorter labels the storefront uses ("Material" rather than "Fabric",
 * so the label matches what shoppers are used to seeing elsewhere on the
 * site — the backend's own name stays "Fabric", since that is what a
 * merchandiser calls it in the attribute vocabulary).
 *
 * <p>A facet the backend returns but this list does not name — a new
 * attribute nobody has categorised yet — is appended at the end rather than
 * dropped, so a merchandiser adding one sees it on the page immediately
 * instead of it silently going missing until someone updates this file.
 */
export function buildFilterSections(facets: readonly Facet[]): FilterSection[] {
  const byCode = new Map(facets.map(f => [f.code, f]));
  const used = new Set<string>();
  const sections: FilterSection[] = [];

  for (const row of ROWS) {
    if (row.codes.length === 0) {
      sections.push({ kind: row.label === 'Price' ? 'price' : 'discount' });
      continue;
    }
    const code = row.codes.find(c => byCode.has(c));
    if (!code) continue;
    used.add(code);
    sections.push({ kind: 'facet', facet: { ...byCode.get(code)!, name: row.label } });
  }

  for (const facet of facets) {
    if (!used.has(facet.code)) sections.push({ kind: 'facet', facet });
  }
  return sections;
}

/** Preset thresholds for the Discount row — the standard bands shoppers expect, not a free-form range. */
export const DISCOUNT_PRESETS: readonly number[] = [10, 20, 30, 40, 50, 60];
