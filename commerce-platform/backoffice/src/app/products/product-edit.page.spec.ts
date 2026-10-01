import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter, ActivatedRoute, convertToParamMap } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ProductEditPageComponent } from './product-edit.page';
import { CatalogAdminApi, ProductCategoryRow } from '../catalog/catalog.api';
import { PricesAdminApi, AdminPriceRow, VariantPriceRow } from '../prices/prices.api';
import { StockAdminApi, ProductStockLevel } from '../stock/stock.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';

/**
 * The product edit screen.
 *
 * <p>What matters here is that a product's attributes, categories and
 * cross-references are shown, not just writable. They used to live on a
 * separate tools page that could only offer a box to type into, because the
 * backend had a write endpoint for each and no read — so an operator could not
 * see what they were changing.
 */
describe('product edit page', () => {

  const category = (code: string, catalogCode: string, catalogName: string): ProductCategoryRow =>
    ({ id: code, code, name: code.toUpperCase(), status: 'ACTIVE', catalogCode, catalogName });

  const stockRow = (sku: string, warehouse: string, onHand: number, reserved: number,
                    safety: number, active = true): ProductStockLevel =>
    ({ variantId: sku, sku, warehouseId: warehouse, warehouseCode: warehouse,
       warehouseName: warehouse + ' DC', warehouseActive: active,
       quantityOnHand: onHand, quantityReserved: reserved, safetyStock: safety,
       quantityAvailable: onHand - reserved - safety });

  const makeStockApi = () => ({
    levelsForProduct: vi.fn().mockResolvedValue([
      stockRow('KURTA-1-S', 'KOL', 10, 2, 1),
      stockRow('KURTA-1-L', 'BLR', 4, 0, 0),
    ]),
  });

  let stockApi: ReturnType<typeof makeStockApi>;

  const stylePrice = (amount: number): AdminPriceRow =>
    ({ id: 'style-1', amount, mrp: null, currency: 'INR', storeId: null, marketId: null,
       segmentId: null, minQty: 1, validFrom: null, validTo: null, active: true, version: 3 });

  const variantPrice = (variantId: string, amount: number): VariantPriceRow =>
    ({ variantId, sku: variantId, id: 'vp-' + variantId, amount, mrp: null, currency: 'INR',
       marketId: null, minQty: 1, active: true, version: 7 });

  const makePricesApi = () => ({
    forProduct: vi.fn().mockResolvedValue([stylePrice(1299)]),
    forProductVariants: vi.fn().mockResolvedValue([variantPrice('v-L', 1499)]),
    createForProduct: vi.fn().mockResolvedValue('new'),
    createForVariant: vi.fn().mockResolvedValue('new'),
    reprice: vi.fn().mockResolvedValue(undefined),
    withdraw: vi.fn().mockResolvedValue(undefined),
  });

  let pricesApi: ReturnType<typeof makePricesApi>;

  const makeApi = () => ({
    productDetails: vi.fn().mockResolvedValue({
      id: 'p1', code: 'KURTA-1', status: 'ACTIVE', name: 'Kurta',
      summary: null, description: null, gender: null, ageGroup: null, returnable: true,
    }),
    listVariants: vi.fn().mockResolvedValue([
      { id: 'v-S', sku: 'KURTA-1-S', axes: { size: 'S' }, position: 0, status: 'ACTIVE' },
      { id: 'v-L', sku: 'KURTA-1-L', axes: { size: 'L' }, position: 1, status: 'ACTIVE' },
    ]),
    listVariantAxes: vi.fn().mockResolvedValue([]),
    productGallery: vi.fn().mockResolvedValue([]),
    productCategories: vi.fn().mockResolvedValue([
      category('kurtas', 'apparel', 'Apparel'),
      category('sale', 'shared', 'Shared departments'),
    ]),
    productReferences: vi.fn().mockResolvedValue([
      { targetId: 't1', targetCode: 'SAREE-1', targetName: 'Saree', targetStatus: 'ACTIVE',
        referenceType: 'SIMILAR', position: 0 },
    ]),
    productAttributes: vi.fn().mockResolvedValue([
      { code: 'fabric', name: 'Fabric', dataType: 'ENUM', unit: null, facetable: true,
        values: ['cotton'] },
    ]),
    addCategory: vi.fn().mockResolvedValue(undefined),
    addReference: vi.fn().mockResolvedValue(undefined),
    removeReference: vi.fn().mockResolvedValue(undefined),
    replaceAttribute: vi.fn().mockResolvedValue(undefined),
    addAttribute: vi.fn().mockResolvedValue(undefined),
  });

  let api: ReturnType<typeof makeApi>;
  let notifications: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  const render = async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        // The page reads its product code off the route, so without this it
        // renders the create form and none of the tabs exist.
        { provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ code: 'KURTA-1' }) } } },
        { provide: CatalogAdminApi, useValue: api },
        { provide: PricesAdminApi, useValue: pricesApi },
        { provide: StockAdminApi, useValue: stockApi },
        { provide: ConfirmationService, useValue: { confirm: vi.fn().mockResolvedValue(true) } },
        { provide: NotificationService, useValue: notifications },
      ],
    });
    const fixture = TestBed.createComponent(ProductEditPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };

  const open = async (fixture: Awaited<ReturnType<typeof render>>, tab: string) => {
    (fixture.componentInstance as unknown as { selectTab: (id: string) => void }).selectTab(tab);
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const text = (fixture: Awaited<ReturnType<typeof render>>) =>
    (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    notifications = { success: vi.fn(), error: vi.fn() };
    api = makeApi();
    stockApi = makeStockApi();
    pricesApi = makePricesApi();
  });

  it('shows the attributes a product already has, not just a box to add one', async () => {
    const fixture = await render();
    await open(fixture, 'attributes');

    expect(text(fixture)).toContain('Fabric');
    expect(text(fixture)).toContain('cotton');
  });

  it('shows the categories a product sits in', async () => {
    const fixture = await render();
    await open(fixture, 'categories');

    expect(text(fixture)).toContain('KURTAS');
    expect(text(fixture)).toContain('SALE');
  });

  it('shows cross-references with the type that gives them meaning', async () => {
    const fixture = await render();
    await open(fixture, 'references');

    expect(text(fixture)).toContain('Saree');
    expect(text(fixture)).toContain('SIMILAR');
  });

  it('derives the catalogs from the categories, and says which category put it there', async () => {
    const fixture = await render();
    await open(fixture, 'catalog');

    // A product has no catalog of its own. Naming the category is what makes
    // the answer checkable rather than a bare claim.
    const shown = text(fixture);
    expect(shown).toContain('Apparel');
    expect(shown).toContain('Shared departments');
    expect(shown).toContain('via KURTAS');
  });

  it('fetches the composition once for all four tabs that need it', async () => {
    const fixture = await render();
    await open(fixture, 'categories');
    await open(fixture, 'references');
    await open(fixture, 'attributes');
    await open(fixture, 'catalog');

    // The Catalog tab is computed from the categories, so fetching per tab
    // would be several round trips for one answer.
    expect(api.productCategories).toHaveBeenCalledTimes(1);
  });

  it('does not load the composition until a tab needs it', async () => {
    await render();

    expect(api.productCategories).not.toHaveBeenCalled();
  });

  it('re-reads after a change, so the list reflects what was just done', async () => {
    const fixture = await render();
    await open(fixture, 'categories');
    const component = fixture.componentInstance as unknown as
      { newCategory: string; addToCategory: () => Promise<void> };
    component.newCategory = 'festive';
    await component.addToCategory();

    expect(api.addCategory).toHaveBeenCalledWith('KURTA-1', 'festive');
    expect(api.productCategories).toHaveBeenCalledTimes(2);
    expect(notifications.success).toHaveBeenCalled();
  });

  it('replaces an attribute rather than appending to it', async () => {
    const fixture = await render();
    await open(fixture, 'attributes');
    const component = fixture.componentInstance as unknown as
      { attrCode: string; attrValue: string; saveAttribute: () => Promise<void> };
    component.attrCode = 'fabric';
    component.attrValue = 'linen';
    await component.saveAttribute();

    // Appending from a form with one value box is how an attribute ends up
    // carrying the same option three times.
    expect(api.replaceAttribute).toHaveBeenCalledWith('KURTA-1', 'fabric',
      { type: 'OPTION', optionCode: 'linen' });
    expect(api.addAttribute).not.toHaveBeenCalled();
  });

  it('surfaces a refused change instead of leaving the screen unchanged', async () => {
    api.addCategory.mockRejectedValue({ error: { detail: 'No category festive' } });
    const fixture = await render();
    await open(fixture, 'categories');
    const component = fixture.componentInstance as unknown as
      { newCategory: string; addToCategory: () => Promise<void> };
    component.newCategory = 'festive';
    await component.addToCategory();
    fixture.detectChanges();

    expect(notifications.error).toHaveBeenCalled();
    expect(text(fixture)).toContain('No category festive');
  });

  it('lists stock per variant per warehouse, not summed to the product', async () => {
    const fixture = await render();
    await open(fixture, 'stock');

    // A style that looks well stocked because one size is, is the case a
    // product-level total would hide.
    const shown = text(fixture);
    expect(shown).toContain('KURTA-1-S');
    expect(shown).toContain('KURTA-1-L');
    expect(shown).toContain('KOL');
    expect(shown).toContain('BLR');
  });

  it('asks for the whole product once, not once per variant', async () => {
    const fixture = await render();
    await open(fixture, 'stock');
    await open(fixture, 'details');
    await open(fixture, 'stock');

    expect(stockApi.levelsForProduct).toHaveBeenCalledTimes(1);
    expect(stockApi.levelsForProduct).toHaveBeenCalledWith('KURTA-1');
  });

  it('totals what is available across warehouses', async () => {
    const fixture = await render();
    await open(fixture, 'stock');

    // 10-2-1 = 7, plus 4 = 11 available of 14 on hand.
    expect(text(fixture)).toContain('11 available of 14 on hand');
    expect(text(fixture)).toContain('2 warehouses');
  });

  it('marks a warehouse that is switched off rather than hiding its stock', async () => {
    stockApi.levelsForProduct.mockResolvedValue([stockRow('KURTA-1-S', 'OLD', 40, 0, 0, false)]);
    const fixture = await render();
    await open(fixture, 'stock');

    // "We have none" and "we have 40 somewhere switched off" need different answers.
    expect(text(fixture)).toContain('40');
    expect(text(fixture)).toContain('OFF');
  });

  it('says plainly when there is no stock anywhere', async () => {
    stockApi.levelsForProduct.mockResolvedValue([]);
    const fixture = await render();
    await open(fixture, 'stock');

    expect(text(fixture)).toContain('No stock anywhere');
  });

  it('shows the style price on the Prices tab', async () => {
    const fixture = await render();
    await open(fixture, 'prices');

    expect(pricesApi.forProduct).toHaveBeenCalledWith('p1');
    expect(text(fixture)).toContain('1,299');
  });

  it('calls a product with no variants simply priced, without qualification', async () => {
    api.listVariants.mockResolvedValue([]);
    const fixture = await render();
    await open(fixture, 'prices');

    expect(text(fixture)).toContain('no variants, so this is its price');
  });

  it('points at the variants tab when the product has SKUs', async () => {
    const fixture = await render();
    await open(fixture, 'prices');

    expect(text(fixture)).toContain('unless it carries one of its own');
  });

  it("shows each SKU's own price beside it", async () => {
    const fixture = await render();
    await open(fixture, 'variants');

    // v-L has its own 1499; v-S has none and falls back to the style's 1299.
    const shown = text(fixture);
    expect(shown).toContain('1,499');
    expect(shown).toContain('1,299');
    expect(shown).toContain('from style');
  });

  it('repricing a SKU that already has one sends its version, not a new row', async () => {
    const fixture = await render();
    await open(fixture, 'variants');
    const c = fixture.componentInstance as unknown as
      { startEditingPrice: (id: string) => void; editAmount: number | null;
        saveVariantPrice: () => Promise<void> };
    c.startEditingPrice('v-L');
    c.editAmount = 1599;
    await c.saveVariantPrice();

    // The version is what stops this overwriting a correction made after load.
    expect(pricesApi.reprice).toHaveBeenCalledWith('vp-v-L', 7, 1599, undefined);
    expect(pricesApi.createForVariant).not.toHaveBeenCalled();
  });

  it('setting a price on an inheriting SKU creates an override', async () => {
    const fixture = await render();
    await open(fixture, 'variants');
    const c = fixture.componentInstance as unknown as
      { startEditingPrice: (id: string) => void; editAmount: number | null;
        saveVariantPrice: () => Promise<void> };
    c.startEditingPrice('v-S');
    c.editAmount = 1350;
    await c.saveVariantPrice();

    expect(pricesApi.createForVariant).toHaveBeenCalledWith('v-S',
      expect.objectContaining({ amount: 1350 }));
    expect(pricesApi.reprice).not.toHaveBeenCalled();
  });

  it('prefills the editor from the price actually in force', async () => {
    const fixture = await render();
    await open(fixture, 'variants');
    const c = fixture.componentInstance as unknown as
      { startEditingPrice: (id: string) => void; editAmount: number | null };

    c.startEditingPrice('v-L');
    expect(c.editAmount).toBe(1499);   // its own
    c.startEditingPrice('v-S');
    expect(c.editAmount).toBe(1299);   // the style price it inherits
  });

  it('adds a style price to the product, not to a variant', async () => {
    const fixture = await render();
    await open(fixture, 'prices');
    const c = fixture.componentInstance as unknown as
      { newPriceAmount: number | null; createPrice: () => Promise<void> };
    c.newPriceAmount = 999;
    await c.createPrice();

    expect(pricesApi.createForProduct).toHaveBeenCalledWith('p1',
      expect.objectContaining({ amount: 999 }));
  });
});
