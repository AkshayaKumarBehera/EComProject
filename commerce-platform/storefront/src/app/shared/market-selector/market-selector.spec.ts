import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { MarketSelectorComponent } from './market-selector';
import { CommerceContextService } from '../../core/commerce-context';
import { adoptTestStore } from '../../core/store-context.fixture';

@Component({
  imports: [MarketSelectorComponent],
  template: '<app-market-selector />',
})
class HostComponent {}

describe('country selector', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()],
    });
    adoptTestStore('apparel');
    http = TestBed.inject(HttpTestingController);

    const loading = TestBed.inject(CommerceContextService).load({ country: 'IN' });
    http.expectOne('/storefront/v1/context').flush({
      storeCode: 'IN-WEB', marketCode: 'INDIA', marketUrlPrefix: 'india', country: 'IN',
      currency: 'INR', language: 'de-DE', supportedCurrencies: ['INR'],
      supportedLanguages: ['en-IN', 'de-DE'], supportedCountries: ['IN'],
      markets: [
        { code: 'INDIA', name: 'India', urlPrefix: 'india', isDefault: true,
          country: 'IN', currency: 'INR', countries: ['IN'] },
        { code: 'GULF', name: 'Gulf', urlPrefix: 'gulf', isDefault: false,
          country: 'AE', currency: 'AED', countries: ['AE', 'SA'] },
      ],
      headers: { market: 'X-Market', currency: 'X-Currency', language: 'X-Language',
        country: 'X-Country' },
    });
    await loading;
  });

  it('shows every configured country instead of market labels', async () => {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.selector-toggle')!.click();
    await fixture.whenStable();

    const labels = [...element.querySelectorAll<HTMLElement>('.choice .name')]
      .map(label => label.textContent?.trim());
    expect(labels).toEqual(['India', 'United Arab Emirates', 'Saudi Arabia']);
    expect(labels).not.toContain('Gulf');
  });

  it('keeps country labels in storefront English when a different locale was restored', async () => {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.selector-toggle')!.click();
    await fixture.whenStable();

    expect(element.textContent).toContain('India');
    expect(element.textContent).toContain('United Arab Emirates');
    expect(element.textContent).not.toContain('Indien');
    expect(element.textContent).not.toContain('Vereinigte Arabische Emirate');
  });

  it('submits the country, its backing market and that market currency', async () => {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.selector-toggle')!.click();
    await fixture.whenStable();

    const ae = element.querySelector<HTMLInputElement>('input[value="AE"]')!;
    ae.click();
    element.querySelector<HTMLButtonElement>('.apply')!.click();

    const request = http.expectOne(req => req.method === 'PUT' && req.url === '/storefront/v1/context');
    expect(request.request.body).toEqual(expect.objectContaining({
      marketCode: 'GULF', country: 'AE', currency: 'AED',
    }));
    request.flush({ detail: 'test stops before navigation' },
      { status: 422, statusText: 'Unprocessable Entity' });
    await fixture.whenStable();
  });
});
