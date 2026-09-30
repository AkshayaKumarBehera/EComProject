import { Injectable, inject, signal } from '@angular/core';
import { CatalogApi } from './catalog.api';
import { CategoryNode } from './catalog.models';
import { MenuApi, MenuItemDto } from './menu.api';
import { NavItem } from './navigation.models';

/**
 * The main menu, with a fallback that renders before anything is fetched.
 *
 * <h2>Two sources, in order</h2>
 *
 * A merchandiser can publish a menu into the header from the Backoffice; most
 * sites never do. So the header prefers a published menu and otherwise derives
 * its navigation from the catalogue, which is what it has always done.
 *
 * <p>Preference rather than replacement, for the same reason the per-store
 * navigation override works that way: publishing a product is already the act
 * that puts its department in the menu, and requiring every site to build a menu
 * by hand before its header worked would lose that. The CMS menu is for the
 * things the catalogue cannot express — an editorial link, a campaign, a heading
 * over a column.
 *
 * <h2>Starting from a static tree</h2>
 *
 * The home page is prerendered at build time, when no backend exists, and a menu
 * that rendered empty until a fetch resolved would ship an empty nav in the HTML
 * — invisible to crawlers and blank for the first paint. It also means an API
 * outage degrades the menu to its departments rather than removing navigation
 * from the site.
 *
 * <p>The fallback lists departments only. Anything deeper would go stale against
 * the real taxonomy without anyone noticing, and departments change about once a
 * year.
 */
@Injectable({ providedIn: 'root' })
export class NavigationStore {

  private readonly api = inject(CatalogApi);
  private readonly menus = inject(MenuApi);

  /**
   * Departments, in the order the catalogue positions them.
   *
   * <p>This list has to agree with `category.position` in the database. It is
   * what server-side rendering emits before any API call has happened, so if
   * the two disagree the menu visibly rearranges itself the moment the real
   * taxonomy arrives.
   */
  private static readonly FALLBACK: readonly NavItem[] = [
    department('new-in', 'New Arrivals'),
    department('women', 'Women'),
    department('men', 'Men'),
    department('kids', 'Kids'),
    department('home-lifestyle', 'Home & Lifestyle'),
    department('sale', 'Sale'),
  ];

  private readonly _items = signal<readonly NavItem[]>(NavigationStore.FALLBACK);
  readonly items = this._items.asReadonly();

  /** Upgrades the fallback to a published menu, or to the real taxonomy. */
  async load(): Promise<void> {
    if (await this.loadPublishedMenu()) return;
    await this.loadCatalogueTree();
  }

  /** @returns whether a published menu supplied the navigation. */
  private async loadPublishedMenu(): Promise<boolean> {
    try {
      const menu = await this.menus.at('HEADER');
      if (!menu) return false;

      const items = menu.items.map(fromMenuItem).filter(isRenderable);
      // A published menu that renders to nothing is not an instruction to show
      // an empty header — a header with no navigation in it is a broken site.
      // Falling through to the catalogue is the better answer, and the reason
      // an item can vanish is surfaced in the Backoffice editor instead.
      if (!items.length) return false;

      this._items.set(items);
      return true;
    } catch {
      // Same reasoning as the catalogue below: not worth an error state on a
      // page the customer came to browse.
      return false;
    }
  }

  private async loadCatalogueTree(): Promise<void> {
    try {
      // Taken in the order the server sent. Menu order is merchandising, and it
      // belongs to whoever runs the catalogue — re-sorting it here would mean a
      // department could only be moved by a deploy.
      const tree = await this.api.navigation();
      if (tree.length) this._items.set(tree.map(fromCategory));
    } catch {
      // Intentionally swallowed: the fallback is already rendering, and a menu
      // is not worth an error state on a page the customer came to browse.
    }
  }
}

function department(code: string, name: string): NavItem {
  return {
    key: code, label: name, target: { kind: 'category', code },
    openInNewTab: false, children: [],
  };
}

function fromCategory(node: CategoryNode): NavItem {
  return {
    key: node.code,
    label: node.name,
    target: { kind: 'category', code: node.code },
    openInNewTab: false,
    children: node.children.map(fromCategory),
  };
}

/**
 * A `PAGE` item becomes a heading rather than a link.
 *
 * <p>The storefront has no route that renders a CMS page — `/p/:code` is a
 * product — so there is nowhere for such a link to go. Emitting one anyway would
 * send the shopper into the storefront's catch-all route and quietly land them
 * on the home page, which is worse than the link not being clickable.
 *
 * <p>Deliberately not silent: it is visible in the Backoffice menu editor, which
 * is where the person who configured the item can act on it.
 */
function fromMenuItem(item: MenuItemDto): NavItem {
  return {
    key: item.id,
    label: item.title,
    target: targetOf(item),
    openInNewTab: item.openInNewTab,
    children: item.children.map(fromMenuItem),
  };
}

function targetOf(item: MenuItemDto): NavItem['target'] {
  if (item.type === 'CATEGORY' && item.target) return { kind: 'category', code: item.target };
  if (item.type === 'URL' && item.target) return { kind: 'external', url: item.target };
  return { kind: 'none' };
}

/**
 * A top-level heading that leads nowhere and opens nothing is dead chrome, so it
 * is dropped. The same item lower down is a legitimate column title, and is
 * kept — which is why this is applied to roots only.
 */
function isRenderable(item: NavItem): boolean {
  return item.target.kind !== 'none' || item.children.length > 0;
}
