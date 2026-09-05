import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { NavigationStore } from './navigation.store';
import { CatalogApi } from './catalog.api';
import { CategoryNode } from './catalog.models';

/**
 * The navigation tree.
 *
 * <p>Menu order belongs to the catalogue — `category.position` for departments,
 * `category_parent.position` within a parent — so what matters here is that the
 * client does not have opinions of its own about it. It used to: the fallback
 * was merchandised, the API was alphabetical, and the menu rearranged itself in
 * front of the customer on hydration.
 */
describe('navigation store', () => {

  const node = (code: string, name: string): CategoryNode =>
    ({ id: code, code, name, path: `/${code}`, productCount: 0, children: [] });

  let api: { navigation: ReturnType<typeof vi.fn> };

  const build = (): NavigationStore => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CatalogApi, useValue: api },
      ],
    });
    return TestBed.inject(NavigationStore);
  };

  beforeEach(() => {
    api = { navigation: vi.fn() };
  });

  it('renders departments in the order the catalogue sent them', async () => {
    api.navigation.mockResolvedValue([
      node('new-in', 'New Arrivals'), node('women', 'Women'), node('sale', 'Sale'),
    ]);
    const store = build();

    await store.load();

    // Not re-sorted here. A merchandiser moving a department must not need a
    // deploy of the storefront to see it move.
    expect(store.tree().map(d => d.code)).toEqual(['new-in', 'women', 'sale']);
  });

  it('starts from a fallback in the same order the catalogue uses', () => {
    // What SSR emits before any API call. If this disagrees with
    // `category.position`, the menu visibly reorders itself on hydration —
    // which is exactly the bug the position column was added to fix.
    expect(build().tree().map(d => d.code))
      .toEqual(['new-in', 'women', 'men', 'kids', 'home-lifestyle', 'sale']);
  });

  it('keeps the fallback when the catalogue cannot be reached', async () => {
    api.navigation.mockRejectedValue(new Error('offline'));
    const store = build();

    await store.load();

    // A menu is not worth an error state on a page the customer came to browse.
    expect(store.tree().map(d => d.code)).toContain('women');
  });

  it('ignores an empty tree rather than emptying the menu', async () => {
    api.navigation.mockResolvedValue([]);
    const store = build();

    await store.load();

    expect(store.tree()).not.toHaveLength(0);
  });
});
