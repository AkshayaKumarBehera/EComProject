import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { CatalogsAdminPageComponent } from './catalogs.page';
import { CatalogAdminApi, CatalogSummary, CatalogCategoryNode } from './catalog.api';
import { StoresAdminApi } from '../stores/stores.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';

/**
 * The platform-wide catalog list.
 *
 * <p>The counterpart to a store's own Catalog tab: that one says what a
 * storefront carries, this says what exists and who carries it — including the
 * case a per-store view cannot show at all, a catalog no store carries.
 */
describe('catalogs page', () => {

  const catalog = (code: string, over: Partial<CatalogSummary> = {}): CatalogSummary => ({
    id: code, code, name: over.name ?? code, status: over.status ?? 'ACTIVE',
    defaultCatalog: over.defaultCatalog ?? false,
    categoryCount: over.categoryCount ?? 0, productCount: over.productCount ?? 0,
    storeCodes: over.storeCodes ?? [],
  });

  const node = (code: string, children: CatalogCategoryNode[] = []): CatalogCategoryNode =>
    ({ id: code, code, name: code.toUpperCase(), status: 'ACTIVE', position: 0,
       productCount: children.length ? 0 : 2, children });

  const makeApi = () => ({
    allCatalogs: vi.fn().mockResolvedValue([
      catalog('apparel', { name: 'Apparel', defaultCatalog: true, categoryCount: 30,
                           productCount: 31, storeCodes: ['IN-WEB'] }),
      catalog('electronics', { name: 'Electronics', categoryCount: 3, productCount: 4,
                               storeCodes: ['IN-ELEC'] }),
      catalog('orphan', { name: 'Orphan', categoryCount: 1, productCount: 9 }),
    ]),
    catalogCategories: vi.fn().mockResolvedValue([node('audio'), node('power')]),
    categoryProducts: vi.fn().mockResolvedValue([
      { id: 'p1', code: 'ELEC-1', name: 'Headphones', status: 'ACTIVE',
        brandCode: 'voltara', variantCount: 2, liveInStore: false },
    ]),
    createCatalog: vi.fn().mockResolvedValue('new-id'),
    archiveCatalog: vi.fn().mockResolvedValue(undefined),
    makeDefaultCatalog: vi.fn().mockResolvedValue(undefined),
    assignCatalogToStore: vi.fn().mockResolvedValue(undefined),
    removeCatalogFromStore: vi.fn().mockResolvedValue(undefined),
    moveCategoryToCatalog: vi.fn().mockResolvedValue(undefined),
  });

  let confirmed = true;

  let api: ReturnType<typeof makeApi>;

  const render = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        { provide: CatalogAdminApi, useValue: api },
        { provide: StoresAdminApi, useValue: {
            list: vi.fn().mockResolvedValue({ data: [{ code: 'IN-WEB' }, { code: 'IN-ELEC' }] }) } },
        { provide: ConfirmationService,
          useValue: { confirm: vi.fn().mockImplementation(() => Promise.resolve(confirmed)) } },
        { provide: NotificationService, useValue: { success: vi.fn(), error: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(CatalogsAdminPageComponent);
    fixture.detectChanges();
    // The constructor kicks off its load as a floating promise, which zoneless
    // change detection does not track — so settle the microtask queue too.
    await new Promise(resolve => setTimeout(resolve, 0));
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const text = (f: Awaited<ReturnType<typeof render>>) =>
    (f.nativeElement as HTMLElement).textContent ?? '';

  const drill = async (f: Awaited<ReturnType<typeof render>>, level: 'catalog' | 'category',
                       value: unknown) => {
    const c = f.componentInstance as unknown as Record<string, (v: unknown) => Promise<void>>;
    await (level === 'catalog' ? c['openCatalogLevel'](value) : c['openCategoryLevel'](value));
    await f.whenStable();
    f.detectChanges();
  };

  beforeEach(() => { api = makeApi(); confirmed = true; });

  it('lists every catalog with its counts', async () => {
    const shown = text(await render());

    expect(shown).toContain('Apparel');
    expect(shown).toContain('Electronics');
    expect(shown).toContain('30');
  });

  it('names the storefronts carrying each catalog', async () => {
    const shown = text(await render());

    expect(shown).toContain('IN-WEB');
    expect(shown).toContain('IN-ELEC');
  });

  it('calls out a catalog no store carries', async () => {
    // Not a cosmetic gap: nothing in it can be sold anywhere, and a per-store
    // view cannot show this at all.
    expect(text(await render())).toContain('No store carries this');
  });

  it('marks the default catalog, which is where an unnamed category lands', async () => {
    expect(text(await render())).toContain('DEFAULT');
  });

  it('drills into a catalog to its categories', async () => {
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);

    expect(api.catalogCategories).toHaveBeenCalledWith('electronics');
    expect(text(fixture)).toContain('AUDIO');
  });

  it('drills into a category to its products', async () => {
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);
    await drill(fixture, 'category', node('audio'));

    expect(text(fixture)).toContain('Headphones');
  });

  it('asks for products without a store, because this view belongs to no store', async () => {
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);
    await drill(fixture, 'category', node('audio'));

    // "Live in store" has no single store to be true of here, which is why that
    // column is absent rather than showing a misleading NO for everything.
    expect(api.categoryProducts).toHaveBeenCalledWith('audio');
  });

  it('goes back up a level from the trail', async () => {
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);
    await drill(fixture, 'catalog', null);

    expect(text(fixture)).toContain('Apparel');
  });

  it('shows a failure rather than an empty level', async () => {
    api.catalogCategories.mockRejectedValue({ error: { detail: 'No catalog electronics' } });
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);

    // An empty catalog and one that could not be fetched look identical
    // otherwise, and "this catalog is empty" is a conclusion someone would act on.
    expect(text(fixture)).toContain('No catalog electronics');
  });

  // ------------------------------------------------------------------ writes

  const component = (f: Awaited<ReturnType<typeof render>>) =>
    f.componentInstance as unknown as Record<string, any>;

  it('creates a catalog and reloads the list', async () => {
    const fixture = await render();
    const c = component(fixture);
    c['newCode'] = 'homeware';
    c['newName'] = 'Homeware';
    await c['createCatalog']();

    expect(api.createCatalog).toHaveBeenCalledWith('homeware', 'Homeware');
    expect(api.allCatalogs).toHaveBeenCalledTimes(2);
  });

  it('adds a catalog to a store', async () => {
    const fixture = await render();
    const c = component(fixture);
    c['assignStore'] = 'IN-ELEC';
    await c['assignToStore']((await api.allCatalogs())[0]);

    expect(api.assignCatalogToStore).toHaveBeenCalledWith('IN-ELEC', 'apparel');
  });

  it('asks before taking a catalog off a store', async () => {
    confirmed = false;
    const fixture = await render();
    await component(fixture)['removeFromStore']((await api.allCatalogs())[0], 'IN-WEB');

    // Products become unreachable from that storefront, so it is not a quiet click.
    expect(api.removeCatalogFromStore).not.toHaveBeenCalled();
  });

  it('removes it once confirmed', async () => {
    const fixture = await render();
    await component(fixture)['removeFromStore']((await api.allCatalogs())[0], 'IN-WEB');

    expect(api.removeCatalogFromStore).toHaveBeenCalledWith('IN-WEB', 'apparel');
  });

  it('moves a category and re-reads the tree it left', async () => {
    const fixture = await render();
    const c = component(fixture);
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);
    c['moveTarget'] = 'apparel';
    await c['moveCategory']('audio');

    expect(api.moveCategoryToCatalog).toHaveBeenCalledWith('audio', 'apparel');
    // The moved category has left this catalog, so the open tree is stale.
    expect(api.catalogCategories).toHaveBeenCalledTimes(2);
  });

  it('does not offer to move a category into the catalog it is already in', async () => {
    const fixture = await render();
    await drill(fixture, 'catalog', (await api.allCatalogs())[1]);

    expect(component(fixture)['moveTargets']().map((c: CatalogSummary) => c.code))
      .not.toContain('electronics');
  });

  it('surfaces a refused change instead of leaving the screen unchanged', async () => {
    api.archiveCatalog.mockRejectedValue(
      { error: { detail: '1 store(s) still carry this catalog' } });
    const fixture = await render();
    await component(fixture)['archive']((await api.allCatalogs())[2]);
    fixture.detectChanges();

    expect(text(fixture)).toContain('still carry this catalog');
  });
});
