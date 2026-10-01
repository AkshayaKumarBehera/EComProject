/**
 * The header's own view of navigation, independent of where it came from.
 *
 * <p>The main menu has two possible sources: a menu a merchandiser built in the
 * Backoffice, and the department tree derived from the catalogue. They are
 * different shapes — one carries link types and external URLs, the other is a
 * category hierarchy — and the header should not know which it is rendering.
 * This is the shape both collapse into.
 */

/**
 * What an entry points at.
 *
 * <p>A discriminated union rather than a ready-made `href` because the URL for a
 * category depends on the country and storefront the shopper is currently in.
 * Baking the string in here would freeze the menu to whichever market happened
 * to be resolved when it loaded, and switching market would leave every link
 * pointing at the old one.
 */
export type NavTarget =
  /** A category, by code. The header builds the URL through the store context. */
  | { readonly kind: 'category'; readonly code: string }
  /** An absolute URL off the storefront, used exactly as given. */
  | { readonly kind: 'external'; readonly url: string }
  /** A heading with no link of its own — a column title inside a panel. */
  | { readonly kind: 'none' };

export interface NavItem {
  /** Stable for `track`. The menu item's id, or the category's code. */
  readonly key: string;
  readonly label: string;
  readonly target: NavTarget;
  readonly openInNewTab: boolean;
  readonly children: readonly NavItem[];
}
