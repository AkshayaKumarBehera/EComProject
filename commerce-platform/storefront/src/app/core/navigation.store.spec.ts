import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { NavigationStore } from './navigation.store';
import { CatalogApi } from './catalog.api';
import { CategoryNode } from './catalog.models';
import { MenuApi, MenuDto, MenuItemDto } from './menu.api';

/**
 * The main menu.
 *
 * <p>Two things are worth pinning. Menu order belongs to the catalogue —
 * `category.position` for departments, `category_parent.position` within a
 * parent — so the client must not have opinions of its own about it. It used to:
 * the fallback was merchandised, the API was alphabetical, and the menu
 * rearranged itself in front of the customer on hydration.
 *
 * <p>And a published menu wins over the derived one, but only when it actually
 * has something to render — a site whose header went blank because a menu was
 * misconfigured would be worse off than one that never had a menu at all.
 */
describe('navigation store', () => {

  const node = (code: string, name: string, children: CategoryNode[] = []): CategoryNode =>
    ({ id: code, code, name, path: `/${code}`, productCount: 0, children });

  const menuItem = (over: Partial<MenuItemDto> = {}): MenuItemDto => ({
    id: over.id ?? 'item-1', title: over.title ?? 'Item',
    type: over.type ?? 'URL', target: over.target ?? 'https://x',
    openInNewTab: over.openInNewTab ?? false, icon: null,
    children: over.children ?? [],
  });

  const menu = (items: MenuItemDto[]): MenuDto =>
    ({ code: 'main', name: 'Main', location: 'HEADER', items });

  let api: { navigation: ReturnType<typeof vi.fn> };
  let menus: { at: ReturnType<typeof vi.fn> };

  const build = (): NavigationStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CatalogApi, useValue: api },
        { provide: MenuApi, useValue: menus },
      ],
    });
    return TestBed.inject(NavigationStore);
  };

  beforeEach(() => {
    api = { navigation: vi.fn().mockResolvedValue([]) };
    // The ordinary case: no menu published into the header.
    menus = { at: vi.fn().mockResolvedValue(null) };
  });

  it('renders departments in the order the catalogue sent them', async () => {
    api.navigation.mockResolvedValue([
      node('new-in', 'New Arrivals'), node('women', 'Women'), node('sale', 'Sale'),
    ]);
    const store = build();

    await store.load();

    // Not re-sorted here. A merchandiser moving a department must not need a
    // deploy of the storefront to see it move.
    expect(store.items().map(d => d.key)).toEqual(['new-in', 'women', 'sale']);
  });

  it('starts from a fallback in the same order the catalogue uses', () => {
    // What SSR emits before any API call. If this disagrees with
    // `category.position`, the menu visibly reorders itself on hydration —
    // which is exactly the bug the position column was added to fix.
    expect(build().items().map(d => d.key))
      .toEqual(['new-in', 'women', 'men', 'kids', 'home-lifestyle', 'sale']);
  });

  it('keeps the fallback when the catalogue cannot be reached', async () => {
    api.navigation.mockRejectedValue(new Error('offline'));
    const store = build();

    await store.load();

    // A menu is not worth an error state on a page the customer came to browse.
    expect(store.items().map(d => d.key)).toContain('women');
  });

  it('ignores an empty tree rather than emptying the menu', async () => {
    api.navigation.mockResolvedValue([]);
    const store = build();

    await store.load();

    expect(store.items()).not.toHaveLength(0);
  });

  it('prefers a published menu over the tree derived from the catalogue', async () => {
    api.navigation.mockResolvedValue([node('women', 'Women')]);
    menus.at.mockResolvedValue(menu([
      menuItem({ id: 'a', title: 'Gifting', type: 'URL', target: 'https://x/gifting' }),
      menuItem({ id: 'b', title: 'Women', type: 'CATEGORY', target: 'women' }),
    ]));
    const store = build();

    await store.load();

    expect(store.items().map(i => i.label)).toEqual(['Gifting', 'Women']);
    // The editorial link is the whole point: the catalogue cannot express it.
    expect(store.items()[0].target).toEqual({ kind: 'external', url: 'https://x/gifting' });
    expect(store.items()[1].target).toEqual({ kind: 'category', code: 'women' });
    expect(api.navigation).not.toHaveBeenCalled();
  });

  it('asks for the header slot, not for a menu of a particular name', async () => {
    await build().load();

    // A menu's code is a label someone can rename in the Backoffice without
    // meaning to empty the navigation. Its slot is not.
    expect(menus.at).toHaveBeenCalledWith('HEADER');
  });

  it('falls back to the catalogue when no menu is published into the header', async () => {
    menus.at.mockResolvedValue(null);
    api.navigation.mockResolvedValue([node('women', 'Women'), node('men', 'Men')]);
    const store = build();

    await store.load();

    // Most sites never configure a menu, and their header must keep working.
    expect(store.items().map(i => i.key)).toEqual(['women', 'men']);
  });

  it('falls back to the catalogue when the menu renders to nothing', async () => {
    // Every item is a CMS page, which the storefront has no route for.
    menus.at.mockResolvedValue(menu([
      menuItem({ id: 'a', title: 'Size Guide', type: 'PAGE', target: 'size-guide' }),
    ]));
    api.navigation.mockResolvedValue([node('women', 'Women')]);
    const store = build();

    await store.load();

    // A header with nothing in it is a broken site, not a configuration choice.
    expect(store.items().map(i => i.key)).toEqual(['women']);
  });

  it('falls back to the catalogue when the menu endpoint fails', async () => {
    menus.at.mockRejectedValue(new Error('offline'));
    api.navigation.mockResolvedValue([node('women', 'Women')]);
    const store = build();

    await store.load();

    expect(store.items().map(i => i.key)).toEqual(['women']);
  });

  it('keeps a heading that has a panel under it', async () => {
    menus.at.mockResolvedValue(menu([
      menuItem({
        id: 'a', title: 'Collections', type: 'NONE', target: null,
        children: [menuItem({ id: 'a1', title: 'Festive', type: 'CATEGORY', target: 'festive' })],
      }),
    ]));
    const store = build();

    await store.load();

    // It leads nowhere itself, but it opens something — that is a real item.
    expect(store.items().map(i => i.label)).toEqual(['Collections']);
    expect(store.items()[0].target.kind).toBe('none');
    expect(store.items()[0].children[0].target).toEqual({ kind: 'category', code: 'festive' });
  });

  it('carries open-in-new-tab through from the published menu', async () => {
    menus.at.mockResolvedValue(menu([
      menuItem({ id: 'a', title: 'Careers', type: 'URL', target: 'https://x/jobs',
                 openInNewTab: true }),
    ]));
    const store = build();

    await store.load();

    expect(store.items()[0].openInNewTab).toBe(true);
  });
});
