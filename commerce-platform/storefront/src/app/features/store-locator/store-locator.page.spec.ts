import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { describe, it, expect, vi } from 'vitest';
import { StoreLocatorPageComponent } from './store-locator.page';
import { StoreLocatorApi, StoreLocationView } from './store-locator.api';

/** The Store Locator page — finally real content for the header/footer's own "Store Locator" link. */
describe('store locator page', () => {

  const location = (overrides: Partial<StoreLocationView> = {}): StoreLocationView => ({
    id: 'loc-1', name: 'Flagship Store', addressLine1: '12 MG Road', addressLine2: null,
    city: 'Bengaluru', region: 'Karnataka', postalCode: '560001', country: 'IN',
    contactPhone: null, ...overrides,
  });

  const build = async (locations: readonly StoreLocationView[]) => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        { provide: StoreLocatorApi, useValue: { list: vi.fn(async () => locations) } },
      ],
    });
    const fixture = TestBed.createComponent(StoreLocatorPageComponent);
    await fixture.whenStable();
    return fixture;
  };

  it('lists every active location returned by the API', async () => {
    const fixture = await build([location({ name: 'Flagship Store' }), location({ id: 'loc-2', name: 'Outlet Store' })]);

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Flagship Store');
    expect(text).toContain('Outlet Store');
  });

  it('shows an empty-state message rather than a blank page when there are none', async () => {
    const fixture = await build([]);

    expect(fixture.nativeElement.textContent).toContain('No stores are listed yet.');
  });
});
