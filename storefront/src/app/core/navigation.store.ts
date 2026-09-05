import { Injectable, inject, signal } from '@angular/core';
import { CatalogApi } from './catalog.api';
import { CategoryNode } from './catalog.models';

/**
 * The navigation tree, with a fallback that renders before the API answers.
 *
 * <p>Starting from a static tree is deliberate. The home page is prerendered at
 * build time, when no backend exists, and a menu that rendered empty until a
 * fetch resolved would ship an empty nav in the HTML — invisible to crawlers and
 * blank for the first paint. It also means a catalogue API outage degrades the
 * menu to its departments rather than removing navigation from the site.
 *
 * <p>The fallback lists departments only. Anything deeper would go stale against
 * the real taxonomy without anyone noticing, and departments change about once a
 * year.
 */
@Injectable({ providedIn: 'root' })
export class NavigationStore {

  private readonly api = inject(CatalogApi);

  /**
   * Departments, in the order the catalogue positions them.
   *
   * <p>This list has to agree with `category.position` in the database. It is
   * what server-side rendering emits before any API call has happened, so if
   * the two disagree the menu visibly rearranges itself the moment the real
   * taxonomy arrives.
   */
  private static readonly FALLBACK: CategoryNode[] = [
    node('new-in', 'New Arrivals'),
    node('women', 'Women'),
    node('men', 'Men'),
    node('kids', 'Kids'),
    node('home-lifestyle', 'Home & Lifestyle'),
    node('sale', 'Sale'),
  ];

  private readonly _tree = signal<readonly CategoryNode[]>(NavigationStore.FALLBACK);
  readonly tree = this._tree.asReadonly();

  /** Upgrades the fallback to the real taxonomy. Failure leaves the fallback in place. */
  async load(): Promise<void> {
    try {
      // Taken in the order the server sent. Menu order is merchandising, and it
      // belongs to whoever runs the catalogue — re-sorting it here would mean a
      // department could only be moved by a deploy.
      const tree = await this.api.navigation();
      if (tree.length) this._tree.set(tree);
    } catch {
      // Intentionally swallowed: the fallback is already rendering, and a menu
      // is not worth an error state on a page the customer came to browse.
    }
  }

}

function node(code: string, name: string): CategoryNode {
  return { id: code, code, name, path: `/${code}`, productCount: 0, children: [] };
}
