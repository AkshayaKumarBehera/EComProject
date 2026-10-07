import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { StoreEditPageComponent } from './store-edit.page';
import { StoresAdminApi, CaptchaStatus, StoreView } from './stores.api';
import { WebsitesAdminApi } from './websites.api';
import { StoreLocationsAdminApi } from './store-locations.api';
import { StoreChannelsAdminApi } from './store-channels.api';
import { StoreWarehousesAdminApi } from './store-warehouses.api';
import { StorePromotionsAdminApi } from './store-promotions.api';
import { AuditAdminApi } from '../audit/audit.api';
import { CatalogAdminApi } from '../catalog/catalog.api';
import { NotificationService } from '../core/notification.service';
import { ConfirmationService } from '../core/confirmation.service';

/**
 * The captcha hint on a store's Configuration tab.
 *
 * <p>Ticking "CAPTCHA check enabled" on a deployment with no provider makes
 * registration at that store refuse every request, so the page has to say so
 * before the operator saves — and say which provider it is when there is one.
 */
const store = (captchaCheckEnabled: boolean): StoreView => ({
  id: 'store-1', code: 'IN-WEB', name: 'Kalā', defaultLocale: 'en-IN', defaultCurrency: 'INR',
  country: 'IN', timezone: 'Asia/Kolkata', returnWindowDays: 7, status: 'ACTIVE', active: true,
  themeCode: 'kala', urlPath: null, defaultSite: true, websiteCount: 1,
  createdAt: '', updatedAt: '', rowVersion: 1,
  taxConfiguration: { netPricing: false, externalTaxEnabled: false, taxEstimationEnabled: false },
  configuration: {
    orderProcessCode: 'default', returnProcessCode: 'default', codEnabled: true, codSurcharge: 0,
    codMaxOrderValue: null, customerAllowedToIgnoreSuggestions: false, captchaCheckEnabled,
    expressCheckoutEnabled: false, checkoutFlowGroup: null, pickupInStoreMode: 'DISABLED',
    requestedRetrievalDateEnabled: false,
  },
} as unknown as StoreView);

async function open(captcha: CaptchaStatus | Error, captchaOn: boolean) {
  const api = {
    one: vi.fn().mockResolvedValue(store(captchaOn)),
    captchaStatus: vi.fn(captcha instanceof Error ? () => Promise.reject(captcha)
                                                    : () => Promise.resolve(captcha)),
  };
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideZonelessChangeDetection(), provideRouter([]),
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['code', 'IN-WEB']]) } } },
      { provide: StoresAdminApi, useValue: api },
      { provide: WebsitesAdminApi, useValue: {} }, { provide: StoreLocationsAdminApi, useValue: {} },
      { provide: StoreChannelsAdminApi, useValue: {} }, { provide: StoreWarehousesAdminApi, useValue: {} },
      { provide: StorePromotionsAdminApi, useValue: {} }, { provide: AuditAdminApi, useValue: {} },
      { provide: CatalogAdminApi, useValue: {} },
      { provide: NotificationService, useValue: { success: vi.fn(), error: vi.fn() } },
      { provide: ConfirmationService, useValue: { confirm: vi.fn() } },
    ],
  });
  const fixture = TestBed.createComponent(StoreEditPageComponent);
  fixture.detectChanges();
  await new Promise(r => setTimeout(r, 0));
  (fixture.componentInstance as unknown as { selectTab(id: string): void }).selectTab('configuration');
  await new Promise(r => setTimeout(r, 0));
  await fixture.whenStable();
  fixture.detectChanges();
  return { fixture, api, text: (fixture.nativeElement as HTMLElement).textContent ?? '' };
}

describe('captcha hint on the store Configuration tab', () => {

  beforeEach(() => TestBed.resetTestingModule());

  it('names the provider when one is configured', async () => {
    const { text, api } = await open({ configured: true, provider: 'turnstile' }, true);

    expect(api.captchaStatus).toHaveBeenCalledWith('store-1');
    expect(text).toContain('verified with Cloudflare Turnstile');
  });

  it('warns that registration is refused when it is ticked and no provider is configured', async () => {
    const { text, fixture } = await open({ configured: false, provider: null }, true);

    expect(text).toContain('No captcha provider is configured');
    expect(text).toContain('registration at this store is refused');
    expect(fixture.nativeElement.querySelector('p.warn')).not.toBeNull();
  });

  it('explains the consequence, quietly, before it is ticked', async () => {
    const { text, fixture } = await open({ configured: false, provider: null }, false);

    expect(text).toContain('Ticking this would refuse registration');
    expect(fixture.nativeElement.querySelector('p.warn')).toBeNull();
  });

  it('shows no hint, and does not break the tab, if the status cannot be read', async () => {
    const { text } = await open(new Error('403'), true);

    expect(text).toContain('CAPTCHA check enabled');
    expect(text).not.toContain('captcha provider');
  });
});
